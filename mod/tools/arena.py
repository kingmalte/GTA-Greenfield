#!/usr/bin/env python3
"""Writes the empty arena for the game tests: a stone floor of 48 x 48 blocks."""
import gzip, os, struct

def s(x): b = x.encode(); return struct.pack('>H', len(b)) + b
def tag(t, name, body): return bytes([t]) + s(name) + body
def i(name, v): return tag(3, name, struct.pack('>i', v))
def ints(name, v): return tag(9, name, b'\x03' + struct.pack('>i', len(v)) + b''.join(struct.pack('>i', x) for x in v))
def compounds(name, v): return tag(9, name, b'\x0a' + struct.pack('>i', len(v)) + b''.join(x + b'\0' for x in v))

N = 48
blocks = [ints('pos', [x, 0, z]) + i('state', 0) for x in range(N) for z in range(N)]
root = b'\x0a' + s('') + i('DataVersion', 3955) + ints('size', [N, 12, N]) + compounds('palette', [tag(8, 'Name', s('minecraft:stone'))]) + compounds('blocks', blocks) + tag(9, 'entities', b'\0' + struct.pack('>i', 0)) + b'\0'
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'gametest', 'resources', 'data', 'streetlife', 'structure', 'arena.nbt')
os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, 'wb') as f: f.write(gzip.compress(root, mtime=0))
