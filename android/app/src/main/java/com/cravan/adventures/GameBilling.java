package com.cravan.adventures;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.util.Base64;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import org.json.JSONObject;
import java.security.KeyFactory;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Non-consumable Play purchases. Only signed completed receipts unlock content. */
public final class GameBilling {
    public interface Listener { void changed(); }
    private final Activity activity;
    private final Listener listener;
    private final SharedPreferences receipts;
    private final Set<String> owned = java.util.Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private final Map<String, Long> offlineUntil = new ConcurrentHashMap<>();
    private final Set<String> pending = new HashSet<>();
    private final Set<String> acknowledging = new HashSet<>();
    private final Set<String> acknowledgedThisSession = new HashSet<>();
    private final Map<String, ProductDetails> products = new HashMap<>();
    private final Map<String, ProductDetails.OneTimePurchaseOfferDetails> offers = new HashMap<>();
    private final byte[] publicKey;
    private BillingClient client;
    private boolean closed, connecting, restoring, querying;
    private long purchaseRevision;
    private String message = "Connecting to Google Play…";
    private volatile String snapshot = "{}";

    public GameBilling(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        receipts = activity.getSharedPreferences("play_purchase_receipts", Activity.MODE_PRIVATE);
        publicKey = decodeKey(BuildConfig.PLAY_PUBLIC_KEY);
        if (publicKey == null) {
            message = "Paid games are coming soon. Golden Crane is free to download and play.";
            publish();
            return;
        }
        // Cache original signed receipts, never a JavaScript-controlled 'purchased' flag.
        for (String id : GameProducts.PAID_GAMES) {
            try {
                Purchase p = new Purchase(receipts.getString(id + ".json", ""), receipts.getString(id + ".signature", ""));
                if (valid(p) && p.getProducts().contains(GameProducts.product(id))
                        && PurchaseProof.usableOffline(p.isAcknowledged(), p.getPurchaseTime(), System.currentTimeMillis())) {
                    owned.add(id);
                    offlineUntil.put(id, p.isAcknowledged() ? Long.MAX_VALUE : p.getPurchaseTime() + 2L * 86400000);
                }
            } catch (Exception ignored) { }
        }
        client = BillingClient.newBuilder(activity)
                .setListener((result, purchases) -> activity.runOnUiThread(() -> purchasesUpdated(result, purchases)))
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection().build();
        publish();
    }

