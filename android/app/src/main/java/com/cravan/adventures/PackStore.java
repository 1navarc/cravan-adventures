package com.cravan.adventures;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * The adventures kept on this device, and how they get here.
 *
 * The shelf on the internet is a folder: catalog.json lists the adventures, and each adventure has a manifest.txt
 * naming every file with its size and fingerprint. An adventure is downloaded file by file into a waiting folder,
 * each file checked against its fingerprint, and only swapped into place once every file is there. So a download
 * that stops half way can be picked up later, an update only fetches the files that changed, and a half-finished
 * adventure is never played.
 *
 * This class uses nothing from Android, so it can be run and tested on any computer.
 */
public final class PackStore {
    /** Told how many bytes are in place so far, out of the adventure's total. */
    public interface Progress { void at(long done, long total); }
    /** Somewhere else an adventure's files may already be, such as the copy that ships inside the app. Returns null when it has no such file. */
    public interface Seed { InputStream open(String path) throws IOException; }
    /** Thrown when the person cancels a download. What was fetched so far is kept for next time. */
    public static final class Cancelled extends IOException { Cancelled() { super("cancelled"); } }

    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,40}");
    private static final Pattern PATH = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]*(/[A-Za-z0-9_][A-Za-z0-9_.-]*)*");
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{40}");
    private static final int THREADS = 4, TRIES = 3;

    private final File root;
    private final String base;

    /** root: a private folder of the app. base: the shelf's address, ending in a slash. */
    public PackStore(File root, String base) {
        if (!base.endsWith("/")) throw new IllegalArgumentException("base must end with /");
        if (!(base.startsWith("https://") || base.startsWith("http://10.0.2.2:") || base.startsWith("http://127.0.0.1:")))
            throw new IllegalArgumentException("the shelf must be an https address");
        this.root = root;
        this.base = base;
        new File(root, "packs").mkdirs();
        // Recover the working version if Android stopped the app during an update swap.
        File[] leftovers = new File(root, "packs").listFiles();
        if (leftovers != null) for (File old : leftovers) {
            if (!old.getName().endsWith(".old")) continue;
            String id = old.getName().substring(0, old.getName().length() - 4);
            if (!okId(id)) continue;
            if (!live(id).exists()) old.renameTo(live(id));
            else deleteTree(old);
        }
    }

    public static boolean okId(String s) { return s != null && ID.matcher(s).matches(); }
    /** A path that stays inside its folder: plain names separated by slashes, no "..", no leading slash. */
    public static boolean okPath(String s) { return s != null && s.length() < 200 && PATH.matcher(s).matches() && !s.contains(".."); }

    // ---- what is on the shelf ----

    /** Fetches the list of adventures and keeps a copy for when there is no internet. */
    public String fetchCatalog() throws IOException {
        String text = new String(get(base + "catalog.json", 1 << 20), StandardCharsets.UTF_8);
        if (!text.trim().startsWith("{")) throw new IOException("the shelf did not answer with a list");
        write(new File(root, "catalog.json"), text.getBytes(StandardCharsets.UTF_8));
        return text;
    }

    /** The signed access record, exactly as the shelf holds it. AccessPass decides whether to believe it. */
    public String fetchAccess() throws IOException {
        return new String(get(base + "access.txt", 8192), StandardCharsets.UTF_8);
    }

    /** The list as last fetched, or null if it never was. */
    public String cachedCatalog() {
        File f = new File(root, "catalog.json");
        try { return f.isFile() ? new String(readAll(f), StandardCharsets.UTF_8) : null; } catch (IOException e) { return null; }
    }

    // ---- what is on this device ----

    private File live(String id) { return new File(new File(root, "packs"), id); }
    private File stage(String id) { return new File(new File(root, "packs"), id + ".new"); }

    /** The version of an adventure that is ready to play here, or -1. */
    public int installedVersion(String id) {
        if (!okId(id)) return -1;
        File f = new File(live(id), "installed.txt");
        try { return f.isFile() && index(id).isFile() ? Integer.parseInt(new String(readAll(f), StandardCharsets.UTF_8).trim()) : -1; }
        catch (Exception e) { return -1; }
    }

    /** Every adventure ready to play here. */
    public List<String> installedIds() {
        List<String> out = new ArrayList<>();
        File[] kids = new File(root, "packs").listFiles();
        if (kids != null) for (File k : kids) if (k.isDirectory() && okId(k.getName()) && installedVersion(k.getName()) >= 0) out.add(k.getName());
        java.util.Collections.sort(out);
        return out;
    }

    public File index(String id) { return new File(new File(live(id), "files"), "index.html"); }
    public File cover(String id) { return new File(live(id), "cover.jpg"); }
    public long freeBytes() { return root.getUsableSpace(); }

    /** Takes an adventure off this device, along with anything half downloaded. */
    public void remove(String id) {
        if (!okId(id)) return;
        deleteTree(live(id));
        deleteTree(stage(id));
        deleteTree(new File(live(id).getPath() + ".old"));
    }

    // ---- getting an adventure ----

    private static final class Entry { String sha; long size; String path; }

    /**
     * Downloads (or updates) one adventure. relPath is its folder on the shelf, from the catalog, such as "packs/moon-rescue/".
     * Returns the version now on the device.
     */
    public int install(String id, String relPath, Progress progress, AtomicBoolean cancel) throws IOException { return install(id, relPath, progress, cancel, null); }

    /** The same, with a seed: any file the seed already holds unchanged is copied from it and not downloaded. */
    public int install(String id, String relPath, Progress progress, AtomicBoolean cancel, final Seed seed) throws IOException {
        if (!okId(id)) throw new IOException("bad adventure name");
        if (relPath == null || !relPath.endsWith("/") || !okPath(relPath.substring(0, relPath.length() - 1))) throw new IOException("bad adventure address");
        final String from = base + relPath;

        // the list of files
        String manifest = new String(get(from + "manifest.txt", 4 << 20), StandardCharsets.UTF_8);
        String[] lines = manifest.split("\n");
        if (lines.length < 4 || !lines[0].trim().equals("cravan-pack 1")) throw new IOException("this adventure needs a newer app");
        if (!lines[1].trim().equals("id " + id)) throw new IOException("the shelf sent a different adventure");
        final int version;
        try {
            if (!lines[2].trim().matches("version [0-9]+")) throw new NumberFormatException();
            version = Integer.parseInt(lines[2].trim().substring("version ".length()));
        } catch (Exception e) { throw new IOException("bad file list"); }
        final List<Entry> entries = new ArrayList<>();
        final Set<String> paths = new HashSet<>();
        long sum = 0;
        boolean hasIndex = false;
        for (int i = 3; i < lines.length; i++) {
            String ln = lines[i].trim();
            if (ln.isEmpty()) continue;
            String[] p = ln.split(" ");
            if (p.length != 3 || !SHA.matcher(p[0]).matches() || !okPath(p[2])) throw new IOException("bad file list");
            Entry e = new Entry();
            e.sha = p[0];
            try { e.size = Long.parseLong(p[1]); } catch (NumberFormatException x) { throw new IOException("bad file list"); }
            if (e.size < 0 || e.size > (200L << 20)) throw new IOException("bad file list");
            e.path = p[2];
            if (!paths.add(e.path)) throw new IOException("bad file list");
            if (e.path.equals("index.html")) hasIndex = true;
            entries.add(e);
            sum += e.size;
        }
        if (!hasIndex) throw new IOException("bad file list");
        final long total = sum;
        if (root.getUsableSpace() < total + (20L << 20)) throw new IOException("not enough free space");

        final File stage = stage(id), stageFiles = new File(stage, "files"), liveFiles = new File(live(id), "files");
        stageFiles.mkdirs();
        final String stageRoot = stageFiles.getCanonicalPath() + File.separator;
        final AtomicLong done = new AtomicLong();
        final AtomicBoolean failed = new AtomicBoolean();
        final IOException[] why = new IOException[1];

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<?>> waits = new ArrayList<>();
        for (final Entry e : entries) {
            waits.add(pool.submit(() -> {
                if (failed.get() || cancel.get()) return;
                try {
                    File target = new File(stageFiles, e.path);
                    if (!target.getCanonicalPath().startsWith(stageRoot)) throw new IOException("bad file list");
                    if (matches(target, e)) { done.addAndGet(e.size); progress.at(done.get(), total); return; }
                    target.getParentFile().mkdirs();
                    File have = new File(liveFiles, e.path);
                    if (matches(have, e)) {                       // unchanged since the version already here
                        copy(have, target);
                        done.addAndGet(e.size); progress.at(done.get(), total);
                        return;
                    }
                    File part = new File(target.getPath() + ".part");
                    if (seed != null) {                           // unchanged since the copy that came with the app
                        try (InputStream in = seed.open(e.path)) {
                            if (in != null) {
                                try (OutputStream out = new FileOutputStream(part)) { byte[] buf = new byte[65536]; int n; while ((n = in.read(buf)) > 0) out.write(buf, 0, n); }
                                if (matches(part, e) && part.renameTo(target)) { done.addAndGet(e.size); progress.at(done.get(), total); return; }
                            }
                        } catch (IOException ignore) { }
                        part.delete();
                    }
                    IOException last = null;
                    for (int t = 0; t < TRIES; t++) {
                        if (cancel.get()) return;
                        long counted = 0;
                        try {
                            counted = download(from + "files/" + e.path, part, e.size, done, total, progress, cancel);
                            if (cancel.get()) { done.addAndGet(-counted); return; }
                            if (part.length() != e.size || !sha1(part).equals(e.sha)) throw new IOException("a file arrived damaged: " + e.path);
                            if (!part.renameTo(target)) throw new IOException("could not save " + e.path);
                            last = null;
                            break;
                        } catch (IOException x) {
                            last = x;
                            done.addAndGet(-counted);
                            part.delete();
                            try { Thread.sleep(700L * (t + 1)); } catch (InterruptedException ie) { return; }
                        }
                    }
                    if (last != null) throw last;
                } catch (IOException x) {
                    if (failed.compareAndSet(false, true)) why[0] = x;
                }
            }));
        }
        pool.shutdown();
        for (Future<?> f : waits) { try { f.get(); } catch (Exception x) { if (failed.compareAndSet(false, true)) why[0] = new IOException(String.valueOf(x.getMessage())); } }
        if (cancel.get()) throw new Cancelled();
        if (failed.get()) throw why[0] != null ? why[0] : new IOException("download failed");

        // the cover picture is nice to have, not needed
        try { write(new File(stage, "cover.jpg"), get(from + "cover.jpg", 4 << 20)); } catch (IOException ignore) { }
        if (cancel.get()) throw new Cancelled();

        // clear out anything the new list no longer names, then swap the finished folder into place
        Set<String> keep = new HashSet<>();
        for (Entry e : entries) keep.add(new File(stageFiles, e.path).getCanonicalPath());
        prune(stageFiles, keep);
        write(new File(stage, "installed.txt"), String.valueOf(version).getBytes(StandardCharsets.UTF_8));
        File old = new File(live(id).getPath() + ".old");
        deleteTree(old);
        boolean hadLive = live(id).exists();
        if (hadLive && !live(id).renameTo(old)) throw new IOException("could not preserve the previous adventure");
        if (!stage.renameTo(live(id))) {
            if (hadLive) old.renameTo(live(id));
            throw new IOException("could not finish saving the adventure");
        }
        deleteTree(old);
        progress.at(total, total);
        return version;
    }

    // ---- small tools ----

    private static boolean matches(File f, Entry e) {
        try { return f.isFile() && f.length() == e.size && sha1(f).equals(e.sha); } catch (IOException x) { return false; }
    }

    private HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "CravanAdventures/1");
        c.setRequestProperty("Accept-Encoding", "identity");
        int code = c.getResponseCode();
        if (code != 200) { c.disconnect(); throw new IOException("the shelf answered " + code + " for " + url.substring(url.lastIndexOf('/') + 1)); }
        return c;
    }

    private byte[] get(String url, int max) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); if (out.size() > max) throw new IOException("answer too large"); }
            return out.toByteArray();
        } finally { c.disconnect(); }
    }

    /** Returns how many bytes it added to the running count, so a failed try can take them back off. */
    private long download(String url, File to, long expect, AtomicLong done, long total, Progress progress, AtomicBoolean cancel) throws IOException {
        HttpURLConnection c = open(url);
        long counted = 0;
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancel.get()) return counted;
                out.write(buf, 0, n);
                counted += n;
                if (counted > expect) throw new IOException("a file arrived larger than listed");
                progress.at(done.addAndGet(n), total);
            }
        } catch (IOException x) {
            done.addAndGet(-counted);
            throw x;
        } finally { c.disconnect(); }
        return counted;
    }

    static String sha1(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    private static void copy(File a, File b) throws IOException {
        try (InputStream in = new FileInputStream(a); OutputStream out = new FileOutputStream(b)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static byte[] readAll(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static void write(File f, byte[] data) throws IOException {
        File dir = f.getParentFile();
        if (dir != null) dir.mkdirs();
        try (OutputStream out = new FileOutputStream(f)) { out.write(data); }
    }

    private static void prune(File dir, Set<String> keep) throws IOException {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (k.isDirectory()) { prune(k, keep); File[] left = k.listFiles(); if (left != null && left.length == 0) k.delete(); }
            else if (!keep.contains(k.getCanonicalPath())) k.delete();
        }
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }
}
