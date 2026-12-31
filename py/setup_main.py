"""The setup on the phone: the player's extracted game → what the app plays from. --game infinite (BioShock Infinite 1.0.3), bs1 or bs2 (BioShock and BioShock 2 Remastered, with their newest updates).
  setup_main.py --game <game> --romfs <RomFS folder> --exefs <ExeFS folder> --out <the app's files folder> --work <scratch folder> --xlate <libxlate.so> [--jobs N] [--turnip 0|1]
Progress on stdout, one JSON object a line: {"step": n, "of": n, "name": "...", "done": n, "total": n}; the end is {"ok": true} or {"error": "...", "code": "..."}. Tool output goes to <out>/setup.log.
The RomFS is only read, and stays where it is (env.txt's DM_ROMFS). A run that is stopped can start again: every product is written beside its place and moved there when whole."""
import argparse, hashlib, json, os, re, shutil, signal, struct, subprocess, sys, threading, time
from pathlib import Path
HOME = Path(__file__).resolve().parent; SDK = ('a2e19d66bc206e512e245aef020f061c3bfbe4e8a77ca62c595a35384fcbe28b', '148394139d9d26ca8afd5c9ba5d30601')   # all three games hold the same SDK
# kit: where the game's tools, profile and lists are; main: (SHA-256, build ID); steps: seconds on a Retroid Pocket 6; passes: shader_vk.py's, (what the player reads, shaders, share of the step's time);
# reads: the finished shaders read before pass 1, 3 and 5; optimized: how many files the optimizing pass finds already there
GAMES = {
    'infinite': dict(tid='0100D560102C8000', kit=HOME, main=('3d549dd9dcac209945cf4f144f9ce59db9a83373534da506f51f86cee70dbe73', 'd970fe74db19f121df5f7e47cce8d31a'), shaders=39699,
        version='These files are from another version of the game. This app needs update 1.0.3.', steps=dict(unpack=400, check=8, rewrite=57, split=8, translate=133, copy=300), read=16374, optimized=23325, passes=[
        ('Translating the shaders', 39699, 14), ('Checking the shaders', 16374, 19), ('Translating some again', 2888, 1), ('Checking the shaders', 16374, 19), ('Optimizing the shaders', 16374, 6),
        ('Checking the shaders', 23325, 14), ('Fitting them to your phone', 39699, 37), ('Packing the shaders', 39699, 23)]),
    'bs1': dict(tid='0100AD10102B2000', kit=HOME / 'bs1', main=('46072c3556afab305a6d789046ad0cbfa5525899afefec28f5f86bdd0ffc144a', '0201a62eae00999730fd53af2bf2533d'), shaders=20427,
        version='These files are from another version of BioShock. This app needs the game with its newest update.', steps=dict(unpack=400, check=2, rewrite=38, split=3, translate=76, copy=300), read=515, optimized=19912, passes=[
        ('Translating the shaders', 20427, 7), ('Checking the shaders', 515, 1), ('Translating some again', 515, 0), ('Checking the shaders', 515, 1), ('Optimizing the shaders', 515, 1),
        ('Checking the shaders', 19912, 13), ('Fitting them to your phone', 20427, 19), ('Packing the shaders', 20427, 34)]),
    'bs2': dict(tid='01002620102C6000', kit=HOME / 'bs2', main=('4071c29f15e1780217f126113d5a3d0cf216c11a51326fc6c14610ff293d775c', '2b903cfb3911a67d743fa802f45f1018'), shaders=20376,
        version='These files are from another version of BioShock 2. This app needs the game with its newest update.', steps=dict(unpack=350, check=2, rewrite=35, split=3, translate=76, copy=250), read=2095, optimized=18281, passes=[
        ('Translating the shaders', 20376, 7), ('Checking the shaders', 2095, 1), ('Translating some again', 2095, 0), ('Checking the shaders', 2095, 1), ('Optimizing the shaders', 2095, 1),
        ('Checking the shaders', 18281, 13), ('Fitting them to your phone', 20376, 19), ('Packing the shaders', 20376, 34)]),
}
FORMAT = 1   # raise it when an app update needs the setup to run again
ap = argparse.ArgumentParser(); ap.add_argument('--game', choices=GAMES, default='infinite')
for n in ('out', 'work', 'xlate'): ap.add_argument('--' + n, required=True)
for n in ('romfs', 'exefs', 'nsp', 'update', 'keys', 'nx', 'copy-to', 'lossless', 'own'): ap.add_argument('--' + n)   # --nsp (and --update) with --keys and --copy-to: unpacked there; --own: the app's own RomFS places, a:b
ap.add_argument('--jobs', type=int, default=max(2, (os.cpu_count() or 4) - 1)); ap.add_argument('--turnip', type=int, default=1)
a = ap.parse_args(); G = GAMES[a.game]; KIT, TID, SHADERS = G['kit'], G['tid'], G['shaders']; SHA = {'main': G['main'][0], 'sdk': SDK[0]}; BUILD = {'main': G['main'][1], 'sdk': SDK[1]}
out, work = Path(a.out), Path(a.work); dest = Path(a.copy_to) if a.copy_to else None
rom, exe = (dest, work / 'nsp/ExeFS') if a.nsp else (Path(a.romfs), Path(a.exefs))
class Stop(Exception):
    def __init__(self, code, msg): super().__init__(msg); self.code = code
