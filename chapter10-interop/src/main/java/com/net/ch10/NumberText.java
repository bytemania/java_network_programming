package com.net.ch10;

/** Which texts are numbers? Compare the answers of other languages. */
public class NumberText {

    static final String[] TEXTS = {"5", "05", "+5", " 5", "\u0665", "1_000", "0x10",
        "1e3", "", "4294967296"};

    static void main() {
        for (String t : TEXTS) {
            String java;
            try {
                java = String.valueOf(Integer.parseInt(t));
            } catch (NumberFormatException e) {
                java = "error";
            }
            boolean strict = t.matches("0|[1-9][0-9]{0,8}");
            IO.println("%-14s %-8s %s".formatted("\"" + WrongCharset.ascii(t) + "\"",
                    java, strict ? "accepted" : "rejected"));
        }
    }
}
