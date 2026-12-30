package com.net.ch10;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.Serializable;

/** Code runs before your cast. A filter stops it. */
public class SerialRisk {

    /** Some class that happens to be on the class path. */
    static class Surprise implements Serializable {

        private static final long serialVersionUID = 1;

        private void readObject(ObjectInputStream in) {
            IO.println("  code of Surprise is running");
        }
    }

    static void main() throws Exception {
        byte[] good = SerialBytes.write(new SerialBytes.Tea());
        byte[] bad = SerialBytes.write(new Surprise());

        IO.println("without a filter");
        receive(bad, null);

        ObjectInputFilter filter = ObjectInputFilter.Config.createFilter(
                "maxbytes=1000;maxdepth=5;com.net.ch10.SerialBytes$Tea;!*");
        IO.println("with a filter");
        receive(bad, filter);
        receive(good, filter);
    }

    /** Reads one object and casts it to Tea, with a filter or, if null, without. */
    static void receive(byte[] bytes, ObjectInputFilter filter) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(
                new ByteArrayInputStream(bytes))) {
            if (filter != null) {
                in.setObjectInputFilter(filter);
            }
            SerialBytes.Tea tea = (SerialBytes.Tea) in.readObject();
            IO.println("  received " + tea.name);
        } catch (ClassCastException e) {
            IO.println("  too late: ClassCastException");
        } catch (IOException e) {
            IO.println("  " + e);
        }
    }
}
