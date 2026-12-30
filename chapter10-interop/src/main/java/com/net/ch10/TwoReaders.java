package com.net.ch10;

import java.util.HashMap;
import java.util.Map;

/** One message, two readers, two meanings. */
public class TwoReaders {

    static final int LIMIT = 100;

    static void main() {
        for (String message : new String[] {
                "to=anna;amount=50", "to=anna;amount=50;amount=5000"}) {
            IO.println(message);
            int checked = Integer.parseInt(first(message, "amount"));
            int paid = Integer.parseInt(last(message).get("amount"));
            IO.println("  the check sees " + checked
                    + (checked <= LIMIT ? ", which is allowed" : ", too much"));
            IO.println("  the bank pays  " + paid);
            IO.println("  strict reader: " + strict(message));
        }
    }

    /** The first program searches from the left and stops at the first one. */
    static String first(String message, String name) {
        for (String field : message.split(";")) {
            if (field.startsWith(name + "=")) {
                return field.substring(name.length() + 1);
            }
        }
        return "0";
    }

    /** The second program fills a map, so the last one wins. */
    static Map<String, String> last(String message) {
        Map<String, String> fields = new HashMap<>();
        for (String field : message.split(";")) {
            String[] part = field.split("=", 2);
            fields.put(part[0], part[1]);
        }
        return fields;
    }

    /** Refuses a field without a value, and a field that comes twice. */
    static String strict(String message) {
        Map<String, String> fields = new HashMap<>();
        for (String field : message.split(";")) {
            String[] part = field.split("=", 2);
            if (part.length < 2 || fields.put(part[0], part[1]) != null) {
                return "refused, bad or repeated field \"" + part[0] + "\"";
            }
        }
        return "accepted";
    }
}