def tell(**k): print(json.dumps(k), flush=True)
# key: what the player reads, its share of the whole time (seconds on a Retroid Pocket 6)
def made_key(): return f'{FORMAT} {(KIT / "tools.id").read_text()}'
def made_sizes(): return {str(p.relative_to(out)): p.stat().st_size for p in [out / 'shaders.dmsv', *sorted((out / 'mods').glob('*'))]}
def made():
    try: m = json.loads((out / 'made.json').read_text()); return m['key'] == made_key() and m['sizes'] == made_sizes()
    except (OSError, ValueError, KeyError): return False
NAMES = {k: (n, G['steps'].get(k, 1)) for k, n in dict(unpack='Unpacking your game', check='Checking your game files', rewrite='Converting the game code', split='Collecting the shaders', translate='Translating the shaders', copy='Copying the game files', finish='Finishing').items()}
STEPS = (['unpack'] if a.nsp else []) + ['check'] + ([] if made() else ['rewrite', 'split', 'translate']) + (['copy'] if dest and not a.nsp else []) + ['finish']; SHARE = [NAMES[k][1] for k in STEPS]
def step(k, done=0, total=0, name=None, part=None, unit='', left=None):   # part: how much of the step is done, 0 to 1 (done / total when not given)
    i = STEPS.index(k); part = min(1, part if part is not None else done / total if total else 0)
    tell(step=i + 1, of=len(STEPS), name=name or NAMES[k][0], done=done, total=total, unit=unit, left=-1 if left is None else round(left), all=round((sum(SHARE[:i]) + SHARE[i] * part) / sum(SHARE) * 1000))
def log(s):
    with open(out / 'setup.log', 'a') as f: f.write(f'[{time.strftime("%H:%M:%S")}] {s}\n')
env = dict(os.environ, DM_TARGET='android', DM_GAME=TID, DM_GAMES_DIR=str(work / 'profile'), DM_GAMES_FIRST='1', DM_ORIG_DIR=str(work / 'orig'), DM_TOOLS=str(KIT / 'dm'), DM_XLATE=a.xlate,
           WORK=str(work / 'tmp'), TMPDIR=str(work / 'tmp'), HOME=str(work), J=str(a.jobs), PYTHONDONTWRITEBYTECODE='1', PYTHONUTF8='1')
