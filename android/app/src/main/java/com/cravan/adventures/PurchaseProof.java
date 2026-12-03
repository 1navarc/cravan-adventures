package com.cravan.adventures;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

/** Verify the original, unmodified Play receipt before trusting any of its fields. */
public final class PurchaseProof {
    private PurchaseProof() { }

    public static boolean verify(byte[] publicKey, String receipt, byte[] signature) {
        if (publicKey == null || receipt == null || signature == null || receipt.isEmpty()) return false;
        try {
            Signature verifier = Signature.getInstance("SHA1withRSA");
            verifier.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(publicKey)));
            verifier.update(receipt.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signature);
        } catch (Exception invalid) {
            return false;
        }
    }

    /** Fields must come from the Purchase parsed from the same original signed JSON. */
    public static boolean completed(byte[] key, String json, byte[] signature, String packageName,
            String expectedPackage, int state, String[] products, String token, int quantity,
            long purchaseTime, long now) {
        return verify(key, json, signature) && expectedPackage.equals(packageName)
                && state == 1 && products != null && products.length == 1
                && GameProducts.game(products[0]) != null && token != null && !token.isEmpty()
                && quantity == 1 && purchaseTime > 0 && purchaseTime <= now + 300000;
    }

    public static boolean usableOffline(boolean acknowledged, long purchaseTime, long now) {
        // Do not retain an unacknowledged purchase past Play's automatic-refund window.
        return acknowledged || (purchaseTime > 0 && purchaseTime <= now + 300000 && now - purchaseTime < 2L * 86400000);
    }
}
