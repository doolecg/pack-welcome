package dev.packwelcome;

/** Turns {@code &} colour codes into the ones Minecraft reads. {@code &&} is a plain {@code &}. */
final class Colours {
    static final String RESET = "§r";
    private static final String CODES = "0123456789abcdefklmnor";

    private Colours() {
    }

    static String apply(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§') {
                out.append(c);
            } else if (c == '&' && i + 1 < text.length()) {
                char next = Character.toLowerCase(text.charAt(i + 1));
                if (next == '&') {
                    out.append('&');
                    i++;
                } else if (CODES.indexOf(next) >= 0) {
                    out.append('§').append(next);
                    i++;
                } else {
                    out.append(c);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
