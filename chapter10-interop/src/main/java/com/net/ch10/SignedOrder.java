package com.net.ch10;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.crypto.util.SubjectPublicKeyInfoFactory;

/** Writes a signed order that a program in another language can check. */
public class SignedOrder {

    static void main(String[] args) throws Exception {
        // into the folder of the argument; without one, into a new temporary folder
        Path folder = args.length > 0 ? Path.of(args[0])
                : Files.createTempDirectory("signed-order");
        byte[] order = Sizes.der(new Order(1001, 320, 2, "Earl Grey"));

        Ed25519PrivateKeyParameters key =
                new Ed25519PrivateKeyParameters(new SecureRandom());
        Ed25519Signer signer = new Ed25519Signer();
        signer.init(true, key);
        signer.update(order, 0, order.length);

        Files.write(folder.resolve("order.der"), order);
        Files.write(folder.resolve("order.sig"), signer.generateSignature());
        Files.write(folder.resolve("shop.pub"), SubjectPublicKeyInfoFactory
                .createSubjectPublicKeyInfo(key.generatePublicKey()).getEncoded());
        IO.println("order.der has " + order.length + " bytes");
        System.err.println("written to " + folder);
    }
}
