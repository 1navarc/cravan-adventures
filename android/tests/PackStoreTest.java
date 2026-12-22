import com.cravan.adventures.PackStore;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.*;

/** Runs the adventure store against a small web server on this computer and checks every promise it makes. */
public class PackStoreTest {
    static final Map<String, Integer> hits = new ConcurrentHashMap<>();
    static volatile File serve;
    static int pass = 0, fail = 0;
    static void check(String what, boolean ok) { if (ok) pass++; else fail++; System.out.println((ok ? "  ok    " : "  FAIL  ") + what); }
    static String sha(byte[] b) throws Exception { StringBuilder sb = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-1").digest(b)) sb.append(String.format("%02x", x)); return sb.toString(); }
    static void put(File dir, String path, byte[] data) throws IOException { File f = new File(dir, path); f.getParentFile().mkdirs(); Files.write(f.toPath(), data); }
    static byte[] bytes(int n, int seed) { byte[] b = new byte[n]; new Random(seed).nextBytes(b); return b; }
    /** Writes a tiny adventure "demo" at the given version. files: path -> content. lie: a path whose listed fingerprint is wrong. */
    static void shelf(File dir, int version, Map<String, byte[]> files, String lie, String extraLine) throws Exception {
        File p = new File(dir, "packs/demo"); PackStoreTestUtil.wipe(new File(p, "files"));
        StringBuilder m = new StringBuilder("cravan-pack 1\nid demo\nversion " + version + "\n");
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            put(p, "files/" + e.getKey(), e.getValue());
            m.append(e.getKey().equals(lie) ? "0000000000000000000000000000000000000000" : sha(e.getValue())).append(' ').append(e.getValue().length).append(' ').append(e.getKey()).append('\n');
        }
        if (extraLine != null) m.append(extraLine).append('\n');
        put(p, "manifest.txt", m.toString().getBytes(StandardCharsets.UTF_8));
        put(p, "cover.jpg", bytes(900, 5));
        put(dir, "catalog.json", ("{\"shelf\":1,\"packs\":[{\"id\":\"demo\",\"version\":" + version + ",\"path\":\"packs/demo/\"}]}").getBytes(StandardCharsets.UTF_8));
    }
    static HttpServer srv;
    static java.util.concurrent.ExecutorService pool;
    static File tmp;

    /** Always stops the local server and exits: a failure or an unexpected exception exits with 1, never hangs. */
    public static void main(String[] a) {
        int code;
        try {
            run(a);
            code = fail == 0 ? 0 : 1;
        } catch (Throwable t) {
            fail++;
            System.out.println("  FAIL  stopped by an unexpected error: " + t);
            t.printStackTrace(System.out);
            code = 1;
        } finally {
            try {
                if (srv != null) srv.stop(0);
                if (pool != null) pool.shutdownNow();
                PackStoreTestUtil.wipe(tmp);
            } catch (Throwable cleanup) {
                System.out.println("  note  cleanup failed: " + cleanup);
            }
        }
        System.out.println("\n" + pass + " passed, " + fail + " failed");
        System.exit(code);
    }

