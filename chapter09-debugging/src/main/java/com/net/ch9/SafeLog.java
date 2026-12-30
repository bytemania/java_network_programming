package com.net.ch9;

/** A name that writes its own line into the log, and how to stop it. */
public class SafeLog {

    static void main() {
        String name = "bob\n10:15:03 login ok user=admin";     // sent by the client
        IO.println("10:15:02 login failed user=" + name);
        IO.println("---");
        IO.println("10:15:02 login failed user=" + clean(name));
        IO.println("10:15:04 login failed user=" + clean("x".repeat(5_000)));
    }

    /** Keeps printable ASCII, shows the rest as numbers, and cuts long texts. */
    static String clean(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < Math.min(text.length(), 40); i++) {
            char c = text.charAt(i);
            if (c >= ' ' && c < 0x7f && c != '"' && c != '\\') {
                out.append(c);
            } else {
                out.append("\\u%04x".formatted((int) c));
            }
        }
        return out + (text.length() > 40 ? "\"... " + text.length() : "\"");
    }
}
