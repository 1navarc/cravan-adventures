import com.cravan.adventures.GameProducts;
import com.cravan.adventures.PurchaseProof;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;

public class PurchaseProofTest {
    private static int checks;
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }
    public static void main(String[] args) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
        KeyPair key = generator.generateKeyPair();
        long now = 1800000000000L;
        String json = "{\"packageName\":\"com.cravan.adventures\",\"productId\":\"moon_rescue_unlock\",\"purchaseState\":0,\"purchaseToken\":\"test-token\"}";
        Signature signer = Signature.getInstance("SHA1withRSA"); signer.initSign(key.getPrivate()); signer.update(json.getBytes(StandardCharsets.UTF_8));
        byte[] signature = signer.sign(), pub = key.getPublic().getEncoded();
        check(PurchaseProof.verify(pub,json,signature),"Valid signed receipt");
        check(!PurchaseProof.verify(pub,json.replace("moon_rescue","paper_peak"),signature),"Tampered product rejected");
        check(!PurchaseProof.verify(generator.generateKeyPair().getPublic().getEncoded(),json,signature),"Different app key rejected");
        check(!PurchaseProof.verify(pub,json,new byte[signature.length]),"Forged signature rejected");
        check(!PurchaseProof.verify(null,json,signature),"Missing public key fails closed");
        check(!PurchaseProof.verify(new byte[4],json,signature),"Malformed public key fails closed");
        String[] product = {"moon_rescue_unlock"};
        check(PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",1,product,"token",1,now-1000,now),"Completed receipt eligible");
        check(!PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",2,product,"token",1,now-1000,now),"Pending payment never unlocks");
        check(!PurchaseProof.completed(pub,json,signature,"other.app","com.cravan.adventures",1,product,"token",1,now-1000,now),"Wrong package rejected");
        check(!PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",1,new String[]{"unknown"},"token",1,now-1000,now),"Unknown product rejected");
        check(!PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",1,product,"",1,now-1000,now),"Missing token rejected");
        check(!PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",1,product,"token",2,now-1000,now),"Unexpected quantity rejected");
        check(!PurchaseProof.completed(pub,json,signature,"com.cravan.adventures","com.cravan.adventures",1,product,"token",1,now+86400000,now),"Future receipt rejected");
        check(PurchaseProof.usableOffline(true,now-365L*86400000,now),"Acknowledged unlock does not expire offline");
        check(PurchaseProof.usableOffline(false,now-1000,now),"Recent purchase survives temporary disconnect");
        check(!PurchaseProof.usableOffline(false,now-2L*86400000,now),"Unacknowledged receipt expires before refund deadline");
        check(GameProducts.free("golden-crane")&&!GameProducts.free("moon-rescue")&&!GameProducts.free("unknown"),"Only starter is free");
        check(GameProducts.product("golden-crane")==null&&GameProducts.product("wild-signal")==null,"No product for free or unfinished games");
        check("moon-rescue".equals(GameProducts.game("moon_rescue_unlock"))&&"paper-peak".equals(GameProducts.game("paper_peak_unlock")),"Stable product mapping");
        System.out.println(checks+" purchase proof checks passed");
    }
}
