"""shader_vk.py with the translator as a program of its own (libxlate.so) instead of `dotnet dmsh_xlate.dll`"""
import os, runpy, subprocess, sys, threading, time
T = os.environ['DM_TOOLS'] + '/android/tools'; X = os.environ['DM_XLATE']; sys.path.insert(0, T)
run = subprocess.run
# .NET's SHA-256 is OpenSSL's, looked for as libssl.so.3: the app has one (Python's), under a name the package manager extracts; the phone's own libssl is BoringSSL and does not fit
S = os.environ['WORK'] + '/ssl'; os.makedirs(S, exist_ok=True); L = os.path.dirname(os.path.realpath(X))
for n in ('ssl', 'crypto'):
    for v in ('', '.3'):
        if not os.path.islink(f'{S}/lib{n}.so{v}'): os.symlink(f'{L}/lib{n}_python.so', f'{S}/lib{n}.so{v}')
E = dict(os.environ, LD_LIBRARY_PATH=f'{S}:{L}', DOTNET_OPENSSL_VERSION_OVERRIDE='3')
def run_(cmd, *a, **k): return run([X, *cmd[2:]], *a, **{**k, 'env': E}) if cmd[0] == X else run(cmd, *a, **k)
subprocess.run = run_
# Counts for the passes that shader_vk.py does in silence: the reads of finished shaders in this process, and the forked children's shares
for d in ('tools', 'gfx/tools', 'host/tools', 'android/tools'): sys.path.append(f"{os.environ['DM_TOOLS']}/{d}")
import forkpool, shader_products
ME = os.getpid(); seen = [0, 0.0]; output = shader_products.output; fork_map = forkpool.fork_map
def output_(*a, **k):
    if os.getpid() == ME:
        seen[0] += 1
        if time.time() - seen[1] > 0.5: seen[1] = time.time(); print(f'progress: reading: {seen[0]}', flush=True)
    return output(*a, **k)
def fork_map_(fn, items, jobs=8, init=None):
    items = list(items); r, w = os.pipe(); t = len(items); n = [0]
    def one(x):
        try: return fn(x)
        finally: os.write(w, b'.')
    def count():
        last = 0
        while b := os.read(r, 4096):
            n[0] += b.count(b'.')
            if time.time() - last > 0.5: last = time.time(); print(f'progress: finishing: {n[0]}/{t} shaders', flush=True)
            if b'!' in b: return
    th = threading.Thread(target=count, daemon=True); th.start()
    try: return fork_map(one, items, jobs, init)
    finally: os.write(w, b'!'); th.join(); os.close(r); os.close(w)
shader_products.output = output_; forkpool.fork_map = fork_map_
sys.argv = [T + '/shader_vk.py'] + sys.argv[1:] + ['--dotnet', X, '--xlate', 'native']
runpy.run_path(sys.argv[0], run_name='__main__')
