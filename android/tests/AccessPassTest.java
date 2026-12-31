import com.cravan.adventures.AccessPass;
import com.cravan.adventures.AccessPass.Answer;
import com.cravan.adventures.PackStore;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Access codes: who gets in, who does not, and how a code is ended. Run with the project folder as the argument to also test tools/access-code.py. */
public class AccessPassTest {
    private static int checks;
    private static void check(boolean ok, String name) { if (!ok) throw new AssertionError(name); checks++; }
    private static final class Memory implements AccessPass.Vault {
        final Map<String, String> kept = new HashMap<>();
        @Override public String get(String n) { return kept.get(n); }
        @Override public void put(Map<String, String> v) { for (Map.Entry<String, String> e : v.entrySet()) { if (e.getValue() == null) kept.remove(e.getKey()); else kept.put(e.getKey(), e.getValue()); } }
    }
    private static final long DAY = 86400000L;
    private static long now = 1800000000000L;
    private static final String CODE = "0123456789ABCDEFGHJK", OTHER = "ZYXWVTSRQPNMKJHGFEDC";
    private static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
    private static String record(KeyPair key, int serial, String status, String code) throws Exception {
        byte[] salt = new byte[16]; new java.security.SecureRandom().nextBytes(salt);
        Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(salt, "HmacSHA256"));
        String body = "cravan-access 1\nserial " + serial + "\nstatus " + status + "\nsalt " + hex(salt) + "\ncheck " + hex(mac.doFinal(("cravan-access:" + code).getBytes(StandardCharsets.UTF_8))) + "\n";
        Signature s = Signature.getInstance("SHA256withRSA"); s.initSign(key.getPrivate()); s.update(body.getBytes(StandardCharsets.UTF_8));
        return body + "signature " + hex(s.sign()) + "\n";
    }
    public static void main(String[] args) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048);
        KeyPair key = g.generateKeyPair(), thief = g.generateKeyPair();
        byte[] pub = key.getPublic().getEncoded();
        String first = record(key, 1, "on", CODE);
        Memory m = new Memory();
        AccessPass p = new AccessPass(pub, m, () -> now);

        check(!p.open() && !p.held(), "A new device has no pass");
        check(p.enter(OTHER, first) == Answer.WRONG && !p.open() && m.kept.isEmpty(), "A wrong code opens nothing and saves nothing");
        for (String bad : new String[]{null, "", " ", "1234", CODE + "0", "UUUUUUUUUUUUUUUUUUUU", first}) check(p.enter(bad, first) == Answer.WRONG && !p.open(), "Not a code: " + bad);
        check(p.enter(CODE, null) == Answer.UNKNOWN && !p.open(), "No internet opens nothing");
        check(p.enter(CODE, "<html>Sign in to Wi-Fi</html>") == Answer.UNKNOWN && !p.open(), "A Wi-Fi sign-in page opens nothing");
        check(p.enter(CODE, record(thief, 9, "on", CODE)) == Answer.UNKNOWN && !p.open(), "A record signed by another key opens nothing");
        check(p.enter(OTHER, first.replaceFirst("check [0-9a-f]{64}", "check " + record(key, 1, "on", OTHER).replaceAll("(?s).*check ([0-9a-f]{64}).*", "$1"))) == Answer.UNKNOWN && !p.open(), "A changed record opens nothing");
        check(p.enter(CODE, first + "extra") == Answer.UNKNOWN && p.enter(CODE, "x" + first) == Answer.UNKNOWN, "Extra text is refused");
        check(p.enter(CODE, record(key, 1, "off", CODE)) == Answer.WRONG && !p.open(), "A switched-off code opens nothing");
        check(new AccessPass(null, new Memory(), () -> now).enter(CODE, first) == Answer.UNKNOWN, "A build without a key accepts no code");
        check(!new AccessPass(new byte[]{1, 2}, new Memory(), () -> now).configured(), "A damaged key accepts no code");

        check(p.enter("  oi23-4567-89ab-cdef-ghjk ", first) == Answer.OPEN && p.open(), "The right code opens, forgiving case, dashes and look-alikes");
        check(new AccessPass(pub, m, () -> now).open(), "The pass survives closing the app");
        check(new AccessPass(pub, new Memory(), () -> now).enter(CODE, first) == Answer.OPEN, "The same code works again on another device");
        check(!new AccessPass(thief.getPublic().getEncoded(), m, () -> now).open(), "A saved pass must fit this app's key");
        Memory forged = new Memory(); forged.kept.putAll(m.kept); forged.kept.put("code", OTHER);
        check(!new AccessPass(pub, forged, () -> now).open(), "A saved pass with another code is refused");

        long start = now;
        now = start + 7 * DAY - 1; check(p.recheck(null) == Answer.UNKNOWN && p.open(), "Works offline for almost 7 days");
        now = start + 7 * DAY; check(!p.open() && p.held(), "Pauses after 7 days without a check");
        check(!new AccessPass(pub, m, () -> now).open(), "Restarting does not extend it");
        check(p.recheck("<html>") == Answer.UNKNOWN && !p.open() && p.held(), "A false answer does not extend or end it");
        check(p.recheck(first) == Answer.OPEN && p.open(), "Comes back by itself once checked");
        now -= DAY; check(!p.open(), "Setting the clock back does not extend it"); now += DAY;

        String second = record(key, 2, "on", OTHER);
        check(p.recheck(second) == Answer.ENDED && !p.open() && !p.held(), "A new code ends the old pass");
        check(!m.kept.containsKey("code") && !m.kept.containsKey("record"), "An ended code is not kept on the device");
        check(p.enter(CODE, second) == Answer.WRONG && !p.open(), "The old code no longer works");
        check(p.enter(CODE, first) == Answer.UNKNOWN && !p.open(), "An old genuine record cannot bring the old code back");
        check(new AccessPass(pub, m, () -> now).enter(CODE, first) == Answer.UNKNOWN, "Nor after a restart");
        check(p.enter(OTHER, second) == Answer.OPEN && p.open(), "The new code works");
        check(p.recheck(first) == Answer.UNKNOWN && p.open(), "A late copy of an older record does not end a good pass");
        check(p.recheck(record(key, 3, "off", OTHER)) == Answer.ENDED && !p.open(), "Switching codes off ends the pass");
        p.enter(OTHER, record(key, 4, "on", OTHER)); p.putAway();
        check(!p.open() && !new AccessPass(pub, m, () -> now).held(), "Turned off on this device, and stays off");

        if (args.length > 0) tool(Paths.get(args[0]));
        System.out.println("AccessPassTest: " + checks + " passed");
    }

    /** The real tool, in a pretend project, read back through the same code the app uses. */
    private static void tool(Path project) throws Exception {
        Path box = Files.createTempDirectory("access-tool"), pretend = box.resolve("project"), secret = box.resolve("private folder");
        Files.createDirectories(pretend.resolve("android"));
        String said = run(project, pretend, secret, 0, "new");
        Path codeFile = secret.resolve("access-code.txt");
        String one = new String(Files.readAllBytes(codeFile)).trim();
        check(one.matches("([0-9A-HJKMNP-TV-Z]{4}-){4}[0-9A-HJKMNP-TV-Z]{4}"), "The tool makes a readable code");
        check(!said.contains(one) && !said.contains(one.replace("-", "")), "The tool never prints the code");
        check(Files.getPosixFilePermissions(codeFile).size() == 2 && Files.getPosixFilePermissions(secret.resolve("access-signing-key.pem")).size() == 2, "Only the owner can read the code and key");
        byte[] pub = Base64.getMimeDecoder().decode(Files.readAllBytes(pretend.resolve("android/access-public-key.txt")));
        String shelfText = new String(Files.readAllBytes(pretend.resolve("access.txt")));
        for (Path f : new Path[]{pretend.resolve("access.txt"), pretend.resolve("android/access-public-key.txt")}) {
            String s = new String(Files.readAllBytes(f)); check(!s.contains(one) && !s.contains(one.replace("-", "")) && !s.contains("PRIVATE"), "Nothing secret in " + f.getFileName());
        }
        AccessPass app = new AccessPass(pub, new Memory(), () -> now);
        // read it over the same download path the app uses
        com.sun.net.httpserver.HttpServer web = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        web.createContext("/", x -> { byte[] b; try { b = Files.readAllBytes(pretend.resolve(x.getRequestURI().getPath().substring(1))); } catch (Exception e) { x.sendResponseHeaders(404, -1); x.close(); return; } x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); });
        web.start();
        PackStore store = new PackStore(box.resolve("device").toFile(), "http://127.0.0.1:" + web.getAddress().getPort() + "/");
        check(store.fetchAccess().equals(shelfText), "The app downloads the record unchanged");
        check(app.enter(one, store.fetchAccess()) == Answer.OPEN, "The tool's code opens the app");
        run(project, pretend, secret, 0, "check");
        run(project, pretend, secret, 0, "new");
        String two = new String(Files.readAllBytes(codeFile)).trim();
        check(!two.equals(one) && app.recheck(store.fetchAccess()) == Answer.ENDED && app.enter(one, store.fetchAccess()) == Answer.WRONG && app.enter(two, store.fetchAccess()) == Answer.OPEN, "A replaced code takes over");
        run(project, pretend, secret, 0, "off");
        check(app.recheck(store.fetchAccess()) == Answer.ENDED && !Files.exists(codeFile), "The tool can switch codes off");
        Files.delete(pretend.resolve("access.txt"));
        try { store.fetchAccess(); check(false, "A missing record must fail"); } catch (java.io.IOException expected) { checks++; }
        run(project, pretend, secret, 0, "new");
        check(new String(Files.readAllBytes(pretend.resolve("access.txt"))).contains("serial 4\n"), "Numbers keep rising even if the record was deleted");
        Files.move(secret, box.resolve("lost"));
        check(run(project, pretend, secret, 1, "new").contains("Restore it from your backup"), "A lost key is never silently replaced");
        check(run(project, pretend, pretend.resolve("inside"), 2, "new").contains("outside the project"), "Secrets cannot be saved inside the project");
        web.stop(0);
        try (java.util.stream.Stream<Path> all = Files.walk(box)) { all.sorted(java.util.Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); }
    }
    private static String run(Path project, Path pretend, Path secret, int expect, String command) throws Exception {
        Process r = new ProcessBuilder("python3", project.resolve("tools/access-code.py").toString(), command, "--project", pretend.toString(), "--private-dir", secret.toString()).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; try (InputStream in = r.getInputStream()) { while ((n = in.read(b)) > 0) out.write(b, 0, n); }
        if (r.waitFor() != expect) throw new AssertionError(command + " ended with " + r.exitValue() + ": " + out);
        return out.toString();
    }
}
