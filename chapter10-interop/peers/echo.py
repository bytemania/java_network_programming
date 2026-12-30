"""Reads orders, and answers with the values as text and with the bytes again."""
import struct
import sys

import order

# with the argument "signed", this peer has a mistake: i instead of I
head = struct.Struct(">BiIHB") if sys.argv[1:] == ["signed"] else order.HEAD
inp, out = sys.stdin.buffer, sys.stdout.buffer
while prefix := inp.read(2):
    body = inp.read(struct.unpack(">H", prefix)[0])
    order_id, cents, quantity, tea = order.unpack(body, head)
    out.write(f"{order_id}|{cents}|{quantity}|{tea}\n".encode("utf-8"))
    name = tea.encode("utf-8")
    again = head.pack(1, order_id, cents, quantity, len(name)) + name
    out.write(struct.pack(">H", len(again)) + again)
    out.flush()
