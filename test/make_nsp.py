"""A made-up NSP with made-up keys and made-up contents, to test the phone's NSP reader: nothing in it is anyone's game. make_nsp.py <out dir>"""
import hashlib, os, random, struct, subprocess, sys
from pathlib import Path
o = Path(sys.argv[1]); o.mkdir(parents=True, exist_ok=True); R = random.Random(7); rnd = lambda n: R.randbytes(n)
HK, KAK, CTR = rnd(32), rnd(16), rnd(16); sha = lambda b: hashlib.sha256(b).digest(); pad = lambda b, n: b + bytes(-len(b) % n)
def ssl(mode, key, iv, d): return subprocess.run(['openssl', 'enc', f'-aes-128-{mode}', '-K', key.hex(), '-nopad'] + (['-iv', iv.hex()] if iv else []), input=d, stdout=subprocess.PIPE, check=True).stdout
def xts(d):
    out = b''
    for s in range(len(d) // 512):
        t = int.from_bytes(ssl('ecb', HK[16:], None, s.to_bytes(16, 'big')), 'little'); tw = []
        for _ in range(32): tw.append(t); t = t << 1; t = (t ^ 0x87) & (1 << 128) - 1 if t >> 128 else t
        T = b''.join(x.to_bytes(16, 'little') for x in tw); x = lambda a: bytes(p ^ q for p, q in zip(a, T)); out += x(ssl('ecb', HK[:16], None, x(d[s * 512:s * 512 + 512])))
    return out
def pfs(files):
    st, ent, off = b'', b'', 0
    for n, d in files: ent += struct.pack('<QQII', off, len(d), len(st), 0); st += n.encode() + b'\0'; off += len(d)
    st = pad(st, 32); return b'PFS0' + struct.pack('<III', len(files), len(st), 0) + ent + st + b''.join(d for _, d in files)
def romfs(tree):   # {path: bytes}, one level of folders
    dirs = [''] + sorted({p.split('/')[0] for p in tree if '/' in p}); NO = 0xffffffff; dmeta, fmeta, data = bytearray(), bytearray(), b''; doff = {}
    for d in dirs: doff[d] = len(dmeta); dmeta += bytes(0x18) + pad(d.encode(), 4)
    def h(parent, name):
        v = parent ^ 123456789
        for c in name.encode(): v = (v >> 5 | v << 27) & 0xffffffff ^ c
        return v
    nd, nf = 3, 5; dt, ft = [NO] * nd, [NO] * nf; first = {}; last = {}
    for p, b in sorted(tree.items()):
        d, _, n = p.rpartition('/'); at = len(fmeta); data = pad(data, 16); k = h(doff[d], n) % nf; fmeta += struct.pack('<IIQQII', doff[d], NO, len(data), len(b), ft[k], len(n)) + pad(n.encode(), 4); ft[k] = at; data += b
        if d in last: struct.pack_into('<I', fmeta, last[d] + 4, at)
        else: first[d] = at
        last[d] = at
    for i, d in enumerate(dirs):
        par = 0; sib = doff[dirs[i + 1]] if 0 < i < len(dirs) - 1 else NO; k = h(par, d) % nd; struct.pack_into('<IIIIII', dmeta, doff[d], par, sib, doff[dirs[1]] if i == 0 and len(dirs) > 1 else NO, first.get(d, NO), dt[k], len(d)); dt[k] = doff[d]
    parts = [struct.pack(f'<{nd}I', *dt), bytes(dmeta), struct.pack(f'<{nf}I', *ft), bytes(fmeta)]; data = pad(data, 16); off = 0x200 + len(data); hd = struct.pack('<Q', 0x50)
    for p in parts: hd += struct.pack('<QQ', off, len(p)); off += len(p)
    return (hd + struct.pack('<Q', 0x200)).ljust(0x200, b'\0') + data + b''.join(parts)
def sec_pfs(files):
    d = pfs(files); bs = 0x1000; ht = b''.join(sha(d[i:i + bs]) for i in range(0, len(d), bs)); body = pad(ht, 0x200) + d; info = sha(ht) + struct.pack('<II', bs, 2) + struct.pack('<4Q', 0, len(ht), len(body) - len(d), len(d)); return 1, 2, info, body
def sec_rom(img):
    B = 0x4000; levels = [img]
    for _ in range(5): p = levels[0]; levels.insert(0, b''.join(sha(p[i:i + B].ljust(B, b'\0')) for i in range(0, len(p), B)))
    body, desc = b'', b''
    for l in levels: body = pad(body, B); desc += struct.pack('<QQII', len(body), len(l), 14, 0); body += l
    return 0, 3, b'IVFC' + struct.pack('<III', 0x20000, 0x20, 7) + desc + bytes(0x20) + sha(levels[0].ljust(B, b'\0')), body
def nca(ctype, secs, tid=0x0100000000001000):
    hdr = bytearray(0xC00); body = b''; at = 0xC00
    for i, (fs, ht, info, b) in enumerate(secs):
        b = pad(b, 0x200); f = bytearray(0x200); struct.pack_into('<HBBB', f, 0, 2, fs, ht, 3); f[8:8 + len(info)] = info; hdr[0x400 + 0x200 * i:0x600 + 0x200 * i] = f; hdr[0x280 + 32 * i:0x2a0 + 32 * i] = sha(bytes(f))
        struct.pack_into('<IIII', hdr, 0x240 + 16 * i, at // 0x200, (at + len(b)) // 0x200, 1, 0); body += ssl('ctr', CTR, (at >> 4).to_bytes(16, 'big'), b); at += len(b)
    hdr[0x200:0x204] = b'NCA3'; hdr[0x205] = ctype; struct.pack_into('<QQ', hdr, 0x208, at, tid); struct.pack_into('<I', hdr, 0x21c, 0x000c1100); hdr[0x300:0x340] = ssl('ecb', KAK, None, bytes(32) + CTR + bytes(16)); return xts(bytes(hdr)) + body
tree = {'hello.txt': b'made up\n', 'XGame/a.bin': rnd(3_000_000), 'XGame/b.bin': rnd(70_001), 'Zed/c.bin': rnd(5)}; exe = [('main', rnd(300_000)), ('main.npdm', rnd(900)), ('sdk', rnd(50_000))]
prog = nca(0, [sec_pfs(exe), sec_rom(romfs(tree))]); (o / 'game.nsp').write_bytes(pfs([(hashlib.sha256(prog).hexdigest()[:32] + '.nca', prog)])); (o / 'prod.keys').write_text(f'header_key = {HK.hex()}\nkey_area_key_application_00 = {KAK.hex()}\n')
with open(o / 'sums.txt', 'w') as f:
    for n, b in [('ExeFS/' + n, b) for n, b in exe] + [('RomFS/' + n, b) for n, b in tree.items()]: f.write(f'{hashlib.sha256(b).hexdigest()}  {n}\n')