    private static byte[] decodeKey(String key) {
        try {
            byte[] bytes = Base64.decode(key, Base64.DEFAULT);
            KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(bytes));
            return bytes;
        } catch (Exception e) { return null; }
    }

    public boolean owns(String id) {
        Long until = offlineUntil.get(id);
        return GameProducts.free(id) || (owned.contains(id) && until != null && until > System.currentTimeMillis());
    }
    public String state() { return snapshot; }

    public void refresh(boolean requestedRestore) {
        if (closed) return;
        restoring |= requestedRestore;
        if (client == null) { publish(); return; }
        if (client.isReady()) { queryProducts(); queryOwned(); return; }
        if (connecting) return;
        connecting = true;
        message = "Connecting to Google Play…";
        publish();
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult result) {
                activity.runOnUiThread(() -> {
                    if (closed) return;
                    connecting = false;
                    if (ok(result)) { queryProducts(); queryOwned(); }
                    else { message = "Google Play purchases are unavailable. Check your Play account and connection, then restore purchases."; restoring = false; publish(); }
                });
            }
            @Override public void onBillingServiceDisconnected() {
                activity.runOnUiThread(() -> {
                    if (closed) return;
                    connecting = false;
                    products.clear(); offers.clear();
                    message = "Connect to Google Play to buy or restore games. Unlocked downloads still work offline.";
                    publish();
                });
            }
        });
    }

    private void queryProducts() {
        List<QueryProductDetailsParams.Product> wanted = new ArrayList<>();
        for (String id : GameProducts.PAID_GAMES) wanted.add(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(GameProducts.product(id)).setProductType(BillingClient.ProductType.INAPP).build());
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(wanted).build(),
                (result, details) -> activity.runOnUiThread(() -> {
                    if (closed) return;
                    products.clear(); offers.clear();
                    if (ok(result)) for (ProductDetails p : details.getProductDetailsList()) {
                        String id = GameProducts.game(p.getProductId());
                        List<ProductDetails.OneTimePurchaseOfferDetails> options = p.getOneTimePurchaseOfferDetailsList();
                        if (id == null || options == null) continue;
                        // Console setup uses exactly one permanent BUY option, never rentals or preorders.
                        for (ProductDetails.OneTimePurchaseOfferDetails offer : options) {
                            if (offer.getRentalDetails() == null && offer.getPreorderDetails() == null) {
                                products.put(id, p); offers.put(id, offer); break;
                            }
                        }
                    }
                    publish();
                }));
    }

    private void queryOwned() {
        if (querying) return;
        querying = true;
        final long revision = purchaseRevision;
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                (result, purchases) -> activity.runOnUiThread(() -> {
                    if (closed) return;
                    querying = false;
                    // A purchase update is newer than a query started before it.
                    if (revision != purchaseRevision) { queryOwned(); return; }
                    if (ok(result) && purchases != null) {
                        Set<String> present = new HashSet<>(); pending.clear();
                        for (Purchase p : purchases) {
                            if (!valid(p)) { rememberPending(p); continue; }
                            String id = GameProducts.game(p.getProducts().get(0));
                            present.add(id); deliver(id, p);
                        }
                        // Only a successful authoritative query can remove an offline entitlement.
                        for (String id : GameProducts.PAID_GAMES) if (!present.contains(id)) {
                            owned.remove(id);
                            offlineUntil.remove(id);
                            receipts.edit().remove(id + ".json").remove(id + ".signature").apply();
                        }
                        message = restoring ? (present.isEmpty() ? "No completed purchases found. Use the Google Play account that bought your games." : "Purchases restored. Download your unlocked games again at no extra charge.")
                                : "Golden Crane is free. Paid games are one-time purchases with free re-downloads.";
                    } else {
                        message = "Could not check Google Play purchases. Your previously verified unlocks are kept; try Restore purchases when connected.";
                    }
                    restoring = false; publish();
                }));
    }

    private boolean valid(Purchase p) {
        try {
            return p != null && PurchaseProof.completed(publicKey, p.getOriginalJson(), Base64.decode(p.getSignature(), Base64.DEFAULT),
                    p.getPackageName(), activity.getPackageName(), p.getPurchaseState(), p.getProducts().toArray(new String[0]),
                    p.getPurchaseToken(), p.getQuantity(), p.getPurchaseTime(), System.currentTimeMillis());
        } catch (Exception e) { return false; }
    }

    private void rememberPending(Purchase p) {
        if (p.getPurchaseState() != Purchase.PurchaseState.PENDING || !activity.getPackageName().equals(p.getPackageName())) return;
        for (String product : p.getProducts()) {
            String id = GameProducts.game(product); if (id != null) pending.add(id);
        }
    }

    private void deliver(String id, Purchase p) {
        owned.add(id); pending.remove(id);
        offlineUntil.put(id, p.isAcknowledged() || acknowledgedThisSession.contains(p.getPurchaseToken())
                ? Long.MAX_VALUE : p.getPurchaseTime() + 2L * 86400000);
        receipts.edit().putString(id + ".json", p.getOriginalJson()).putString(id + ".signature", p.getSignature()).apply();
        if (!p.isAcknowledged() && !acknowledgedThisSession.contains(p.getPurchaseToken()) && acknowledging.add(p.getPurchaseToken())) {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(),
                    result -> activity.runOnUiThread(() -> {
                        if (closed) return;
                        acknowledging.remove(p.getPurchaseToken());
                        if (ok(result)) {
                            acknowledgedThisSession.add(p.getPurchaseToken());
                            if (owned.contains(id)) offlineUntil.put(id, Long.MAX_VALUE);
                            publish(); queryOwned();
                        }
                        else { message = "Your purchase needs another check with Google Play. Reconnect and tap Restore purchases to finish confirming it."; publish(); }
                    }));
        }
    }

    private void purchasesUpdated(BillingResult result, List<Purchase> purchases) {
        if (closed) return;
        purchaseRevision++;
        if (ok(result) && purchases != null) {
            message = "Purchase received. Checking with Google Play…";
            for (Purchase p : purchases) {
                if (valid(p)) { String id = GameProducts.game(p.getProducts().get(0)); deliver(id, p); message = GameProducts.title(id) + " is unlocked. Download it whenever you’re ready; re-downloads are free."; }
                else if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) { rememberPending(p); message = "Purchase pending. Complete payment or family approval in Google Play. The game unlocks after payment is confirmed."; }
                else message = "We could not verify this purchase. Tap Restore purchases or contact support; do not pay again.";
            }
        } else if (result.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
            message = "Purchase canceled. No game was unlocked.";
        } else if (result.getResponseCode() == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            message = "You already own this game. Restoring your purchase…"; restoring = true; queryOwned();
        } else message = "The purchase did not complete. Check Google Play and try again, or restore an existing purchase.";
        publish();
    }

    public void buy(String id) {
        if (closed || GameProducts.product(id) == null) return;
        if (owns(id)) { message = "Already unlocked. Download again at no extra charge."; publish(); return; }
        if (pending.contains(id)) { message = "This purchase is awaiting payment or family approval in Google Play."; publish(); return; }
        ProductDetails p = products.get(id);
        ProductDetails.OneTimePurchaseOfferDetails offer = offers.get(id);
        if (client == null || !client.isReady() || p == null || offer == null) { refresh(false); return; }
        new AlertDialog.Builder(activity).setTitle("For parents: unlock " + GameProducts.title(id))
                .setMessage(offer.getFormattedPrice() + " one-time purchase through Google Play. No subscription. Re-download this game at no extra charge using the same Google Play account. Saved progress stays on this device.")
                .setNegativeButton("Cancel", (d, which) -> { })
                .setPositiveButton("Continue to Google Play", (d, which) -> {
                    if (closed || owns(id) || pending.contains(id)) return;
                    BillingFlowParams.ProductDetailsParams item = BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(p).setOfferToken(offer.getOfferToken()).build();
                    BillingResult result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder()
                            .setProductDetailsParamsList(java.util.Collections.singletonList(item)).build());
                    if (!ok(result)) purchasesUpdated(result, null);
                }).show();
    }

    private static boolean ok(BillingResult result) { return result.getResponseCode() == BillingClient.BillingResponseCode.OK; }

    private void publish() {
        try {
            JSONObject state = new JSONObject().put("configured", publicKey != null).put("message", message);
            JSONObject games = new JSONObject();
            for (String id : GameProducts.PAID_GAMES) {
                ProductDetails.OneTimePurchaseOfferDetails offer = offers.get(id);
                games.put(id, new JSONObject().put("owned", owns(id)).put("expiresAt", offlineUntil.containsKey(id) ? offlineUntil.get(id) : 0).put("pending", pending.contains(id))
                        .put("available", client != null && client.isReady() && offer != null)
                        .put("price", offer == null ? "" : offer.getFormattedPrice()));
            }
            state.put("games", games); snapshot = state.toString();
        } catch (Exception ignored) { snapshot = "{}"; }
        listener.changed();
    }

    public void close() { closed = true; if (client != null) client.endConnection(); }
}
