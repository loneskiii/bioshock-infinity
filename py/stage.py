#!/usr/bin/env python3
"""Puts together what the setup runs on the phone: Python's standard library, capstone and lz4, the engine's tools and this game's profile → build/pyhome (packed into the app as pyhome.zip).
Nothing of the game goes in: the few instruction words that the patch tables name as "original" are left out and read from the player's own files (setup_main.py), and the list of the
files with shaders holds names only.   stage.py <out dir>"""
import hashlib, importlib.util, os, re, shutil, sys, zipfile
from pathlib import Path
A = Path(__file__).resolve().parent.parent; W = Path(os.environ['WORK'])   # env.sh: the three engines, the three games' profiles and the player's own files
out = Path(sys.argv[1]); shutil.rmtree(out, ignore_errors=True)
# ---- the standard library, without what the setup never imports
DROP = {'test', 'idlelib', 'ensurepip', 'tkinter', 'turtledemo', 'lib2to3', 'pydoc_data', 'venv', 'unittest', 'sqlite3', 'curses', 'asyncio', 'wsgiref', 'xmlrpc', '__pycache__', 'config-3.14-aarch64-linux-android', 'site-packages', '_pyrepl', 'dbm', 'html', 'http', 'email', 'tomllib', 'xml'}
KEEP = {'email', 'html', 'http', 'xml'} - {'xml'}   # importlib.resources and zipfile reach into some of these
DYN = re.compile(r'^(_test|_xx|xx|_ssl|_sqlite3|_codecs_|_multibytecodec|_asyncio|_lsprof|_remote|_interp|pyexpat|_elementtree|_ctypes_test|_curses|_zoneinfo|_decimal|_hashlib)')
src = A / 'build/py/dist/prefix/lib/python3.14'; lib = out / 'lib/python3.14'
def skip(d, names):
    top = Path(d) == src
    return [n for n in names if n == '__pycache__' or top and n in DROP - KEEP or Path(d).name == 'lib-dynload' and DYN.match(n)]
shutil.copytree(src, lib, ignore=skip)
shutil.copytree(A / 'build/pyext', lib / 'site-packages')
for n in ('setup_main.py', 'run_split.py', 'run_shaders.py'): shutil.copyfile(A / 'py' / n, out / n)
shutil.copyfile(A / 'build/font/nintendo_ext.ttf', out / 'nintendo_ext.ttf')
def game(kit, DM, TID, main, PROFILE, rom):
    """One game's tools, profile and lists, in kit"""
    BUILDS = {main, '148394139d9d26ca8afd5c9ba5d30601'}
    # ---- the engine's tools
    eng = kit / 'dm'
    def take(rel):
        d = eng / rel; d.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(DM / rel, d)
    for rel in ['tools/patch_nso.py', 'tools/nso_code.py', 'tools/nso_asm.py', 'games/game.py', 'settings.tsv', 'android/overlay_default.tsv', 'gfx/tools/dmsh_chain.lock']: take(rel)
    for d in ('gfx/tools', 'android/tools', 'games'):
        for p in sorted((DM / d).glob('*.py')): take(f'{d}/{p.name}')
    def patches(rel):   # a patch file with only this game's builds, and "original" values read from the player's file by offset
        s = importlib.util.spec_from_file_location('p', DM / rel); m = importlib.util.module_from_spec(s); s.loader.exec_module(m)
        if getattr(m, 'FRAME_STEP', None) and BUILDS & set(m.FRAME_STEP): sys.exit(f'{rel}: FRAME_STEP of this game is not handled here')
        txt = ['# made by setup-app/py/stage.py; the original bytes come from the player\'s own files', 'import os',
               "def orig(b, off, n):\n    with open(os.path.join(os.environ['DM_ORIG_DIR'], b + '.img'), 'rb') as f: f.seek(off); return f.read(n)", 'CUTS, OBS = {}, {}']
        why = lambda w: re.split(r';? ?orig | mov ', w)[0].strip()
        for b, v in getattr(m, 'CUTS', {}).items():
            if b in BUILDS: txt.append(f'CUTS[{b!r}] = [' + ', '.join(f'({o:#x}, orig({b!r}, {o:#x}, {len(nb) // 2}).hex(), {nb!r}, {why(w)!r})' for o, ob, nb, w in v) + ']')
        for b, v in getattr(m, 'OBS', {}).items():
            if b in BUILDS: txt.append(f'OBS[{b!r}] = [' + ', '.join(f"({o:#x}, {n}, '%08x' % int.from_bytes(orig({b!r}, {o:#x}, 4), 'little'), {why(w)!r})" for o, n, ow, w in v) + ']')
        d = eng / rel; d.parent.mkdir(parents=True, exist_ok=True); d.write_text('\n'.join(txt) + '\n')
    patches('tools/sdk_patches.py')
    if (DM / f'games/{TID}/patches.py').exists(): patches(f'games/{TID}/patches.py')
    prof = kit / 'profile' / TID; prof.mkdir(parents=True)
    for n in ('game.tsv', 'android.tsv'): shutil.copyfile(PROFILE / n, prof / n)
    # ---- which of the game's files hold shaders (names only), and what a full copy looks like (names and sizes)
    srcs = sorted({c[4].split('#')[0] for l in open(PROFILE / 'shader_map.tsv') if len(c := l.rstrip('\n').split('\t')) > 4 and c[4].startswith('/')})
    (kit / 'shader_files.txt').write_text(''.join(s[1:] + '\n' for s in srcs))
    files = sorted((p.relative_to(rom).as_posix(), p.stat().st_size) for p in rom.rglob('*') if p.is_file() and p.name != '.DS_Store')
    (kit / 'romfs_files.tsv').write_text(''.join(f'{s}\t{n}\n' for n, s in files))
    # what the code and the shaders are made with: the setup makes them again when this changes
    h = hashlib.sha256()
    for f in sorted([*(kit / 'dm').rglob('*'), *(kit / 'profile').rglob('*'), out / 'run_split.py', out / 'run_shaders.py', kit / 'shader_files.txt']):
        if f.is_file(): h.update(str(f.relative_to(kit if f.is_relative_to(kit) else out)).encode() + b'\0' + f.read_bytes())
    (kit / 'tools.id').write_text(h.hexdigest())
    print(f'{kit}: {len(files):,} game files listed, {len(srcs)} with shaders')
for kit, name, tid, main in ((out, 'infinite', '0100D560102C8000', 'd970fe74db19f121df5f7e47cce8d31a'), (out / 'bs1', 'bioshock1', '0100AD10102B2000', '0201a62eae00999730fd53af2bf2533d'),
                             (out / 'bs2', 'bioshock2', '01002620102C6000', '2b903cfb3911a67d743fa802f45f1018')):
    game(kit, W / 'engine' / name / 'nxnative/dm', tid, main, W / 'profiles' / name / tid, W / 'games' / name / 'RomFS')
z = out.with_suffix('.zip'); z.unlink(missing_ok=True)
with zipfile.ZipFile(z, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as f:
    for p in sorted(out.rglob('*')):
        if p.is_file(): f.write(p, p.relative_to(out).as_posix())
print(f'{out}: {z.stat().st_size / 2**20:.1f} MB packed')
