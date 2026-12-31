"""shader_split.py on Android, which has no process pool (no POSIX semaphores): its pool is replaced by forked children, and its RomFS is a folder of links to the files that hold shaders.
The game stores most shaders in many of its packages. Handing every copy back at once took more memory than a phone has, so a child sends each shader once, file by file, and the parent keeps one copy"""
import os, pickle, runpy, sys, threading, traceback
T = os.environ['DM_TOOLS'] + '/gfx/tools'; sys.path.insert(0, T)
import concurrent.futures as cf
class Pool:
    def __init__(self, jobs=None, initializer=None, initargs=()): self.jobs, self.init, self.args = jobs or 4, initializer, initargs
    def __enter__(self): return self
    def __exit__(self, *a): return False
    def child(self, fn, items, w):
        with os.fdopen(w, 'wb') as f:
            try:
                if self.init: self.init(*self.args)
                seen = {}
                for i, it in items:
                    rel, uniq, pairs, extra = fn(it); new = {}
                    for k, v in uniq.items():   # v = (where, stage, control, code); the same key with other contents goes on to the parent, which stops there
                        h = hash((v[1], v[2], v[3]))
                        if seen.get(k) != h: seen[k] = h; new[k] = v
                    pickle.dump((i, (rel, new, pairs, extra)), f, 5); f.flush()
                pickle.dump(None, f)
            except BaseException as e: pickle.dump(('error', f'{e}' if isinstance(e, SystemExit) else traceback.format_exc()), f)
    def map(self, fn, items, chunksize=1):
        items = list(enumerate(items))
        if not items: return []
        n = min(self.jobs, len(items)); out, errs, keep, lock, kids = {}, [], {}, threading.Lock(), []
        sys.stdout.flush(); sys.stderr.flush()
        for j in range(n):
            r, w = os.pipe(); pid = os.fork()
            if not pid:
                os.close(r); self.child(fn, items[j::n], w); sys.stdout.flush(); os._exit(0)
            os.close(w); kids.append((pid, r))
        def read(r):
            with os.fdopen(r, 'rb') as f:
                while True:
                    try: m = pickle.load(f)
                    except EOFError: errs.append('a scanning process was stopped (out of memory?)'); return
                    if m is None: return
                    if m[0] == 'error': errs.append(m[1]); return
                    i, (rel, uniq, pairs, extra) = m
                    with lock:
                        out[i] = (rel, {k: (v[0], v[1], keep.setdefault(v[2], v[2]), keep.setdefault(v[3], v[3])) for k, v in uniq.items()}, pairs, extra)
                        print(f'progress: split: {len(out)}/{len(items)}', flush=True)
        ts = [threading.Thread(target=read, args=(r,)) for _, r in kids]
        for t in ts: t.start()
        for t in ts: t.join()
        for pid, _ in kids: os.waitpid(pid, 0)
        if errs: sys.exit(errs[0])
        return [out[i] for i, _ in items]
cf.ProcessPoolExecutor = Pool
sys.argv = [T + '/shader_split.py'] + sys.argv[1:]
runpy.run_path(sys.argv[0], run_name='__main__')
