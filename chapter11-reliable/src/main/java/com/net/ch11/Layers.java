package com.net.ch11;

/** Shop, kitchen and store: each tries three times. The database is broken. */
public class Layers {

    static int requests;

    static void main() {
        for (int layers = 1; layers <= 4; layers++) {
            requests = 0;
            ask(layers, 3);
            int everywhere = requests;
            requests = 0;
            ask(layers, 1);                          // only the first layer repeats
            ask(layers, 1);
            ask(layers, 1);
            IO.println(("%d layers: %2d requests, or %d if only one layer"
                    + " tries again").formatted(layers, everywhere, requests));
        }
    }

    /** Each layer asks the one below it so many times; layer 0 is the broken database. */
    static boolean ask(int layers, int tries) {
        if (layers == 0) {
            requests++;                              // this reaches the database
            return false;
        }
        for (int i = 0; i < tries; i++) {
            if (ask(layers - 1, tries)) {
                return true;
            }
        }
        return false;
    }
}