def run(cmd, on_line=None):
    p = subprocess.Popen([sys.executable, *map(str, cmd)], env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace')
    last = []
    for ln in p.stdout:
        if not ln.startswith('progress: '): log(ln.rstrip())
        last = (last + [ln.strip()])[-3:]
        if on_line: on_line(ln)
    if p.wait(): raise Stop('tool', f'{Path(cmd[0]).name} stopped (code {p.returncode}): {" / ".join(last)[-400:]}')

def check():
    step('check')
    for n in ('main', 'sdk'):
        p = exe / n
        if not p.is_file(): raise Stop('exefs', f'There is no "{n}" file in the ExeFS folder.')
        d = p.read_bytes()
        if d[:4] != b'NSO0': raise Stop('exefs', f'The "{n}" file is not a Switch program file.')
        if d[0x40:0x50].hex() != BUILD[n]: raise Stop('version', G['version'])
        if hashlib.sha256(d).hexdigest() != SHA[n]:   # the same build packed another way (uncompressed by the dumper) is fine: its contents carry their own hashes
            check_nso(n, d)
    want = [l.rstrip('\n').split('\t') for l in open(KIT / 'romfs_files.tsv')]
    missing, sizes = [], []
    for i, (size, rel) in enumerate(want):
        if i % 200 == 0: step('check', i, len(want), unit='files')
        try: s = os.stat(rom / rel).st_size
        except OSError: missing.append(rel); continue
        if s != int(size): sizes.append(rel)
    log(f'files: {len(want)} wanted, {len(missing)} missing, {len(sizes)} of another size: {missing[:10]} {sizes[:10]}')
    bad = missing + sizes
    if bad: raise Stop('files', f'{len(bad):,} of {len(want):,} game files are missing or incomplete, for example {bad[0]}. Copy the RomFS folder again.')

def segments(d):
    import lz4.block
    fl = struct.unpack_from('<I', d, 0xc)[0]
    for i in range(3):
        fo, mo, sz = struct.unpack_from('<III', d, 0x10 + 16 * i); raw = d[fo:fo + struct.unpack_from('<I', d, 0x60 + 4 * i)[0]]
        yield i, mo, lz4.block.decompress(raw, uncompressed_size=sz) if fl >> i & 1 else raw
def check_nso(n, d):
    fl = struct.unpack_from('<I', d, 0xc)[0]
    for i, _, raw in segments(d):
        if fl >> (3 + i) & 1 and hashlib.sha256(raw).digest() != d[0xa0 + 32 * i:0xc0 + 32 * i]: raise Stop('exefs', f'The "{n}" file is damaged. Copy the ExeFS folder again.')

def rewrite():
    step('rewrite', 0, 100); (work / 'orig').mkdir(); mods = work / 'mods'; mods.mkdir()
    for n in ('main', 'sdk'):
        img = bytearray()
        for _, mo, raw in segments((exe / n).read_bytes()): img.extend(bytes(max(0, mo + len(raw) - len(img)))); img[mo:mo + len(raw)] = raw
        (work / 'orig' / f'{BUILD[n]}.img').write_bytes(img)
    errs, part, shown = [], {'main': 0.0, 'sdk': 0.0}, [0]
    def one(n):
        def line(s):   # each pass over the code counts its pieces; the last ones are short: never back, and never full before the end
            if m := re.search(r'\((\d+)/(\d+) pieces\)', s): part[n] = max(part[n], 0.9 * int(m.group(1)) / int(m.group(2))); now()
        def now():
            v = int(80 * part['main'] + 20 * part['sdk'])
            if v > shown[0]: shown[0] = v; step('rewrite', v, 100)
        try: run([KIT / 'dm/tools/patch_nso.py', exe / n, mods, n], line); part[n] = 1; now()
        except Exception as e: errs.append(e)
    ts = [threading.Thread(target=one, args=(n,)) for n in ('main', 'sdk')]
    for t in ts: t.start()
    for t in ts: t.join()
    if errs: raise errs[0]
    shutil.rmtree(work / 'orig')

def split():
    step('split'); links = work / 'split/RomFS'
    for rel in open(KIT / 'shader_files.txt').read().split('\n'):
        if rel: (links / rel).parent.mkdir(parents=True, exist_ok=True); os.symlink(rom / rel, links / rel)
    prof = work / 'profile' / TID; got = []
    def line(s):
        if m := re.match(r'progress: split: (\d+)/(\d+)', s): step('split', int(m.group(1)), int(m.group(2)), unit='files')
        elif m := re.match(r'shaders: (\d+) \(', s): got.append(int(m.group(1)))
    run([HOME / 'run_split.py', links, exe / 'main', work / 'pkg', prof / 'shader_map.tsv', prof / 'shader_facts.tsv', prof / 'shader_pairs.tsv'], line)
    if got != [SHADERS]: raise Stop('shaders', f'Found {got[0] if got else 0:,} shaders in the game files, but this version has {SHADERS:,}. Copy the RomFS folder again.')

def translate():
    P, R = G['passes'], G['read']
    at, n0, read0, stop, lock = [0], [0], [0], threading.Event(), threading.Lock()
    def show(i, n):
        with lock:
            if i < at[0]: return
            if i > at[0]: at[0], n0[0] = i, 0; log(f'pass {i}: {P[i][0]}')
            n0[0] = n = min(max(n, n0[0]), P[i][1]); w = sum(p[2] for p in P)
            step('translate', n, P[i][1], P[i][0], (sum(p[2] for p in P[:i]) + P[i][2] * n / P[i][1]) / w, 'shaders')
    def line(s):
        if m := re.match(r'progress: reading: (\d+)', s):
            r = int(m.group(1)); i = 1 if r <= R else 3 if r <= 2 * R else 5
            if at[0] <= i: show(i, r - {1: 0, 3: R, 5: 2 * R}[i])
        elif m := re.match(r'progress: (translating|optimizing|finishing|compressing)(.*?): (\d+)/(\d+) shaders', s):
            i = {'translating': 2 if 'again' in m.group(2) else 0, 'optimizing': 4, 'finishing': 6, 'compressing': 7}[m.group(1)]; show(i, int(m.group(3)))
        elif s.startswith('translating ') and ' batches ...' in s: show(0, 0)
        elif s.startswith('optimizing ') and '...' in s: show(4, 0)
    def watch():   # a batch reports only when it ends: count the translator's files meanwhile
        while not stop.wait(1):
            i = at[0]
            if i not in (0, 4): continue
            for d in (work / 'tmp').glob('shvk_*'):
                try: n = sum(e.name.endswith('.spv') and not e.name.endswith('.base.spv') for e in os.scandir(d))
                except OSError: continue
                show(i, n if i == 0 else n - G['optimized'])
    threading.Thread(target=watch, daemon=True).start()
    try: run([HOME / 'run_shaders.py', work / 'pkg', work / 'shaders.dmsv', '--jobs', a.jobs, '--report', work / 'report.json'], line)
    finally: stop.set()
    r = json.loads((work / 'report.json').read_text()); log(f'shaders: {len(r["expected"]):,} expected, {len(r["failed"])} failed')
    if len(r['failed']) > SHADERS // 100: raise Stop('shaders', f'{len(r["failed"]):,} shaders could not be translated.')
    keep()

def wanted(): return [(int(z), rel) for z, rel in (l.rstrip('\n').split('\t') for l in open(KIT / 'romfs_files.tsv'))]

def unpack():
    """The player's own NSP or XCI files, with their own console's keys, by nx_extract (LibHac): the ExeFS to the scratch folder, the RomFS to its place"""
    if not a.keys: raise Stop('keys', 'An NSP needs the keys file (prod.keys) from your own console.')
    total = sum(z for z, _ in wanted()); step('unpack', 0, total, unit='bytes'); t = dest.parent / 'unpacking'; shutil.rmtree(t, ignore_errors=True); t.mkdir(parents=True)
    t0 = time.time(); S = work / 'ssl'; S.mkdir(); L = Path(os.path.realpath(a.nx)).parent   # as run_shaders.py: .NET looks for OpenSSL under these names
    for n in ('ssl', 'crypto'):
        for v in ('', '.3'): os.symlink(L / f'lib{n}_python.so', S / f'lib{n}.so{v}')
    cmd = [a.nx, a.keys] + ([a.nsp, a.update] if a.update else ['--merged', a.nsp]) + [str(t)]
    p = subprocess.Popen(cmd, env=dict(env, LD_LIBRARY_PATH=f'{S}:{L}', DOTNET_OPENSSL_VERSION_OVERRIDE='3'), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace'); last = []
    try:
        for ln in p.stdout:
            if m := re.match(r'progress: (\d+)', ln): n = min(int(m.group(1)), total); el = time.time() - t0; step('unpack', n, total, unit='bytes', left=(total - n) / (n / el) + 210 if el > 15 and n else None); continue
            log(ln.rstrip()); last = (last + [ln.strip()])[-40:]
        if p.wait():
            txt = ' '.join(last)
            if 'No space left' in txt: raise OSError(28, 'full')
            if re.search(r'key|MissingKey|InvalidDataException|NcaOpen', txt): raise Stop('keys', 'These files could not be opened with this keys file. Use the prod.keys of your own console, made after the game was dumped.')
            raise Stop('nsp', f'The game file could not be unpacked: {next((x for x in last if "xception" in x or "RED" in x), last[-1] if last else "no message")[:300]}')
        (work / 'nsp').mkdir(); shutil.copytree(t / 'ExeFS', exe); shutil.rmtree(dest, ignore_errors=True); (t / 'RomFS').rename(dest)
    finally: shutil.rmtree(t, ignore_errors=True)

PER_FILE = 300_000 if str(dest).startswith('/storage/emulated') else 5_000_000   # what making one file costs, in bytes of a large one's time: an SD card (exFAT, mounted dirsync) waits for each
def copy():
    """The RomFS to the storage the player chose, several files at a time (an SD card waits on each small one); a file already there whole is kept, so a copy that was stopped goes on: one cut short is smaller, and no .partial name saves a second wait a file"""
    files = wanted(); total = sum(z for z, _ in files); cost = total + PER_FILE * len(files); lock = threading.Lock(); done = [0, 0]; shown = [0.0]; t0 = time.time(); skipped = [0]; bad = []; it = iter(files)
    def tick(b, n, skip=False):
        with lock:
            done[0] += b; done[1] += n; c = done[0] + PER_FILE * done[1]
            if skip: skipped[0] += b + PER_FILE * n
            t = time.time()
            if t - shown[0] > 0.3 or done[1] == len(files):
                shown[0] = t; rate = (c - skipped[0]) / max(t - t0, 0.1); step('copy', done[0], total, part=c / cost, unit='bytes', left=(cost - c) / rate if t - t0 > 15 and rate else None)
    def work_():
        buf = memoryview(bytearray(4 << 20))
        while not bad:
            with lock: z, rel = next(it, (None, None))
            if rel is None: return
            d = dest / rel
            try:
                try: same = d.stat().st_size == z
                except OSError: same = False; d.parent.mkdir(parents=True, exist_ok=True)
                if same: tick(z, 1, True); continue
                got = 0
                with open(rom / rel, 'rb', 0) as f, open(d, 'wb', 0) as o:
                    while n := f.readinto(buf):
                        b = buf[:n]
                        while b: b = b[o.write(b):]
                        got += n; tick(n, 0)
                if got != z: raise OSError(5, 'the copy came out short', rel)
                tick(0, 1)
            except BaseException as e: bad.append(e); return
    step('copy', 0, total, unit='bytes'); ts = [threading.Thread(target=work_) for _ in range(4)]
    for t in ts: t.start()
    for t in ts: t.join()
    if bad: raise bad[0]

def put(src, name):   # copied beside its place (another volume), then moved there
    d, t = out / name, out / (name + '.partial'); shutil.rmtree(t, ignore_errors=True) if t.is_dir() else t.unlink(missing_ok=True)
    shutil.copytree(src, t) if src.is_dir() else shutil.copyfile(src, t)
    if d.is_dir(): shutil.rmtree(d)
    t.rename(d)

def keep():
    """The code and the shaders go to their place as soon as they are made: a setup that stops after this, or runs again with other choices, does not make them again"""
    for n in ('setup.json', 'made.json'): (out / n).unlink(missing_ok=True)
    put(work / 'mods', 'mods'); put(work / 'shaders.dmsv', 'shaders.dmsv')
    (work / 'made.json').write_text(json.dumps({'key': made_key(), 'sizes': made_sizes()})); put(work / 'made.json', 'made.json')

def finish():
    play = dest or rom
    step('finish')
    rows = [f'DM_LANG=en-US'] + [l.rstrip('\n').split('\t', 1)[1] for l in open(KIT / 'profile' / TID / 'android.tsv') if l.startswith('env\t')]
    rows += [f'DM_ROMFS={play}', f'DM_SHARED_FONT_EXT={out}/nintendo_ext.ttf'] + (['DM_VK_DRIVER=libvulkan_freedreno.so'] if a.turnip else [])
    if a.game != 'infinite' and not str(play).startswith('/storage/emulated'): rows += ['DM_FS_RO_DIRFD=1', 'DM_FS_RO_DIRCOUNT_ONCE=1']   # as the porter does for an SD card, where looking up a file is slow
    if a.lossless: rows += ['DM_VK_FRAMEGEN_ENGINE=1']   # after the profile's row: the last one wins
    (out / 'setup.json').unlink(missing_ok=True)
    put(HOME / 'nintendo_ext.ttf', 'nintendo_ext.ttf')
    if a.lossless: (out / 'lossless').mkdir(exist_ok=True); put(Path(a.lossless), 'lossless/Lossless.dll')
    for o in (a.own or '').split(':'):   # a copy the app made before in its other storage
        if o and Path(o) != play and Path(o).is_dir() and Path(o).name == 'RomFS' and Path(o) != rom: shutil.rmtree(o, ignore_errors=True)
    (work / 'env.txt').write_text('# Written by the setup; KEY=VALUE per line, read by the game at launch\n' + '\n'.join(rows) + '\n'); put(work / 'env.txt', 'env.txt')
    (work / 'setup.json').write_text(json.dumps({'format': FORMAT, 'romfs': str(play), 'made': int(time.time())})); put(work / 'setup.json', 'setup.json')   # last: the app plays only when it is there

def ends():
    """Stopped by the player (SIGTERM), or the app is gone (its end of stdin closes): every child ends too"""
    def stop(*_): signal.signal(signal.SIGTERM, signal.SIG_IGN); os.killpg(0, signal.SIGTERM); shutil.rmtree(work, ignore_errors=True); os._exit(3)
    os.setpgid(0, 0); signal.signal(signal.SIGTERM, stop)
    def watch():
        while os.read(0, 64): pass
        os.kill(os.getpid(), signal.SIGTERM)
    if a.own is not None: threading.Thread(target=watch, daemon=True).start()   # (only under the app)

def main():
    ends(); t0 = time.time(); out.mkdir(parents=True, exist_ok=True); (out / 'setup.log').unlink(missing_ok=True); shutil.rmtree(work, ignore_errors=True); (work / 'tmp').mkdir(parents=True)
    log(f'setup: {a.game}, {a.jobs} jobs, RomFS {rom}, ExeFS {exe}, copy to {dest}, Lossless Scaling {bool(a.lossless)}, Turnip {a.turnip}')
    try:
        shutil.copytree(KIT / 'profile', work / 'profile')
        for f in (globals()[k] for k in STEPS): t = time.time(); f(); log(f'== {f.__name__}: {time.time() - t:.1f} s')
        log(f'done in {time.time() - t0:.0f} s'); tell(ok=True, seconds=int(time.time() - t0)); return 0
    except Stop as e: log(f'stopped: {e}'); tell(error=str(e), code=e.code)
    except OSError as e: log(f'stopped: {e!r}'); tell(error='The storage is full.' if e.errno == 28 else f'A file could not be read or written: {e}', code='space' if e.errno == 28 else 'io')
    except Exception as e:
        import traceback; log(traceback.format_exc()); tell(error=f'Something unexpected went wrong: {e}', code='bug')
    finally: shutil.rmtree(work, ignore_errors=True)
    return 1
sys.exit(main())
