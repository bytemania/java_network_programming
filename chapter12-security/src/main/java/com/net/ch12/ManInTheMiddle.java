package com.net.ch12;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.HexFormat;

/** Mallory gives each side a key of her own, and sits between two safe channels. */
public class ManInTheMiddle {

    static void main() throws GeneralSecurityException {
        KeyPair anna = FirstKey.newPair();
        KeyPair shop = FirstKey.newPair();
        KeyPair mallory = FirstKey.newPair();

        // Both sides receive Mallory's public key, and cannot see the difference.
        byte[] atAnna = FirstKey.secret(anna, mallory.getPublic());
        byte[] atShop = FirstKey.secret(shop, mallory.getPublic());
        byte[] frame = new FrameCipher(atAnna).seal(bytes("send it to Mill Road 1"));

        byte[] toAnna = FirstKey.secret(mallory, anna.getPublic());
        byte[] toShop = FirstKey.secret(mallory, shop.getPublic());
        String read = text(new FrameCipher(toAnna).open(frame));
        IO.println("mallory reads: " + read);
        byte[] changed = new FrameCipher(toShop).seal(
                bytes(read.replace("Mill Road 1", "Dark Lane 9")));

        String arrived = text(new FrameCipher(atShop).open(changed));
        IO.println("shop receives: " + arrived);
        HexFormat hex = HexFormat.of();
        IO.println("key at anna:   " + hex.formatHex(atAnna, 0, 8));
        IO.println("key at shop:   " + hex.formatHex(atShop, 0, 8));
    }

    static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
