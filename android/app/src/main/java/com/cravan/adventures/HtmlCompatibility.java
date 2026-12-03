package com.cravan.adventures;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Repairs legacy finale hooks and exposes the original map's pan position for tablet dragging.
 * Downloaded bytes remain untouched, so verification and incremental updates still work.
 * The repair is narrowly matched and becomes a no-op when the pack itself is corrected.
 */
public final class HtmlCompatibility {
    private static final Pattern OLD_RATING = Pattern.compile(
            "\\n\\}\\)\\(\\);\\s*</script>\\s*<script src=\"rating.js\"></script><script>\\s*"
            + "(var unratedEndGame=endGame;endGame=function\\(\\)\\{[^\\r\\n]+)\\s*</script>");

    public static String repair(String html) {
        Matcher m = OLD_RATING.matcher(html);
        if (m.find()) {
            String hook = m.group(1);
            String fixed = "\n" + hook
                + "\n$('fin-b').removeEventListener('click',unratedEndGame);"
                + "$('fin-b').addEventListener('click',endGame);"
                + "\n})();\n</script>\n<script src=\"rating.js\"></script>";
            html = m.replaceFirst(Matcher.quoteReplacement(fixed));
        }
        String slide = "function mapSlide(d){";
        if (html.contains(slide) && !html.contains("window.cravanMapPan = {")) {
            String bridge = "window.cravanMapPan = {get offset(){return mapOff;},get max(){return MAPW-1600;},"
                    + "moveTo:function(value){if(mode!==\"map\"||!Number.isFinite(value))return false;"
                    + "mapOff=Math.max(0,Math.min(MAPW-1600,value));mapSlide(0);return true;}};\n";
            html = html.replace(slide, bridge + slide);
        }
        return html;
    }
}
