"""The order format in Python, written from the specification."""
import struct

HEAD = struct.Struct(">BIIHB")            # version, id, cents, quantity, name length


def pack(order_id, cents, quantity, tea):
    name = tea.encode("utf-8")
    body = HEAD.pack(1, order_id, cents, quantity, len(name)) + name
    return struct.pack(">H", len(body)) + body


def unpack(body, head=HEAD):
    version, order_id, cents, quantity, n = head.unpack_from(body)
    name = body[head.size:]
    if version != 1 or n != len(name):
        raise ValueError("not an order")
    return order_id, cents, quantity, name.decode("utf-8")
