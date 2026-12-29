#!/usr/bin/env python3
"""Draws the textures and synthesises the sounds of Streetlife. Everything it writes is made from scratch.

Usage: python3 assets.py   (needs numpy, Pillow and ffmpeg)
"""
import json, os, subprocess, zlib
import numpy as np
from PIL import Image, ImageDraw

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'streetlife')


def path(*p):
    f = os.path.join(A, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


# ------------------------------------------------------------------ skins

class Skin:
    """Paints by body part and face; every pixel gets a little noise."""
    PARTS = {  # u, v, w, h, d of the base layer; the outer layer is given apart
        'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4),
        'rarm': (40, 16, 4, 12, 4), 'rsleeve': (40, 32, 4, 12, 4), 'larm': (32, 48, 4, 12, 4), 'lsleeve': (48, 48, 4, 12, 4),
        'rleg': (0, 16, 4, 12, 4), 'rpants': (0, 32, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4), 'lpants': (0, 48, 4, 12, 4)}

    def __init__(self, name):
        self.name = name
        self.im = Image.new('RGBA', (64, 64))
        self.rng = np.random.default_rng(zlib.crc32(name.encode()))

    def face(self, part, side):
        u, v, w, h, d = self.PARTS[part]
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
                'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}[side]

    def px(self, x, y, c, noise=5):
        n = int(self.rng.integers(-noise, noise + 1)) if noise else 0
        self.im.putpixel((x, y), tuple(max(0, min(255, k + n)) for k in rgb(c)) + (255,))

    def fill(self, part, c, sides=('top', 'bottom', 'right', 'front', 'left', 'back'), y0=0, y1=99, x0=0, x1=99, noise=5, shade=0):
        for s in sides:
            x, y, w, h = self.face(part, s)
            a, b = (0, 99) if s in ('top', 'bottom') else (y0, y1)
            for j in range(max(0, a), min(h, b)):
                for i in range(max(0, x0), min(w, x1)):
                    k = tuple(max(0, v - shade * j) for v in rgb(c))
                    self.px(x + i, y + j, '%02x%02x%02x' % k, noise)

    SIDE = ('right', 'front', 'left', 'back')

    def limbs(self, parts, c, y0=0, y1=99, **k):
        for p in parts:
            self.fill(p, c, self.SIDE if y0 > 0 else self.SIDE + ('top',), y0, y1, **k)

    def dots(self, part, side, rows, colors):
        x, y, _, _ = self.face(part, side)
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in colors:
                    self.px(x + i, y + j, colors[ch], 2)

    def save(self):
        self.im.save(path('textures', 'entity', 'person', self.name + '.png'))
        if not self.name.startswith(('civ_', 'cop_', 'gang_', 'pier_', 'syndicate_', 'swat', 'guard', 'pilot')):
            self.portrait()

    def portrait(self):
        """The face with the hat layer over it, for calls and the story's picture of who speaks."""
        face = Image.new('RGBA', (10, 10), (38, 46, 58, 255))
        for box, at in (((8, 8, 16, 16), (1, 1)), ((20, 20, 28, 21), (1, 9))):
            part = self.im.crop(box)
            face.paste(part, at, part)
        hat = self.im.crop((40, 8, 48, 16))
        face.paste(hat, (1, 1), hat)
        face.resize((80, 80), Image.NEAREST).save(path('textures', 'portrait', self.name + '.png'))


def person(name, skin='d9a47c', hair='3b2417', shirt='7a8a99', pants='2f3b52', shoes='2a2a2a', sleeves='long', cut='short', eyes='4a6b8a',
           beard=None, jacket=None, tie=None, cap=None, shades=False, bandana=None, vest=None, belt='2b2018', extra=None, lips=None):
    s = Skin(name)
    dark = '%02x%02x%02x' % tuple(int(v * .82) for v in rgb(skin))
    s.fill('head', skin)
    s.limbs(['rarm', 'larm'], skin)
    s.fill('rarm', skin, ('bottom',))
    s.fill('larm', skin, ('bottom',))
    # hair
    if cut != 'bald':
        s.fill('head', hair, ('top',))
        s.fill('head', hair, ('back',), 0, {'short': 5, 'long': 8, 'bun': 4, 'mohawk': 3}[cut])
        s.fill('head', hair, ('right', 'left'), 0, {'short': 3, 'long': 7, 'bun': 3, 'mohawk': 1}[cut])
        s.fill('head', hair, ('front',), 0, 1 if cut == 'mohawk' else 2)
        if cut == 'short':
            s.dots('head', 'front', ['', '', 'h      h'], {'h': hair})
        if cut == 'long':
            s.dots('head', 'front', ['', '', 'hh     h', 'h      h', 'h      h', 'h      h'], {'h': hair})
            s.fill('jacket', hair, ('back',), 0, 4, 1, 7)
            s.fill('hat', hair, ('back',), 1, 8)
        if cut == 'bun':
            s.fill('hat', hair, ('top',), x0=2, x1=6)
    s.dots('head', 'front', ['', '', '', '', ' we  ew ', '   dd   ', '', '  mmmm  '],
           {'w': 'f4f4f0', 'e': eyes, 'd': dark, 'm': lips or '%02x%02x%02x' % (rgb(dark)[0], int(rgb(dark)[1] * .8), int(rgb(dark)[2] * .8))})
    s.dots('head', 'front', ['', '', '', ' bb  bb '], {'b': hair if cut != 'bald' else dark})
    if beard:
        s.dots('head', 'front', ['', '', '', '', '', 'b      b', 'bbbbbbbb', 'bb    bb'], {'b': beard})
        s.fill('head', beard, ('right', 'left'), 5, 8, 0, 99)
    # clothes
    s.fill('body', shirt, shade=1)
    arms = {'long': 11, 'short': 4, 'none': 0}[sleeves]
    if arms:
        s.limbs(['rarm', 'larm'], shirt, 0, arms, shade=1)
    s.limbs(['rleg', 'lleg'], pants, 0, 10, shade=1)
    s.limbs(['rleg', 'lleg'], shoes, 10, 12)
    for leg in ('rleg', 'lleg'):
        s.fill(leg, shoes, ('bottom',))
    s.fill('body', belt, s.SIDE, 11, 12)
    s.fill('body', skin, ('front',), 0, 1, 3, 5)
    if jacket:
        s.fill('jacket', jacket, ('right', 'back', 'left'), 0, 12, shade=1)
        s.fill('jacket', jacket, ('front',), 0, 12, 0, 3, shade=1)
        s.fill('jacket', jacket, ('front',), 0, 12, 5, 8, shade=1)
        s.limbs(['rsleeve', 'lsleeve'], jacket, 0, 10, shade=1)
    if tie:
        s.dots('body', 'front', ['   tt   '] * 8, {'t': tie})
    if vest:
        s.fill('jacket', vest, s.SIDE, 1, 10, shade=1)
        dark = '%02x%02x%02x' % tuple(int(v * .7) for v in rgb(vest))
        s.dots('jacket', 'front', ['', '', ' pp  pp ', ' pp  pp ', '', 'pppppppp'], {'p': dark})
    if cap:
        s.fill('hat', cap, ('top',))
        s.fill('hat', cap, s.SIDE, 0, 3)
        s.fill('hat', '%02x%02x%02x' % tuple(int(v * .6) for v in rgb(cap)), ('front',), 2, 3)
    if shades:
        s.dots('hat', 'front', ['', '', '', '', 'kkkkkkkk', ' kk  kk '], {'k': '15171a'})
        s.fill('hat', '15171a', ('right', 'left'), 4, 5)
    if bandana:
        s.dots('hat', 'front', ['', '', '', '', '', 'bbbbbbbb', 'bbbbbbbb', ' bbbbbb '], {'b': bandana})
        s.fill('hat', bandana, ('right', 'left'), 5, 7)
    if extra:
        extra(s)
    s.save()


def badge(text):
    def f(s):
        s.dots('body' if text == 'cop' else 'jacket', 'front', ['', '', '     y  ', '     y  '], {'y': 'e8c34a'})
        if text == 'swat':
            s.dots('jacket', 'back', ['', '', ' wwwwww ', ' wwwwww '], {'w': 'dfe3e6'})
            s.fill('hat', '1b1f24', s.SIDE, 0, 5)
            s.fill('hat', '1b1f24', ('top',))
            s.fill('hat', '3f4d58', ('front',), 3, 5, 1, 7)
            s.fill('head', '15181c', s.SIDE, 5, 8)
    return f


def skins():
    person('civ_1', shirt='b5473c', pants='33415c', sleeves='short')
    person('civ_2', skin='8d5a3a', hair='17110d', shirt='e3e0d6', pants='5a4a3a', beard='17110d')
    person('civ_3', skin='edbd98', hair='c99a4b', shirt='3f7a6b', pants='23272e', cut='long', lips='b5524f')
    person('civ_4', skin='c98f63', hair='1f1712', shirt='e8e8e8', pants='262b36', jacket='3a4256', tie='8d2f2f')
    person('civ_5', skin='6b4027', hair='0f0c0a', shirt='e0a92e', pants='2d3646', sleeves='short', cut='short')
    person('civ_6', skin='f0c8a4', hair='7a3b1d', shirt='8a6fb0', pants='c8bfae', cut='bun', sleeves='short', lips='c25a55')
    person('civ_7', skin='d9a47c', hair='9a9a96', shirt='6b7a4a', pants='4a4234', beard='a9a9a4')
    person('civ_8', skin='b87a50', hair='221812', shirt='2f6fa8', pants='1f2329', cap='2f6fa8', sleeves='short')
    person('civ_9', skin='5a3521', hair='14100e', shirt='c24f7c', pants='2b2f3a', cut='long', sleeves='short', lips='8d3b3b')
    person('civ_10', skin='e6b48c', hair='2a2a2c', shirt='4a4d52', pants='6b7078', jacket='24262a', cut='mohawk')
    for i, k in ((1, dict(skin='e0ab84', hair='4a2f1c')), (2, dict(skin='7a4b30', hair='15100d', shades=True))):
        person(f'cop_{i}', shirt='1f3157', pants='161d2e', shoes='101114', cap='182544', tie='101a30', belt='0c0d10', extra=badge('cop'), **k)
    person('swat', shirt='23282e', pants='1d2126', shoes='0f1012', vest='14171b', extra=badge('swat'))
    # gangs
    person('gang_1', skin='b87a50', hair='14100e', shirt='1b1c1f', pants='3a4256', bandana='a3221f', sleeves='short')
    person('gang_2', skin='c98f63', hair='1f1712', shirt='8f1f1c', pants='1c1e23', jacket='17181b', beard='1f1712', cut='mohawk')
    person('pier_1', skin='edbd98', hair='8a6a3a', shirt='22508f', pants='2a2d33', cap='1d3f70', sleeves='short')
    person('pier_2', skin='8d5a3a', hair='14100e', shirt='dfe3e6', pants='2f3b52', jacket='22508f', bandana='1d3f70')
    person('guard', skin='e0ab84', hair='2a2019', shirt='eceff1', pants='14161a', jacket='14161a', tie='14161a', shades=True)
    person('syndicate_1', skin='edc7a6', hair='5c4a38', shirt='3a3f45', pants='22252a', jacket='4d4537', beard='5c4a38')
    person('syndicate_2', skin='edc7a6', cut='bald', shirt='6d2b2b', pants='22252a', jacket='26282d')
    # story
    person('rosa', skin='c48a5e', hair='23150e', shirt='d8d3c8', pants='3b5578', cut='bun', sleeves='none', belt='7a4a20', lips='a34740', jacket=None,
           extra=lambda s: (s.fill('jacket', '3b5578', ('front', 'back'), 3, 12, 1, 7), s.fill('hat', 'a3221f', s.SIDE, 1, 2)))
    person('mack', skin='e3a987', hair='b9b4aa', shirt='6d5a3f', pants='3c3a38', cut='bald', beard='c4bfb5', vest='3f2f22')
    person('chispa', skin='b87a50', hair='e0c23a', shirt='17181b', pants='1f2127', jacket='d8661e', cut='mohawk', eyes='3a2415')
    person('yuki', skin='f0cfae', hair='2a1f4a', shirt='23262e', pants='17181c', jacket='5d3fa0', cut='long', eyes='3a2a20', lips='b5524f')
    person('viktor', skin='ecc6a8', hair='d7d5cf', shirt='d9d6cf', pants='1b1c20', jacket='3a2f2a', tie='7a1f1f', beard='d7d5cf', eyes='7fa3bd')
    person('hale', skin='e6b48c', hair='6d2f1a', shirt='d5dbe4', pants='161d2e', jacket='1b2844', tie='0f1830', cut='bun', extra=badge('cop'), lips='a34740')
    person('whitlock', skin='eec2a0', hair='8c8f94', shirt='f2f2f0', pants='2b3040', jacket='2b3040', tie='b08a2e', eyes='5b7f6a')
    person('clerk_1', skin='d9a47c', hair='4a2f1c', shirt='4a5a34', pants='3a3329', vest='5c6b3f', beard='4a2f1c')
    person('clerk_2', skin='7a4b30', hair='15100d', shirt='c8402f', pants='23272e', cap='c8402f', sleeves='short')
    person('clerk_3', skin='f0c8a4', hair='8a5a2a', shirt='efe9dc', pants='30343c', cut='long', lips='b5524f')
    person('doctor', skin='c98f63', hair='1a1512', shirt='7fb3c4', pants='7fb3c4', jacket='f0f2f3', shoes='e8e8e8')
    person('priest', skin='8d5a3a', hair='8d8d8a', shirt='17181b', pants='17181b', extra=lambda s: s.dots('body', 'front', ['  wwww  '], {'w': 'f2f2f0'}))
    person('pilot', skin='e0ab84', hair='6a5a48', shirt='c9bb94', pants='4a4434', jacket='5a3a22', shades=True)


# ------------------------------------------------------------------ cars and screen

FONT = {  # 5 high
    'G': ['###', '#..', '#.#', '#.#', '###'], 'F': ['###', '#..', '##.', '#..', '#..'], 'P': ['###', '#.#', '###', '#..', '#..'], 'D': ['##.', '#.#', '#.#', '#.#', '##.'],
    'S': ['###', '#..', '###', '..#', '###'], 'W': ['#.#', '#.#', '#.#', '###', '#.#'], 'A': ['###', '#.#', '###', '#.#', '#.#'], 'T': ['###', '.#.', '.#.', '.#.', '.#.'],
    'X': ['#.#', '#.#', '.#.', '#.#', '#.#'], 'I': ['#', '#', '#', '#', '#'], 'O': ['###', '#.#', '#.#', '#.#', '###'], 'L': ['#..', '#..', '#..', '#..', '###'],
    'C': ['###', '#..', '#..', '#..', '###'], 'E': ['###', '#..', '##.', '#..', '###']}


def text(d, x, y, s, color, scale=1):
    for ch in s:
        for j, row in enumerate(FONT[ch]):
            for i, c in enumerate(row):
                if c == '#':
                    d.rectangle([x + i * scale, y + j * scale, x + (i + 1) * scale - 1, y + (j + 1) * scale - 1], fill=color)
        x += (len(FONT[ch][0]) + 1) * scale


def width(s, scale=1):
    return sum(len(FONT[c][0]) + 1 for c in s) * scale - scale


def car_textures():
    rng = np.random.default_rng(7)
    n = rng.integers(238, 256, (16, 16))
    Image.fromarray(np.dstack([n, n, n, np.full((16, 16), 255)]).astype('uint8'), 'RGBA').save(path('textures', 'entity', 'car', 'body.png'))
    im = Image.new('RGBA', (128, 32))
    d = ImageDraw.Draw(im)
    text(d, (44 - width('POLICE')) // 2, 3, 'POLICE', (240, 242, 245, 255))
    text(d, (44 - width('SWAT', 2)) // 2 + 1, 11, 'SWAT', (225, 228, 232, 255), 2)
    for x in range(84):
        for y in range(7):
            if (x // 3 + y // 3) % 2 == 0 or y == 6:
                im.putpixel((44 + x, y), (20, 20, 22, 255))
    text(d, 44 + (28 - width('TAXI')) // 2, 14, 'TAXI', (25, 25, 25, 255))
    im.save(path('textures', 'entity', 'car', 'decals.png'))


def star(color, edge, name):
    big = Image.new('RGBA', (64, 64))
    d = ImageDraw.Draw(big)
    def pts(r, k=.42):
        return [(32 + np.sin(np.pi * i / 5) * (r if i % 2 == 0 else r * k), 34 - np.cos(np.pi * i / 5) * (r if i % 2 == 0 else r * k)) for i in range(10)]
    d.polygon(pts(32), fill=edge)
    d.polygon(pts(24), fill=color)
    big.resize((16, 16), Image.BOX).save(path('textures', 'gui', name + '.png'))


def item(name, rows, colors):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in colors:
                im.putpixel((x, y), rgb(colors[c]) + (255,))
    im.save(path('textures', 'item', name + '.png'))
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'streetlife:item/' + name}}, open(path('models', 'item', name + '.json'), 'w'))


def items():
    item('phone', ['', '    kkkkkkkk', '    kddkkddk', '    kbbbbbbk', '    kbgbbybk', '    kbbbbbbk', '    kbrbbwbk', '    kbbbbbbk', '    kbbbbbbk', '    kbcccc bk'.replace(' b', 'b', 1)[:12], '    kbbbbbbk', '    kbbbbbbk', '    kddwwddk', '    kkkkkkkk'],
         dict(k='1b1d21', d='2c3036', b='2f6fd6', g='58c46a', y='f2c14b', r='e0584c', w='eef1f4', c='8fb8f2'))
    item('dollars', ['', '', '', '  gggggggggg', ' gGllllllllGg', ' gllldddlllllg'[:13] + 'g', ' glldGGdlllllg'[:13] + 'g', ' gllldddlllllg'[:13] + 'g', ' gGllllllllGgg', '  ggggggggggGg', '   gGGGGGGGGgg', '    gggggggggg'],
         dict(g='2f6b3a', G='4a8f55', l='8fca8f', d='2f6b3a'))
    item('package', ['', '', '  bbbbbbbbbbbb', '  bllllttllllb', '  bllllttllllb', '  bllllttllllb', '  bbbbbttbbbbb', '  bccccttccccb', '  bccccttccccb', '  bccwwttccccb', '  bccwwttccccb', '  bccccttccccb', '  bccccttccccb', '  bbbbbbbbbbbb'],
         dict(b='5b3d20', l='c49a62', t='e3cf9a', c='a87c48', w='efe9dc'))
    item('usb_stick', ['', '', '           ww', '          wkww', '         rwwkw', '        rrrww', '       rrRrr', '      rrRrr', '     rrRrr', '    rrRrr', '    rRrr', '    rrr'],
         dict(w='c9ced3', k='2a2d31', r='8d2420', R='c4423a'))
    item('ledger', ['', '   kkkkkkkkk', '   kbbbbbbbbk', '   kbyyyyyybk', '   kbybbbbybk', '   kbyyyyyybk', '   kbbbbbbbbk', '   kbbbbbbbbk', '   kbbbbbbbbk', '   kbbbbbbbbk', '   kbbbbbbbbk', '   kbbbbbbbbk', '   kwwwwwwwwk', '   kkkkkkkkkk'],
         dict(k='1d1412', b='5b1f24', y='c9a24a', w='e9e2cf'))
    item('keycard', ['', '', '', '  wwwwwwwwwwww', '  wBBBBBBBBBBw', '  wBBBBBBBBBBw', '  wllwwwwwwwww', '  wllwkkkkkkww', '  wllwwwwwwwww', '  wwwwkkkkwyyw', '  wwwwwwwwwyyw', '  wwwwwwwwwwww'],
         dict(w='e8ebee', B='2a4f8f', l='c98f63', k='8c9196', y='e0b13e'))
    item('lockpick', ['', '', '            ss', '           sSs', '          sSs', '         sSs', '        sSs', '       sSs', '      sSs', '    kkSs', '   kKKk', '  kKKk', '  kKk', '  kk'],
         dict(s='8c9196', S='d5dade', k='2b2018', K='6d4a2a'))
    item('medkit', ['', '', '     kkkkkk', '     k    k', '  rrrrrrrrrrrr', '  rRRRRRRRRRRr', '  rRRRRwwRRRRr', '  rRRRRwwRRRRr', '  rRRwwwwwwRRr', '  rRRwwwwwwRRr', '  rRRRRwwRRRRr', '  rRRRRwwRRRRr', '  rrrrrrrrrrrr'],
         dict(k='3a3f45', r='8d2420', R='c8403a', w='f4f4f2'))
    item('car_key', ['', '', '    kkkkk', '   kKKKKKk', '   kKgKrKk', '   kKKKKKk', '   kKKKKKk', '    kkkkk', '     sSs', '     sSs', '     sSss', '     sSs', '     sSss', '     sSs', '      s'],
         dict(k='17181b', K='33373d', g='58c46a', r='e0584c', s='8c9196', S='d5dade'))
    star((242, 182, 50, 255), (40, 30, 10, 255), 'star')
    star((70, 72, 78, 170), (20, 20, 22, 170), 'star_off')


# ------------------------------------------------------------------ sounds

SR = 44100


def t(sec):
    return np.arange(int(SR * sec)) / SR


def noise(n, seed=1):
    return np.random.default_rng(seed).uniform(-1, 1, n)


def low(x, hz):
    f = np.fft.rfft(x)
    k = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(f / (1 + (k / hz) ** 4), len(x))


def band(x, a, b):
    return low(x, b) - low(x, a)


def write(name, x, stream=False):
    x = np.asarray(x, dtype=float)
    x = x / max(1e-9, np.abs(x).max()) * 0.85
    f = path('sounds', name + '.ogg')
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '3', f],
                   input=(x * 32767).astype('<i2').tobytes(), check=True)


