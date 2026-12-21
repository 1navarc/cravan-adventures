import com.cravan.adventures.HtmlCompatibility;
import java.nio.file.*;

public class HtmlCompatibilityTest {
    public static void main(String[] args) throws Exception {
        Path repository = Path.of(args[0]), output = Path.of(args[1]);
        Files.createDirectories(output);
        int repaired = 0, mapBridges = 0;
        for (String id : new String[]{"paper-peak","moon-rescue","lost-symphony","golden-crane","wild-signal","moonglow","atlas"}) {
            String original = Files.readString(repository.resolve("packs/"+id+"/files/index.html"));
            String fixed = HtmlCompatibility.repair(original);
            boolean expected = !id.equals("wild-signal") && !id.equals("moonglow") && !id.equals("atlas");
            boolean hasMap = !id.equals("moonglow") && !id.equals("atlas");
            if ((expected || hasMap) == fixed.equals(original)) throw new AssertionError("Unexpected repair for " + id);
            if (!HtmlCompatibility.repair(fixed).equals(fixed)) throw new AssertionError("Repair must be idempotent");
            if (expected) {
                if (!fixed.contains("removeEventListener('click',unratedEndGame)")) throw new AssertionError("Finale button not rebound");
                if (fixed.indexOf("var unratedEndGame") > fixed.lastIndexOf("})();")) throw new AssertionError("Rating hook is outside closure");
                repaired++;
            }
            if (hasMap) {
                if (!fixed.contains("window.cravanMapPan = {") || !fixed.contains("mapSlide(0);return true;"))
                    throw new AssertionError("Map drag bridge missing for " + id);
                mapBridges++;
            }
            String guarded = HtmlCompatibility.withAudioGuard(fixed, "/*guard*/");
            if (!guarded.contains("<script>/*guard*/</script>") || guarded.indexOf("/*guard*/") > guarded.indexOf("new Audio("))
                if (guarded.contains("new Audio(") || !guarded.contains("/*guard*/")) throw new AssertionError("Sound guard must come first in " + id);
            Files.writeString(output.resolve(id+".html"),fixed);
        }
        System.out.println("PASS: "+repaired+" legacy rating hooks repaired; "+mapBridges+" map drag bridges; 2 other games unchanged; repairs are idempotent.");
        String fixture = "<!doctype html><html><body><button id='fin-b'>Finish adventure</button><div id='result'></div><script>"
                + "(function(){var mode='end',fin={t0:-10000};function $(id){return document.getElementById(id);}"
                + "function endGame(){$('result').textContent='Returned to library';}"
                + "$('fin-b').addEventListener('click',endGame);"
                + "\n})();\n</script>\n<script src=\"rating.js\"></script><script>\n"
                + "var unratedEndGame=endGame;endGame=function(){if(mode!==\"end\"||performance.now()-fin.t0<3200)return;CravanRating.offer('rating-regression','Test adventure',unratedEndGame);};"
                + "\n</script></body></html>";
        Files.writeString(output.resolve("rating-regression.html"), HtmlCompatibility.repair(fixture)
                .replace("src=\"rating.js\"", "src=\"/android/app/src/main/assets/library/rating.js\""));
    }
}
