package com.cravan.adventures;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * An access code opens the paid games without a purchase. It exists so that people who must see the whole app, such as
 * store reviewers, can do so for free. Anyone can see the button and anyone with a current code can use it: the app
 * never tries to guess who is holding the device.
 *
 * No code is written in the app or on the shelf. The shelf holds one small record, access.txt, with a fingerprint of the
 * current code. The record is signed by a private key that is kept off the internet, so changing the shelf alone cannot
 * open a game. Codes are 20 random characters (100 bits), which is why a plain keyed fingerprint is enough: there is
 * nothing to guess from.
 *
 * Replacing the record ends every pass made with the old code. A device that cannot reach the shelf keeps its pass for
 * OFFLINE_DAYS after the last successful check, and gets it back by itself at the next one.
 *
 * This class uses nothing from Android, so it can be run and tested on any computer.
 */
public final class AccessPass {
    /** Where the pass is remembered: private app storage. A null value removes the name. */
    public interface Vault { String get(String name); void put(Map<String, String> values); }
    public interface Clock { long now(); }

    public enum Answer {
        /** The code is current; the paid games are open. */
        OPEN,
        /** The code does not match the current one. */
        WRONG,
        /** A pass that used to work has been ended by its owner. */
        ENDED,
        /** No trustworthy answer: no internet, a damaged record, or no codes set up. Nothing was changed. */
        UNKNOWN
    }

    public static final int OFFLINE_DAYS = 7, CODE_LENGTH = 20;
    private static final long DAY = 86400000L, CLOCK_SLACK = 300000L;
    private static final Pattern RECORD = Pattern.compile(
            "(cravan-access 1\nserial ([0-9]{1,9})\nstatus (on|off)\nsalt ([0-9a-f]{32})\ncheck ([0-9a-f]{64})\n)signature ([0-9a-f]{512,1024})\n?");

    private static final class Record { int serial; boolean on; byte[] salt, check; }

    private final PublicKey key;             // null when this build has none: every code is refused
    private final Vault vault;
    private final Clock clock;
    private volatile boolean held;
    private volatile long checked;           // when the shelf last confirmed the pass

    public AccessPass(byte[] publicKey, Vault vault, Clock clock) {
        this.vault = vault;
        this.clock = clock;
        PublicKey k = null;
        try { if (publicKey != null) k = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(publicKey)); } catch (Exception ignored) { }
        key = k;
        // What was saved is proved again: the signed record and the code must still fit each other.
        try {
            Record r = read(vault.get("record"));
            if (r != null && r.on && fits(vault.get("code"), r)) { checked = Long.parseLong(vault.get("checked")); held = true; }
        } catch (Exception ignored) { held = false; }
    }

    /** False in a build made without a public key. */
    public boolean configured() { return key != null; }
    /** There is a pass on this device, although it may be waiting for a check. */
    public boolean held() { return held; }
    /** The paid games are open right now. */
    public boolean open() {
        long now = clock.now();
        return held && now >= checked - CLOCK_SLACK && now < until();
    }
    /** When the pass pauses unless the shelf confirms it again. */
    public long until() { return held ? checked + OFFLINE_DAYS * DAY : 0; }

    /** Someone typed a code. recordText is what the shelf holds now, or null if it could not be reached. */
    public synchronized Answer enter(String typed, String recordText) {
        String code = clean(typed);
        if (code == null) return Answer.WRONG;
        Record r = read(recordText);
        if (r == null || r.serial < newest()) return Answer.UNKNOWN;
        if (!r.on || !fits(code, r)) return Answer.WRONG;
        keep(code, recordText, r.serial);
        return Answer.OPEN;
    }

    /** Checks a pass that is already here. Without a trustworthy newer record nothing changes. */
    public synchronized Answer recheck(String recordText) {
        if (!held) return Answer.UNKNOWN;
        Record r = read(recordText);
        if (r == null || r.serial < newest()) return Answer.UNKNOWN;
        String code = vault.get("code");
        if (r.on && fits(code, r)) { keep(code, recordText, r.serial); return Answer.OPEN; }
        drop(r.serial);
        return Answer.ENDED;
    }

    /** Puts the pass away on this device only. */
    public synchronized void putAway() { drop(newest()); }

    private void keep(String code, String recordText, int serial) {
        long now = clock.now();
        Map<String, String> v = new HashMap<>();
        v.put("code", code); v.put("record", recordText); v.put("checked", Long.toString(now)); v.put("newest", Integer.toString(serial));
        vault.put(v);
        checked = now;
        held = true;
    }

    private void drop(int serial) {
        held = false;
        Map<String, String> v = new HashMap<>();
        v.put("code", null); v.put("record", null); v.put("checked", null); v.put("newest", Integer.toString(serial));
        vault.put(v);
    }

    /** The highest numbered record seen here. An older one, even a genuine one, cannot bring back an ended code. */
    private int newest() { try { return Integer.parseInt(vault.get("newest")); } catch (Exception none) { return 0; } }

    /** Forgives spaces, dashes, small letters and the look-alikes O/0 and I/L/1. Null when it cannot be a code. */
    public static String clean(String typed) {
        if (typed == null || typed.length() > 200) return null;
        String s = typed.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-Z]", "").replace('O', '0').replace('I', '1').replace('L', '1');
        return s.matches("[0-9A-HJKMNP-TV-Z]{" + CODE_LENGTH + "}") ? s : null;
    }

    private static boolean fits(String code, Record r) {
        if (code == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(r.salt, "HmacSHA256"));
            return MessageDigest.isEqual(mac.doFinal(("cravan-access:" + code).getBytes(StandardCharsets.UTF_8)), r.check);
        } catch (Exception e) { return false; }
    }

    /** The record, only if it is complete and really signed by the owner's key. */
    private Record read(String text) {
        if (key == null || text == null) return null;
        Matcher m = RECORD.matcher(text);
        if (!m.matches()) return null;
        try {
            Signature v = Signature.getInstance("SHA256withRSA");
            v.initVerify(key);
            v.update(m.group(1).getBytes(StandardCharsets.UTF_8));
            if (!v.verify(hex(m.group(6)))) return null;
            Record r = new Record();
            r.serial = Integer.parseInt(m.group(2));
            r.on = "on".equals(m.group(3));
            r.salt = hex(m.group(4));
            r.check = hex(m.group(5));
            return r;
        } catch (Exception e) { return null; }
    }

    private static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return out;
    }
}
