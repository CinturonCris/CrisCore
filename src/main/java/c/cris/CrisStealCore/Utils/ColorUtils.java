package c.cris.CrisStealCore.Utils;

import org.bukkit.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorUtils {

    private static final Pattern HEX_PATTERN = Pattern.compile("#([A-Fa-f0-9]{6})");
    private static final Pattern RGB_PATTERN = Pattern.compile("(?i)\u003Crgb:([0-9]{1,3}),([0-9]{1,3}),([0-9]{1,3})\u003E");

    private ColorUtils() {}

    public static String color(String input) {
        if (input == null) return null;
        String withAmpColors = ChatColor.translateAlternateColorCodes('&', input);
        String withHex = translateHex(withAmpColors);
        String result = translateRgb(withHex);
        // Return null if message is empty after processing (prevents sending empty messages)
        if (isEmpty(result)) {
            return null;
        }
        return result;
    }

    private static String translateHex(String message) {
        Matcher matcher = HEX_PATTERN.matcher(message);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String hex = matcher.group(1);
            String replacement = net.md_5.bungee.api.ChatColor.of("#" + hex).toString();
            matcher.appendReplacement(buffer, replacement);
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static String translateRgb(String message) {
        Matcher matcher = RGB_PATTERN.matcher(message);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            int r = clamp(Integer.parseInt(matcher.group(1)));
            int g = clamp(Integer.parseInt(matcher.group(2)));
            int b = clamp(Integer.parseInt(matcher.group(3)));
            String replacement = net.md_5.bungee.api.ChatColor.of(String.format("#%02x%02x%02x", r, g, b)).toString();
            matcher.appendReplacement(buffer, replacement);
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /**
     * Checks if a message is empty or null (after trimming)
     * @param message The message to check
     * @return true if the message is null, empty, or only whitespace
     */
    public static boolean isEmpty(String message) {
        return message == null || message.trim().isEmpty();
    }
}


