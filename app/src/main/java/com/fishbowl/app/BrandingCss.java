package com.fishbowl.app;

import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Puts the Pocketfin look into the server's Custom CSS (branding.xml in the Jellyfin config folder),
 * so every Jellyfin app that loads this server's pages gets it. Only the block between the two
 * marker comments is ours; any CSS the owner wrote themselves is kept, and turning the switch off
 * removes just our block.
 */
final class BrandingCss {
    private static final String TAG = "BrandingCss";
    static final String FILE = "branding.xml";
    static final String START = "/* pocketfin-theme:start */";
    static final String END = "/* pocketfin-theme:end */";

    private static final Pattern ELEMENT = Pattern.compile("<CustomCss\\s*(?:/>|>(.*?)</CustomCss>)", Pattern.DOTALL);
    private static final Pattern OUR_BLOCK = Pattern.compile(
            "\\s*" + Pattern.quote(START) + ".*?" + Pattern.quote(END) + "\\s*", Pattern.DOTALL);

    private BrandingCss() {}

    /** Call before Jellyfin starts. css is null or empty when the theme is off. */
    static void apply(File configDir, String css) {
        try {
            File file = new File(configDir, FILE);
            String xml = file.exists() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : null;
            String updated = update(xml, css);
            if (updated != null && !updated.equals(xml)) {
                Files.write(file.toPath(), updated.getBytes(StandardCharsets.UTF_8));
                Log.i(TAG, "Server Custom CSS " + (css == null || css.isEmpty() ? "cleared" : "set"));
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not update the server Custom CSS: " + t.getMessage());
        }
    }

    /** The new file text, or null when there is nothing to write. xml is null when there is no file. */
    static String update(String xml, String css) {
        boolean on = css != null && !css.isEmpty();
        if (xml == null || xml.trim().isEmpty()) {
            if (!on) return null;
            return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<BrandingOptions xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
                    + "xmlns:xsd=\"http://www.w3.org/2001/XMLSchema\">\n  <CustomCss>"
                    + escape(block(css)) + "</CustomCss>\n</BrandingOptions>\n";
        }
        Matcher m = ELEMENT.matcher(xml);
        if (m.find()) {
            String own = OUR_BLOCK.matcher(unescape(m.group(1) == null ? "" : m.group(1))).replaceAll("").trim();
            String text = on ? (own.isEmpty() ? block(css) : own + "\n\n" + block(css)) : own;
            String element = text.isEmpty() ? "<CustomCss />" : "<CustomCss>" + escape(text) + "</CustomCss>";
            return xml.substring(0, m.start()) + element + xml.substring(m.end());
        }
        if (!on) return xml;
        int close = xml.lastIndexOf("</BrandingOptions>");
        if (close < 0) return xml; // not a file we understand: leave it alone
        return xml.substring(0, close) + "  <CustomCss>" + escape(block(css)) + "</CustomCss>\n" + xml.substring(close);
    }

    private static String block(String css) {
        return START + "\n" + css.trim() + "\n" + END;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
}
