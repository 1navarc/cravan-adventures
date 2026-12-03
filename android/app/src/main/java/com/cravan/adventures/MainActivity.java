package com.cravan.adventures;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.res.Configuration;
import android.content.Intent;
import org.json.JSONObject;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.Gravity;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.FrameLayout;

import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One screen that is either the shelf (the list of adventures, a web page that ships inside the app) or an adventure
 * that was downloaded to this device. The remote's arrows and OK reach both as arrow keys and Enter.
 *
 * An adventure can also ship inside the app (assets/builtin/<name>/): it is there from the first start, needs no
 * internet and cannot be removed. If the shelf later has a newer version, the update is downloaded like any other
 * adventure, and only the files that changed are fetched.
 *
 * Back: on the shelf it closes a question, then leaves the app. Inside an adventure a short press goes to the
 * adventure first (it closes or opens the map); holding Back, or pressing it on the adventure's title screen,
 * returns to the shelf.
 */
public class MainActivity extends Activity {
    private static final String TAG = "Cravan";
    private static final String SHELF = "file:///android_asset/library/index.html";
    private static final String BUILTIN = "file:///android_asset/builtin/";
    private final Map<String, Integer> builtin = new HashMap<>();      // adventures that came inside the app, with their versions

    private WebView web;
    private FrameLayout controls;
    private DirectionPad directionPad;
    private boolean television;
    private PackStore store;
    private volatile boolean inGame;
    private final ExecutorService downloads = Executors.newSingleThreadExecutor();   // one adventure at a time; the rest wait their turn
    private final ExecutorService small = Executors.newSingleThreadExecutor();
    private final Map<String, AtomicBoolean> cancels = new ConcurrentHashMap<>();
    private final Map<String, long[]> transferProgress = new ConcurrentHashMap<>();
    private final Object defaultDownloadLock = new Object();
    private long backDown;
    private boolean backHeld;
    private String pendingLegacyId, pendingOperation, restoreId;
    private android.content.SharedPreferences progress() { return getSharedPreferences("retained_progress", MODE_PRIVATE); }
    private String legacyPackage(String id) {
        String[] choices = "moonglow".equals(id) ? new String[]{"com.cravan.moonglow"} : "wild-signal".equals(id) ? new String[]{"com.cravan.wildsignal.preview"} : "atlas".equals(id) ? new String[]{"com.cravan.atlas"} : new String[0];
        for (String pkg : choices) try { getPackageManager().getPackageInfo(pkg, 0); return pkg; } catch (Exception ignored) { }
        return null;
    }
    private void importOrRemove(String id, String operation) {
        if (legacyPackage(id) == null || progress().getBoolean("captured."+id, false)) {
            if ("remove".equals(operation)) removeReady(id); else new Shelf().playReady(id);
            return;
        }
        pendingLegacyId=id;pendingOperation=operation;
        Intent request=new Intent("com.cravan.EXPORT_PROGRESS");
        request.setClassName(legacyPackage(id), "com.paperpeak.tv.MainActivity");
        try { startActivityForResult(request, 701); }
        catch (Exception e) { js("shelf.onError("+q(id)+",'Update the separately installed game before importing its saved progress.')"); }
    }
    private void removeReady(String id) {
        store.remove(id);
        String pkg=legacyPackage(id);
        if(pkg!=null) {
            pendingLegacyId=id;
            try { Intent remove=new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:"+pkg));remove.putExtra(Intent.EXTRA_RETURN_RESULT,true);startActivityForResult(remove,702); }
            catch(Exception e) { js("shelf.onError("+q(id)+",'Downloaded files removed. Android could not open the separate app removal screen.')"); }
        }
        js("window.shelf&&shelf.refreshState()");
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==701) {
            String id=pendingLegacyId,op=pendingOperation;pendingLegacyId=null;pendingOperation=null;
            if(id==null)return;
            try {
                if(result!=RESULT_OK||data==null)throw new Exception("No progress export");
                String snapshot=data.getStringExtra("progress");
                JSONObject values=new JSONObject(snapshot);
                java.util.Iterator<String> keys=values.keys();
                while(keys.hasNext()){String k=keys.next();if(!(k.startsWith("atlas.")||k.startsWith("moonglow.")||k.startsWith("wildsignal.")||k.startsWith("cravan.rating.")))throw new Exception("Unexpected save key");if(!(values.get(k) instanceof String))throw new Exception("Invalid save");}
                if(!progress().edit().putString("backup."+id,values.toString()).putBoolean("captured."+id,true).putBoolean("restore."+id,true).commit())throw new Exception("Backup could not be saved");
                if("remove".equals(op))removeReady(id);else new Shelf().playReady(id);
            }catch(Exception e){js("window.shelf&&shelf.onError("+q(id)+",'Saved progress was not imported. Nothing was uninstalled. Install the latest game update, then try again.')");}
        }else if(request==702){js("window.shelf&&shelf.refreshState()");}
    }


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PackStore(new File(getFilesDir(), "shelf"), BuildConfig.SHELF_URL);
        try {
            String[] names = getAssets().list("builtin");
            if (names != null) for (String id : names) {
                if (!PackStore.okId(id)) continue;
                String v = asset("builtin/" + id + "/version.txt");
                if (v != null) try { builtin.put(id, Integer.parseInt(v.trim())); } catch (NumberFormatException ignore) { }
            }
        } catch (Exception ignore) { }
        web = new WebView(this);
        television = ((UiModeManager) getSystemService(UI_MODE_SERVICE)).getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        web.setBackgroundColor(0xFF14201B);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF101D2C);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        controls = new FrameLayout(this);
        LinearLayout navigation = new LinearLayout(this);
        navigation.addView(controlButton("Map", "Open game map", this::showGameMap),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout.LayoutParams exitLayout = new LinearLayout.LayoutParams(dp(48), dp(48));
        exitLayout.leftMargin = dp(8);
        navigation.addView(controlButton("Exit", "Exit to adventure library", this::showShelf), exitLayout);
        FrameLayout.LayoutParams navigationLayout = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.LEFT);
        navigationLayout.setMargins(dp(12), dp(12), dp(12), dp(12));
        controls.addView(navigation, navigationLayout);
        directionPad = new DirectionPad(this);
        addDirection("↑", "Move up", "ArrowUp", 1, 0);
        addDirection("←", "Move left", "ArrowLeft", 0, 1);
        addDirection("OK", "Interact, select or continue", "Enter", 1, 1);
        addDirection("→", "Move right", "ArrowRight", 2, 1);
        addDirection("↓", "Move down", "ArrowDown", 1, 2);
        FrameLayout.LayoutParams padLayout = new FrameLayout.LayoutParams(dp(152), dp(152), Gravity.BOTTOM | Gravity.RIGHT);
        padLayout.setMargins(dp(12), dp(12), dp(12), dp(12));
        controls.addView(directionPad, padLayout);
        root.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        hideBars();
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        // The adventures are folders of web files on this device. They are only ever fetched from the shelf address
        // built into the app, and every file is checked against the shelf's fingerprint before it is kept.
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(false);
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!inGame || !"file".equals(uri.getScheme()) || !allowedPage(uri.toString())
                        || !uri.getPath().endsWith("/index.html")) return null;
                File source = new File(uri.getPath());
                if (!source.isFile() || source.length() > (4L << 20)) return null;
                try (InputStream in = new FileInputStream(source)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    String html = out.toString("UTF-8");
                    String repaired = HtmlCompatibility.repair(html);
                    if (html.equals(repaired)) return null;
                    return new WebResourceResponse("text/html", "UTF-8",
                            new ByteArrayInputStream(repaired.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                } catch (Exception e) { return null; }
            }
            /** Nothing in the app ever leaves for a web site. */
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !allowedPage(r.getUrl().toString());
            }
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return !allowedPage(url);
            }
            @Override public void onPageFinished(WebView v, String url) {
                Log.i(TAG, "loaded " + (inGame ? "adventure" : "shelf page"));
                if (inGame && !television) {
                    v.evaluateJavascript(asset("tablet.js"), null);
                    v.evaluateJavascript(asset("tablet-map-pan.js"), null);
                }
                if(inGame&&restoreId!=null){final String id=restoreId;restoreId=null;String data=progress().getString("backup."+id,"{}");
                    v.evaluateJavascript("(function(){try{var d="+data+";Object.keys(d).forEach(function(k){localStorage.setItem(k,d[k]);});return true;}catch(e){return false;}})()",ok->{
                        if("true".equals(ok)){progress().edit().putBoolean("restore."+id,false).commit();v.reload();}
                        else {showShelf();js("shelf.onError("+q(id)+",'Could not restore progress. Your backup is safe; try again.')");}
                    });
                }
            }
        });
        web.addJavascriptInterface(new Shelf(), "CravanApp");
        web.addJavascriptInterface(new Game(), "PaperPeakApp");      // the name the adventures already call when they end
        showShelf();
    }

    private void showShelf() {
        directionPad.stop();
        inGame = false;
        controls.setVisibility(View.GONE);
        keepAwake(!cancels.isEmpty());
        web.loadUrl(SHELF);
        web.requestFocus();
        Log.i(TAG, "shelf");
    }

    private boolean allowedPage(String url) {
        if (url == null) return false;
        if (url.startsWith("file:///android_asset/library/") || url.startsWith(BUILTIN)) return true;
        try {
            Uri uri = Uri.parse(url);
            return "file".equals(uri.getScheme()) && new File(uri.getPath()).getCanonicalPath()
                    .startsWith(new File(getFilesDir(), "shelf/packs").getCanonicalPath() + File.separator);
        } catch (Exception e) { return false; }
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private Button controlButton(String text, String description, Runnable action) {
        Button button = new PaperButton(this, text);
        button.setContentDescription(description);
        if (Build.VERSION.SDK_INT >= 26) button.setTooltipText(description);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void addDirection(String text, String description, String key, int column, int row) {
        Button button = controlButton(text, description, () -> gameKey(key));
        button.setSoundEffectsEnabled(false);
        directionPad.addKey(button, column, row, !"Enter".equals(key));
    }

    private void showGameMap() {
        if (!inGame) return;
        directionPad.stop();
        web.evaluateJavascript("window.cravanOpenMap ? window.cravanOpenMap() : 'loading'", result -> {
            if (!inGame || "\"opened\"".equals(result)) return;
            String message = "\"start\"".equals(result) ? "Start or continue your adventure to open its map"
                    : "\"locked\"".equals(result) ? "Find this adventure's map first"
                    : "\"busy\"".equals(result) ? "Finish this scene to open the map"
                    : "The map is still loading";
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private void gameKey(String key) {
        if (!inGame) return;
        web.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:" + q(key)
                + ",bubbles:true,cancelable:true}));document.dispatchEvent(new KeyboardEvent('keyup',{key:"
                + q(key) + ",bubbles:true}));", null);
    }

    private void handleBack() {
        if (web == null) return;
        if (inGame) {
            web.evaluateJavascript("(function(){try{return !!(window.ppBack&&window.ppBack());}catch(x){return false;}})()", v -> {
                if (!"true".equals(v) && inGame) web.post(() -> { if (inGame) showShelf(); });
            });
        } else {
            web.evaluateJavascript("(function(){try{return !!(window.shelf&&window.shelf.back());}catch(x){return false;}})()", v -> {
                if (!"true".equals(v) && !inGame) finish();
            });
        }
    }

    @Override public void onBackPressed() { handleBack(); }

    /** A small text file from inside the app, or null. */
    private String asset(String path) {
        try (InputStream in = getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) { return null; }
    }

    private int builtinVersion(String id) { Integer v = builtin.get(id); return v == null ? -1 : v; }

    private void js(final String code) { runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); }); }
    private static String q(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c < 0x20 || c == 0x2028 || c == 0x2029 || c == '<') b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    /** What the shelf page can ask the app to do. None of it works while an adventure is on screen. */
    public class Shelf {
        @JavascriptInterface public String base() { return BuildConfig.SHELF_URL; }
        @JavascriptInterface public String device() { return television ? "tv" : "tablet"; }
        @JavascriptInterface public String cached() {
            String last = store.cachedCatalog();
            return last == null ? asset("library/catalog.json") : last;
        }
        @JavascriptInterface public String transfers() {
            JSONObject result = new JSONObject();
            for (String id : cancels.keySet()) try {
                long[] p = transferProgress.get(id);
                JSONObject item = new JSONObject();
                item.put("done", p == null ? 0 : p[0]);
                item.put("total", p == null ? 0 : p[1]);
                result.put(id, item);
            } catch (Exception ignored) { }
            return result.toString();
        }
        @JavascriptInterface public String importedGames() {
            JSONObject data=new JSONObject();for(String id:new String[]{"moonglow","wild-signal","atlas"})try{data.put(id,progress().getBoolean("captured."+id,false));}catch(Exception ignored){}return data.toString();
        }
        @JavascriptInterface public String nativeGames() {
            JSONObject games = new JSONObject();
            for (String id : new String[]{"wild-signal", "moonglow", "atlas"}) {
                try { games.put(id, getPackageManager().getPackageInfo(legacyPackage(id), 0).versionCode); }
                catch (Exception ignored) { }
            }
            return games.toString();
        }
        @JavascriptInterface public void playNative(String id) {
            if (inGame) return;
            final String pkg = legacyPackage(id);
            if (pkg == null) return;
            runOnUiThread(() -> {
                try {
                    Intent launch = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                    if (launch == null) launch = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (launch == null) throw new IllegalStateException("Game is not installed");
                    startActivity(launch);
                    Log.i(TAG, "launching installed game " + pkg);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "This game is not installed. Return to the shelf and try again.", Toast.LENGTH_LONG).show();
                    Log.e(TAG, "Cannot launch " + pkg, e);
                }
            });
        }


        /** {"free": bytes, "packs": {"moon-rescue": 4}, "builtin": {"paper-peak": 6}, "busy": ["lost-symphony"]}: what was downloaded, what came with the app, and what is still downloading. */
        @JavascriptInterface public String installed() {
            if (inGame) return "{}";
            StringBuilder b = new StringBuilder("{\"free\":").append(store.freeBytes()).append(",\"packs\":{");
            boolean first = true;
            for (String id : store.installedIds()) {
                if (!first) b.append(',');
                first = false;
                b.append('"').append(id).append("\":").append(store.installedVersion(id));
            }
            b.append("},\"builtin\":{");
            first = true;
            for (Map.Entry<String, Integer> e : builtin.entrySet()) {
                if (!first) b.append(',');
                first = false;
                b.append('"').append(e.getKey()).append("\":").append(e.getValue());
            }
            b.append("},\"busy\":[");
            first = true;
            for (String id : cancels.keySet()) {
                if (!first) b.append(',');
                first = false;
                b.append('"').append(id).append('"');
            }
            return b.append("]}").toString();
        }

        @JavascriptInterface public String coverUrl(String id) {
            if (inGame || !PackStore.okId(id)) return "";
            File f = store.cover(id);
            if (f.isFile() && store.installedVersion(id) >= 0) return Uri.fromFile(f).toString();
            return "file:///android_asset/library/covers/" + id + ".jpg";
        }

        /** Fetches the list of adventures; with no internet, hands back the list as last seen. */
        @JavascriptInterface public void refresh() {
            if (inGame) return;
            small.execute(() -> {
                try {
                    String text = store.fetchCatalog();
                    js("window.shelf&&shelf.onCatalog(" + q(text) + ",true)");
                } catch (Exception e) {
                    Log.i(TAG, "catalog: " + e.getMessage());
                    String last = cached();
                    js("window.shelf&&shelf.onCatalog(" + q(last) + ",false)");
                }
            });
        }

        /** First online library visit starts the starter game once; cancellation/removal stays respected. */
        @JavascriptInterface public void downloadDefault() {
            synchronized (defaultDownloadLock) {
                if (inGame) return;
                android.content.SharedPreferences setup = getSharedPreferences("library_setup", MODE_PRIVATE);
                String key = "golden_crane_default_started_v1";
                if (setup.getBoolean(key, false)) return;
                if (!setup.edit().putBoolean(key, true).commit()) return;
                if (store.installedVersion("golden-crane") >= 0 || builtinVersion("golden-crane") >= 0
                        || cancels.containsKey("golden-crane")) return;
                download("golden-crane", "packs/golden-crane/");
            }
        }

        @JavascriptInterface public void download(final String id, final String path) {
            if (inGame || !PackStore.okId(id) || cancels.containsKey(id)) return;
            final AtomicBoolean cancel = new AtomicBoolean();
            cancels.put(id, cancel);
            final PackStore.Seed seed = !builtin.containsKey(id) ? null : file -> {
                try { return getAssets().open("builtin/" + id + "/files/" + file); } catch (Exception e) { return null; }
            };
            keepAwake(true);
            downloads.execute(() -> {
                final long[] told = {0};
                try {
                    if (cancel.get()) throw new PackStore.Cancelled();
                    int v = store.install(id, path, (done, total) -> {
                        transferProgress.put(id, new long[]{done, total});
                        long now = System.currentTimeMillis();
                        synchronized (told) { if (now - told[0] < 200 && done < total) return; told[0] = now; }
                        js("window.shelf&&shelf.onProgress(" + q(id) + "," + done + "," + total + ")");
                    }, cancel, seed);
                    cancels.remove(id);         // off the "still downloading" list before the page is told, so it never sees a finished download as waiting
                    Log.i(TAG, "installed " + id + " v" + v);
                    js("window.shelf&&shelf.onDone(" + q(id) + "," + v + ")");
                } catch (PackStore.Cancelled c) {
                    cancels.remove(id);
                    Log.i(TAG, "cancelled " + id);
                    js("window.shelf&&shelf.onCancelled(" + q(id) + ")");
                } catch (Exception e) {
                    cancels.remove(id);
                    Log.i(TAG, "failed " + id + ": " + e);
                    String m = e.getMessage() == null ? "" : e.getMessage();
                    String say = m.contains("free space") ? "There is not enough free space on this device."
                            : m.contains("newer app") ? "This adventure needs a newer version of the app."
                            : "The download did not finish. Check the internet connection and try again.";
                    js("window.shelf&&shelf.onError(" + q(id) + "," + q(say) + ")");
                } finally {
                    cancels.remove(id);
                    transferProgress.remove(id);
                    if (cancels.isEmpty()) keepAwake(false);
                }
            });
        }

        @JavascriptInterface public void cancel(String id) {
            AtomicBoolean c = cancels.get(id);
            if (c != null) c.set(true);
        }

        @JavascriptInterface public void remove(String id) {
            if(inGame||!PackStore.okId(id)||cancels.containsKey(id))return;
            runOnUiThread(() -> importOrRemove(id,"remove"));
        }

        @JavascriptInterface public void play(final String id) {
            if (inGame || !PackStore.okId(id) || cancels.containsKey(id)) return;
            runOnUiThread(() -> importOrRemove(id,"play"));
        }
        private void playReady(final String id) {
            if (inGame || !PackStore.okId(id)) return;
            restoreId=progress().getBoolean("restore."+id,false)?id:null;
            final int got = store.installedVersion(id), came = builtinVersion(id);
            if (got < 0 && came < 0) return;
            // a downloaded copy wins when it is at least as new as the one that came with the app
            final String url = (got >= 0 && got >= came ? Uri.fromFile(store.index(id)).toString() : BUILTIN + id + "/files/index.html") + (television ? "?tv=1" : "?tv=1&tablet=1");
            runOnUiThread(() -> {
                inGame = true;
                controls.setVisibility(television ? View.GONE : View.VISIBLE);
                keepAwake(true);
                web.loadUrl(url);
                web.requestFocus();
                Toast.makeText(MainActivity.this, television ? "Hold Back to return to your adventures" : "Hold or slide on the corner arrows to move · Tap OK to interact", Toast.LENGTH_LONG).show();
                Log.i(TAG, "playing " + id);
            });
        }

        @JavascriptInterface public void exit() { runOnUiThread(() -> { if (!inGame) finish(); }); }
    }

    /** What an adventure can ask: after its ending it calls close(), which brings back the shelf. */
    public class Game {
        @JavascriptInterface public void close() { runOnUiThread(() -> { if (inGame) showShelf(); }); }
    }

    private void keepAwake(final boolean on) {
        runOnUiThread(() -> {
            if (on || inGame) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }

    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (!has && directionPad != null) directionPad.stop();
        if (has) hideBars();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount() == 0) { backDown = e.getEventTime(); backHeld = false; }
            else if (inGame && !backHeld && (e.isLongPress() || e.getEventTime() - backDown > 650)) {
                backHeld = true;                       // held: back to the shelf
                web.post(() -> { if (inGame) showShelf(); });      // after this key press is dealt with: loading a page from inside it can freeze the screen
            }
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_UP) {
            if (backHeld) { backHeld = false; return true; }
            handleBack();
        }
        return true;
    }

    @Override protected void onPause() { directionPad.stop(); super.onPause(); web.onPause(); web.evaluateJavascript("document.querySelectorAll('audio').forEach(function(a){a.pause();})", null); }
    @Override protected void onResume() { super.onResume(); web.onResume(); hideBars(); if(!inGame)js("window.shelf&&shelf.refreshState()"); }
    @Override protected void onDestroy() { for (AtomicBoolean c : cancels.values()) c.set(true); downloads.shutdownNow(); small.shutdownNow(); web.destroy(); web = null; super.onDestroy(); }
}