def bell(freqs, sec, decay):
    x = t(sec)
    return sum(np.sin(2 * np.pi * f * x) * np.exp(-x * decay * (1 + i * .3)) / (i + 1) for i, f in enumerate(freqs))


def sounds():
    # Engine: firing pulses of a V8 with whole periods, so that it loops without a click.
    x = t(1.0)
    e = sum(np.sin(2 * np.pi * 27.0 * k * x + k * k * .7) / k ** .8 * (1.4 if k % 4 == 0 else 1) for k in range(1, 26))
    e = np.tanh(e * .7)
    n = low(noise(len(x), 3), 500) * (1 + np.sin(2 * np.pi * 54 * x))
    write('engine', e + n * .8)
    x = t(3.0)
    f = 900 + 420 * np.sin(2 * np.pi * x / 3 - np.pi / 2)
    ph = np.cumsum(f) / SR
    ph *= round(ph[-1]) / ph[-1]
    write('siren', np.sin(2 * np.pi * ph) + .35 * np.sin(4 * np.pi * ph) + .2 * np.sin(6 * np.pi * ph))
    x = t(.55)
    env = np.minimum(1, x * 60) * np.minimum(1, (0.55 - x) * 25)
    write('horn', sum(np.sign(np.sin(2 * np.pi * f * x)) * .5 + np.sin(2 * np.pi * f * x) for f in (392, 494)) * env)
    c = np.zeros(int(SR * .7))
    for at, fr in ((0, (1318, 2640)), (.09, (1760, 3520, 5280))):
        b = bell(fr, .55, 9)
        i = int(at * SR)
        c[i:i + len(b)] += b[:len(c) - i]
    write('cash', c + np.pad(band(noise(int(SR * .05), 4), 2000, 9000), (0, len(c) - int(SR * .05))) * .5)
    x = t(3.2)
    w = sum(np.sin(2 * np.pi * f * x * (1 - .02 * x)) for f in (55, 82.4, 110, 130.8)) * np.exp(-x * 1.1)
    w += np.tanh(np.sin(2 * np.pi * 41 * x) * 3) * np.exp(-x * 2) * 1.5 + low(noise(len(x), 5), 300) * np.exp(-x * 6) * 6
    write('wasted', w)
    x = t(2.6)
    b = band(noise(len(x), 6), 1500, 6000) * (np.exp(-x * 40) + np.where(x > .16, np.exp(-(x - .16) * 40), 0)) * 4
    b += sum(np.sin(2 * np.pi * f * x) for f in (98, 146.8, 196)) * np.exp(-x * 1.5) * np.minimum(1, x * 20)
    write('busted', b)
    write('star', np.concatenate([bell((880, 1760), .11, 14), bell((1175, 2350), .4, 9)]))
    write('clear', np.concatenate([bell((1046, 2093), .12, 12), bell((784, 1568), .12, 12), bell((523, 1046), .5, 7)]))
    # Job done: a short rising figure with a bass under it.
    p = np.zeros(int(SR * 3.2))
    for at, fr, d in ((0, (196, 392, 587), 5), (.16, (233, 466, 698), 5), (.32, (294, 587, 880), 5), (.56, (392, 784, 1175, 1568), 1.6)):
        b = bell(fr, 2.6, d) + np.tanh(np.sin(2 * np.pi * fr[0] / 2 * t(2.6)) * 2) * np.exp(-t(2.6) * d) * .5
        i = int(at * SR)
        p[i:i + len(b)] += b[:len(p) - i]
    write('passed', p)
    x = t(.9)
    k = low(noise(len(x), 8), 900) * np.exp(-x * 9) * 5 + band(noise(len(x), 9), 2500, 9000) * np.exp(-x * 5) * .7
    k += sum(np.sin(2 * np.pi * f * x) * np.exp(-x * 12) for f in (211, 347, 523, 911)) * .5
    write('crash', k)
    x = t(1.6)
    on = ((x % .8) < .5).astype(float)
    write('phone', (np.sin(2 * np.pi * 960 * x) * (np.sin(2 * np.pi * 22 * x) > 0) + .5 * np.sin(2 * np.pi * 1280 * x) * (np.sin(2 * np.pi * 22 * x) < 0)) * low(on, 60))
    x = t(.8)
    s = band(noise(len(x), 10), 700, 2600) * .8 + np.sin(2 * np.pi * (870 + 60 * np.sin(2 * np.pi * 13 * x)) * x) * .5
    write('skid', s * np.minimum(1, x * 30) * np.minimum(1, (.8 - x) * 5))
    names = ['engine', 'siren', 'horn', 'cash', 'wasted', 'busted', 'star', 'clear', 'crash', 'phone', 'skid', 'passed']
    far = {'siren': 64, 'horn': 40, 'crash': 32}
    json.dump({n: {'subtitle': 'subtitles.streetlife.' + n, 'sounds': [{'name': 'streetlife:' + n, **({'attenuation_distance': far[n]} if n in far else {})}]} for n in names},
              open(path('sounds.json'), 'w'), indent=2)


if __name__ == '__main__':
    skins()
    car_textures()
    items()
    sounds()
