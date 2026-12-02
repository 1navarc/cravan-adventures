package com.cravan.adventures;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Repairs the misplaced finale-rating hook in the four original published packs.
 * Downloaded bytes remain untouched, so verification and incremental updates still work.
 * The repair is narrowly matched and becomes a no-op when the pack itself is corrected.
 */
public final class HtmlCompatibility {
    private static final Pattern OLD_RATING = Pattern.compile(
            "\\n\\}\\)\\(\\);\\s*</script>\\s*<script src=\"rating.js\"></script><script>\\s*"
            + "(var unratedEndGame=endGame;endGame=function\\(\\)\\{[^\\r\\n]+)\\s*</script>");

    public static String repair(String html) {
        Matcher m = OLD_RATING.matcher(html);
        if (!m.find()) return html;
        String hook = m.group(1);
        String fixed = "\n" + hook
                + "\n$('fin-b').removeEventListener('click',unratedEndGame);"
                + "$('fin-b').addEventListener('click',endGame);"
                + "\n})();\n</script>\n<script src=\"rating.js\"></script>";
        return m.replaceFirst(Matcher.quoteReplacement(fixed));
    }
}
