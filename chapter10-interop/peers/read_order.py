"""Reads one order from the standard input. protoc made order_pb2."""
import sys

import order_pb2

order = order_pb2.TeaOrder()
order.ParseFromString(sys.stdin.buffer.read())
print(order.id, order.cents, order.quantity, order.tea)
