package com.cravan.adventures;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputType;
import android.util.Base64;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The "Have an access code?" button. It stands beside Google Play purchases and never changes them: a game is open when
 * it was bought or when a current access code is on this device. The shelf is only asked for the access record after
 * someone enters a code, so nobody else's device makes that request.
 */
public final class GameAccess {
    private static final long CHECK_EVERY = 600000L;
    private final Activity activity;
    private final PackStore store;
    private final Executor background;
    private final Runnable changed;
    private final AccessPass pass;
    private volatile boolean closed, busy;
    private long lastTry;

    public GameAccess(Activity activity, PackStore store, Executor background, Runnable changed) {
        this.activity = activity;
        this.store = store;
        this.background = background;
        this.changed = changed;
        final SharedPreferences saved = activity.getSharedPreferences("access_pass", Activity.MODE_PRIVATE);
        byte[] key = null;
        try { if (!BuildConfig.ACCESS_PUBLIC_KEY.isEmpty()) key = Base64.decode(BuildConfig.ACCESS_PUBLIC_KEY, Base64.DEFAULT); } catch (Exception ignored) { }
        pass = new AccessPass(key, new AccessPass.Vault() {
            @Override public String get(String name) { return saved.getString(name, null); }
            @Override public void put(Map<String, String> values) {
                SharedPreferences.Editor edit = saved.edit();
                for (Map.Entry<String, String> e : values.entrySet()) {
                    if (e.getValue() == null) edit.remove(e.getKey()); else edit.putString(e.getKey(), e.getValue());
                }
                edit.apply();
            }
        }, System::currentTimeMillis);
    }

    /** Only the paid games, by the app's own list; the shelf cannot add to it. */
    public boolean opens(String id) { return GameProducts.product(id) != null && pass.open(); }

    /** {"held": true, "until": 1800000000000} for the shelf page to show. The page cannot open anything itself. */
    public String state() {
        try { return new JSONObject().put("held", pass.held()).put("until", pass.until()).toString(); } catch (Exception e) { return "{}"; }
    }

    /** Asks the shelf whether the code on this device is still current. Does nothing when there is none. */
    public void refresh() {
        long now = System.currentTimeMillis();
        if (closed || busy || !pass.held() || (pass.open() && now >= lastTry && now - lastTry < CHECK_EVERY)) return;
        lastTry = now;
        busy = true;
        background.execute(() -> {
            AccessPass.Answer answer = pass.recheck(record());
            busy = false;
            activity.runOnUiThread(() -> {
                if (closed) return;
                changed.run();
                if (answer == AccessPass.Answer.ENDED) Toast.makeText(activity, "The access code on this device has ended.", Toast.LENGTH_LONG).show();
            });
        });
    }

    /** The button on the shelf. */
    public void ask() {
        if (closed || busy || activity.isFinishing()) return;
        if (pass.held()) {
            new AlertDialog.Builder(activity).setTitle("Access code")
                    .setMessage(pass.open() ? "An access code is on. Every game is open on this device."
                            : "An access code is on this device, but it needs to be checked. Connect to the internet, then choose Refresh library.")
                    .setPositiveButton("Keep it on", null)
                    .setNegativeButton("Turn off here", (d, which) -> { pass.putAway(); changed.run(); }).show();
            return;
        }
        askForCode("");
    }

    private void askForCode(String typed) {
        final EditText box = new EditText(activity);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.setImeOptions(EditorInfo.IME_ACTION_DONE);
        box.setSingleLine(true);
        box.setHint("XXXX-XXXX-XXXX-XXXX-XXXX");
        box.setContentDescription("Access code");
        box.setText(typed);
        box.setSelection(box.getText().length());
        FrameLayout frame = new FrameLayout(activity);
        int side = Math.round(22 * activity.getResources().getDisplayMetrics().density);
        frame.setPadding(side, 0, side, 0);
        frame.addView(box, new FrameLayout.LayoutParams(-1, -2));
        final AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Enter an access code")
                .setMessage("A code opens every game without buying. Most people do not need one.")
                .setView(frame)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open games", (d, which) -> check(box.getText().toString()))
                .create();
        box.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            dialog.dismiss();
            check(box.getText().toString());
            return true;
        });
        dialog.show();
    }

    private void check(final String typed) {
        if (closed || busy) return;
        busy = true;
        Toast.makeText(activity, "Checking the code…", Toast.LENGTH_SHORT).show();
        background.execute(() -> {
            // A mistyped code is answered here; only something that could be a code asks the shelf.
            AccessPass.Answer answer = AccessPass.clean(typed) == null ? AccessPass.Answer.WRONG : pass.enter(typed, record());
            busy = false;
            activity.runOnUiThread(() -> {
                if (closed || activity.isFinishing()) return;
                changed.run();
                if (answer == AccessPass.Answer.OPEN) {
                    new AlertDialog.Builder(activity).setTitle("Every game is open")
                            .setMessage("Choose Download on Moon Rescue or Paper Peak, then Play.")
                            .setPositiveButton("OK", null).show();
                } else {
                    new AlertDialog.Builder(activity)
                            .setTitle(answer == AccessPass.Answer.WRONG ? "That code did not work" : "Could not check the code")
                            .setMessage(answer == AccessPass.Answer.WRONG ? "Check each letter and number, then try again."
                                    : "Check the internet connection, then try again.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Try again", (d, which) -> askForCode(typed)).show();
                }
            });
        });
    }

    private String record() { try { return store.fetchAccess(); } catch (Exception e) { return null; } }

    public void close() { closed = true; }
}
