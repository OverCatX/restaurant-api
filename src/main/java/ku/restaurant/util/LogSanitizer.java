package ku.restaurant.util;

/**
 * Prevents log injection (CWE-117): user-controlled values must not be able to
 * add fake lines to the log, so CR/LF and other control characters are replaced.
 */
public final class LogSanitizer {

    private static final int MAX_LENGTH = 100;

    private LogSanitizer() {
    }

    public static String sanitize(Object value) {
        if (value == null)
            return "null";
        String s = value.toString().replaceAll("[\\p{Cntrl}]", "_");
        return s.length() > MAX_LENGTH ? s.substring(0, MAX_LENGTH) + "..." : s;
    }
}