    static void run(String[] a) throws Exception {
        tmp = Files.createTempDirectory("shelf").toFile();
        File web = new File(tmp, "web"), dev = new File(tmp, "device");
        serve = web;
        srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.createContext("/", ex -> {
            String p = ex.getRequestURI().getPath(); hits.merge(p, 1, Integer::sum);
            File f = new File(serve, p.substring(1));
            if (!f.isFile()) { ex.sendResponseHeaders(404, -1); ex.close(); return; }
            ex.sendResponseHeaders(200, f.length());
            try (OutputStream o = ex.getResponseBody(); InputStream in = new FileInputStream(f)) { byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) > 0) { o.write(buf, 0, n); if (p.contains("slow")) try { Thread.sleep(15); } catch (InterruptedException e) { } } }
        });
        // Daemon threads, so the server can never keep the test running after main has finished.
        pool = java.util.concurrent.Executors.newFixedThreadPool(8, r -> { Thread t = new Thread(r, "shelf-server"); t.setDaemon(true); return t; });
        srv.setExecutor(pool); srv.start();
        String base = "http://127.0.0.1:" + srv.getAddress().getPort() + "/";
        PackStore st = new PackStore(dev, base);
        AtomicBoolean no = new AtomicBoolean();

        System.out.println("1. a first download");
        Map<String, byte[]> v1 = new LinkedHashMap<>();
        v1.put("index.html", "<h1>one</h1>".getBytes()); v1.put("img/a.webp", bytes(40000, 1)); v1.put("img/b.webp", bytes(30000, 2)); v1.put("audio/x.mp3", bytes(90000, 3)); v1.put("audio/old.mp3", bytes(5000, 4));
        shelf(web, 1, v1, null, null);
        check("the list of adventures arrives and is kept for offline", st.fetchCatalog().contains("\"demo\"") && st.cachedCatalog().contains("\"demo\""));
        check("nothing is installed before downloading", st.installedVersion("demo") == -1 && st.installedIds().isEmpty());
        final long[] last = {0, 0}; final boolean[] mono = {true};
        int got = st.install("demo", "packs/demo/", (d, t) -> { synchronized (last) { last[1] = t; if (d > t) mono[0] = false; last[0] = Math.max(last[0], d); } }, no);
        check("it reports version 1 as installed", got == 1 && st.installedVersion("demo") == 1 && st.installedIds().equals(Arrays.asList("demo")));
        check("every file is in place and identical", sha(Files.readAllBytes(st.index("demo").toPath())).equals(sha(v1.get("index.html"))) && Arrays.equals(Files.readAllBytes(new File(st.index("demo").getParentFile(), "audio/x.mp3").toPath()), v1.get("audio/x.mp3")));
        check("progress never passes the total and ends on it", mono[0] && last[0] == last[1] && last[1] == 165012L);
        check("the cover picture came too", st.cover("demo").isFile());

        System.out.println("2. an update fetches only what changed");
        hits.clear();
        Map<String, byte[]> v2 = new LinkedHashMap<>(v1); v2.put("audio/x.mp3", bytes(95000, 33)); v2.remove("audio/old.mp3"); v2.put("img/new.webp", bytes(1000, 9));
        shelf(web, 2, v2, null, null);
        got = st.install("demo", "packs/demo/", (d, t) -> { }, no);
        check("version 2 is installed", got == 2 && st.installedVersion("demo") == 2);
        check("only the changed and new files were downloaded", hits.getOrDefault("/packs/demo/files/audio/x.mp3", 0) == 1 && hits.getOrDefault("/packs/demo/files/img/new.webp", 0) == 1 && !hits.containsKey("/packs/demo/files/img/a.webp") && !hits.containsKey("/packs/demo/files/index.html"));
        check("the changed file has its new contents", Arrays.equals(Files.readAllBytes(new File(st.index("demo").getParentFile(), "audio/x.mp3").toPath()), v2.get("audio/x.mp3")));
        check("a file dropped from the adventure is gone", !new File(st.index("demo").getParentFile(), "audio/old.mp3").exists());

        System.out.println("3. a damaged download never replaces a working adventure");
        Map<String, byte[]> v3 = new LinkedHashMap<>(v2); v3.put("index.html", "<h1>three</h1>".getBytes());
        shelf(web, 3, v3, "index.html", null);
        String err = ""; try { st.install("demo", "packs/demo/", (d, t) -> { }, no); } catch (IOException e) { err = e.getMessage(); }
        check("the download is refused (" + err + ")", err.contains("damaged"));
        check("version 2 is still installed and unchanged", st.installedVersion("demo") == 2 && new String(Files.readAllBytes(st.index("demo").toPath())).equals("<h1>one</h1>"));

        System.out.println("4. a file list that tries to write outside its folder is refused");
        shelf(web, 4, v2, null, sha("x".getBytes()) + " 1 ../../escape.txt");
        err = ""; try { st.install("demo", "packs/demo/", (d, t) -> { }, no); } catch (IOException e) { err = e.getMessage(); }
        check("refused (" + err + ")", err.equals("bad file list") && !new File(dev, "escape.txt").exists() && !new File(dev, "packs/escape.txt").exists());
        err = ""; try { st.install("demo", "../other/", (d, t) -> { }, no); } catch (IOException e) { err = e.getMessage(); }
        check("a bad address is refused (" + err + ")", err.equals("bad adventure address"));
        err = ""; try { st.install("other", "packs/demo/", (d, t) -> { }, no); } catch (IOException e) { err = e.getMessage(); }
        check("a list for a different adventure is refused (" + err + ")", err.contains("different adventure"));
        check("version 2 is still the one installed", st.installedVersion("demo") == 2);

        System.out.println("5. removing");
        st.remove("demo");
        check("the adventure and its files are gone", st.installedVersion("demo") == -1 && !new File(dev, "packs/demo").exists() && !new File(dev, "packs/demo.new").exists() && st.installedIds().isEmpty());

        System.out.println("6. cancelling part way, then carrying on");
        Map<String, byte[]> big = new LinkedHashMap<>(); big.put("index.html", "<h1>big</h1>".getBytes());
        for (int i = 0; i < 12; i++) big.put("img/slow" + i + ".webp", bytes(120000, 100 + i));
        shelf(web, 5, big, null, null); hits.clear();
        AtomicBoolean cancel = new AtomicBoolean(); boolean cancelled = false;
        try { st.install("demo", "packs/demo/", (d, t) -> { if (d > t / 3) cancel.set(true); }, cancel); } catch (PackStore.Cancelled c) { cancelled = true; }
        check("the download stops when asked", cancelled && st.installedVersion("demo") == -1);
        int before = 0; for (String k : hits.keySet()) if (k.contains("/files/")) before += hits.get(k);
        hits.clear();
        got = st.install("demo", "packs/demo/", (d, t) -> { }, new AtomicBoolean());
        int after = 0; for (String k : hits.keySet()) if (k.contains("/files/")) after += hits.get(k);
        check("downloading again finishes it (version " + got + ")", got == 5 && st.installedVersion("demo") == 5);
        check("and does not fetch again the files that were already complete (" + after + " of 13 fetched the second time)", after < 13);
        st.remove("demo");

        System.out.println("7. updating an adventure that came inside the app");
        final Map<String, byte[]> inApp = new LinkedHashMap<>(v1);          // the copy shipped in the app is version 1
        Map<String, byte[]> v6 = new LinkedHashMap<>(v1); v6.put("audio/x.mp3", bytes(70000, 66));
        shelf(web, 6, v6, null, null); hits.clear();
        got = st.install("demo", "packs/demo/", (d, t) -> { }, new AtomicBoolean(), path -> inApp.containsKey(path) ? new ByteArrayInputStream(inApp.get(path)) : null);
        int fetched = 0; for (String k : hits.keySet()) if (k.contains("/files/")) fetched += hits.get(k);
        check("the update installs (version " + got + ")", got == 6 && st.installedVersion("demo") == 6);
        check("only the one changed file was downloaded; the rest came from the app's own copy (" + fetched + " fetched)", fetched == 1 && hits.containsKey("/packs/demo/files/audio/x.mp3"));
        check("the changed file is the new one", Arrays.equals(Files.readAllBytes(new File(st.index("demo").getParentFile(), "audio/x.mp3").toPath()), v6.get("audio/x.mp3")));
        st.remove("demo");

        System.out.println("8. interrupted update recovery");
        shelf(web, 7, v2, null, null);
        st.install("demo", "packs/demo/", (d, t) -> {}, new AtomicBoolean());
        File live = new File(dev, "packs/demo"), old = new File(dev, "packs/demo.old");
        check("simulate the app stopping after moving the old version", live.renameTo(old));
        PackStore recovered = new PackStore(dev, base);
        check("the working version is recovered on next launch", recovered.installedVersion("demo") == 7 && !old.exists());
        String duplicate = sha(v2.get("index.html")) + " " + v2.get("index.html").length + " index.html";
        shelf(web, 8, v2, null, duplicate);
        err = "";
        try { recovered.install("demo", "packs/demo/", (d, t) -> {}, new AtomicBoolean()); } catch (IOException e) { err = e.getMessage(); }
        check("duplicate manifest paths are refused without replacing the game", err.equals("bad file list") && recovered.installedVersion("demo") == 7);
        recovered.remove("demo");

        if (a.length > 0) {
            System.out.println("8. the real adventures, from " + a[0]);
            serve = new File(a[0]);
            for (String id : new String[]{"paper-peak", "moon-rescue", "lost-symphony", "golden-crane", "wild-signal", "moonglow", "atlas"}) {
                long t0 = System.currentTimeMillis();
                int v = st.install(id, "packs/" + id + "/", (d, t) -> { }, new AtomicBoolean());
                int n = 0, bad = 0;
                for (String ln : new String(Files.readAllBytes(new File(a[0], "packs/" + id + "/manifest.txt").toPath())).split("\n")) {
                    String[] p = ln.split(" "); if (p.length != 3 || p[0].length() != 40) continue; n++;
                    File f = new File(st.index(id).getParentFile(), p[2]);
                    if (!f.isFile() || !sha(Files.readAllBytes(f.toPath())).equals(p[0])) bad++;
                }
                check(id + ": version " + v + ", " + n + " files all identical to the originals, in " + (System.currentTimeMillis() - t0) / 1000.0 + " s", bad == 0 && n >= (id.equals("atlas") ? 23 : 250) && st.installedVersion(id) == v);
            }
            check("all seven are listed as installed", st.installedIds().equals(Arrays.asList("atlas", "golden-crane", "lost-symphony", "moon-rescue", "moonglow", "paper-peak", "wild-signal")));
            st.remove("moon-rescue");
            check("removing one leaves the other six", st.installedIds().equals(Arrays.asList("atlas", "golden-crane", "lost-symphony", "moonglow", "paper-peak", "wild-signal")));
        }
    }
}
class PackStoreTestUtil { static void wipe(File f) { if (f == null || !f.exists()) return; File[] k = f.listFiles(); if (k != null) for (File x : k) wipe(x); f.delete(); } }
