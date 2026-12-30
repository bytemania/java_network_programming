"""Orders tea from BinaryShop."""
import socket
import struct
import sys

import order


def read_exactly(sock, n):
    data = b""
    while len(data) < n:
        part = sock.recv(n - len(data))
        if not part:
            raise EOFError("the shop closed the connection")
        data += part
    return data


port = int(sys.argv[1]) if len(sys.argv) > 1 else 7200
with socket.create_connection(("127.0.0.1", port), timeout=5) as sock:
    for message in (order.pack(1001, 320, 2, "tea"),
                    order.pack(4294967096, 410, 3, "th\u00e9 vert")):
        print("sent    ", message.hex(" "))
        sock.sendall(message)
        answer = read_exactly(sock, 12)
        print("received", answer.hex(" "))
        print("order %d costs %d cents" % struct.unpack(">IQ", answer))
