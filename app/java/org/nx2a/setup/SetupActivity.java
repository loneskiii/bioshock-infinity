package org.nx2a.setup;
import android.app.*;
import android.app.NativeActivity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.opengl.*;
import android.os.*;
import android.os.storage.*;
import android.provider.Settings;
import android.view.*;
import org.json.JSONObject;
import java.io.*;
import java.util.*;

/** The setup: a section for each of the three games, each in its game's look. Each makes and starts its port: the player's own files, where the game goes, the setup with its progress, Play. Touch and controller. */
public class SetupActivity extends Activity {
    static final long[] ROMS = {@ROM1_BYTES@L, @ROM2_BYTES@L, @ROM_BYTES@L}; static final long WORK = 2_500_000_000L;   // the game files; what the setup needs for itself while it runs
    static final int FILES = 0, STORAGE = 1, EXTRAS = 2, INSTALL = 3; static final String[] TABS = {"Game files", "Storage", "Extras", "Install"};
    static final int BS1 = 0, BS2 = 1, INF = 2; static final String[] GAMES = {"BioShock", "BioShock 2", "BioShock Infinite"}, KEY = {"bs1.", "bs2.", ""}; static final int[] LOOK = {1, 2, 0};   // Infinite's choices keep the names they had before there were sections
    /** What each game is told by: a file or folder of its RomFS, its main program's build ID, the version the port is made for; and the setup's name for it */
    static final String[] MARK = {"shadercache.nx", "startupshadercache.nx", "XGame"}, BUILD = {"0201a62eae00999730fd53af2bf2533d", "2b903cfb3911a67d743fa802f45f1018", "d970fe74db19f121df5f7e47cce8d31a"}, VERSION = {"newest update", "newest update", "1.0.3"}, ID = {"bs1", "bs2", "infinite"};
    int sec = INF; long rom() { return ROMS[sec]; }
    int st() { return SetupService.sec == sec ? SetupService.state : SetupService.IDLE; }   // the setup, as this section sees it: one runs at a time
    boolean busy() { return SetupService.state == SetupService.RUNNING && SetupService.sec != sec; }
    /** A game's own part of the app's storage: Infinite's files stay where they were before there were others */
    static File part(File f, int sec) { return f == null || sec == INF ? f : new File(f, sec == BS1 ? "bioshock1" : "bioshock2"); }
    File files() { File f = part(getExternalFilesDir(null), sec); f.mkdirs(); return f; }
    interface Act { void go(int dir); }   // dir: -1 or 1 from the arrows, 0 a press
    static final class Row { String label, value, note; boolean arrows, info; Act act; Row(String l, String v, String n, boolean ar, Act a) { label = l; value = v; note = n; arrows = ar; act = a; info = a == null; } }

    SharedPreferences sp; Panel v; int tab, sel = 1; float scroll; List<Row> rows = new ArrayList<>(); final Handler h = new Handler(Looper.getMainLooper()); boolean confirmStop, resumed;
    File at; int pick; List<File> roots = new ArrayList<>(); String verdict = ""; String gpu = ""; final Bitmap[] back = new Bitmap[3]; int from = -1; long turned; String about = null;   // pick: what the browser looks for (0: closed)
    static final int GAME = 1, NSP = 2, UPDATE = 3, KEYS = 4, DLL = 5;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); sp = getSharedPreferences("setup", 0); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        gpu = renderer(); for (String k : KEY) if (!sp.contains(k + "turnip")) sp.edit().putBoolean(k + "turnip", gpu.contains("Adreno")).apply();
        sec = SetupService.state != SetupService.IDLE ? SetupService.sec : Math.max(0, Math.min(INF, sp.getInt("section", INF)));
        for (int i = 0; i < 3; i++) try (InputStream in = getAssets().open("back" + i + ".jpg")) { back[i] = BitmapFactory.decodeStream(in); } catch (IOException e) { }
        v = new Panel(this); setContentView(v); v.setFocusable(true); v.setFocusableInTouchMode(true); v.requestFocus(); hide();
        if (installed() || st() != SetupService.IDLE) { tab = INSTALL; sel = 99; } look();
    }
    void hide() { if (Build.VERSION.SDK_INT >= 30) { getWindow().setDecorFitsSystemWindows(false); WindowInsetsController c = getWindow().getInsetsController(); if (c != null) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); } } }
    @Override protected void onResume() { super.onResume(); resumed = true; look(); h.removeCallbacks(tick); h.post(tick); }
    @Override protected void onPause() { super.onPause(); resumed = false; }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hide(); }
    int was = -1; final Runnable tick = new Runnable() { public void run() {
        if (!resumed) return; int s = SetupService.state; if (s != was) { was = s; if (st() != SetupService.IDLE) { sel = 99; confirmStop = false; } if (s == SetupService.DONE) look(); v.invalidate(); }
        if (st() == SetupService.RUNNING && tab == INSTALL && pick == 0) v.invalidate(); h.postDelayed(this, s == SetupService.RUNNING ? 80 : 500); } };

    // ---- what is there ----
    String str(String k) { return sp.getString(KEY[sec] + k, ""); } boolean is(String k, boolean d) { return sp.getBoolean(KEY[sec] + k, d); }
    boolean nspMode() { return is("nsp", false); } boolean access() { return Environment.isExternalStorageManager(); }
    boolean copies() { return nspMode() || !is("inplace", false); }
    File sd() { for (File f : getExternalFilesDirs(null)) if (f != null && Environment.isExternalStorageRemovable(f) && Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(f))) return f; return null; }
    File target() { File s = sd(); return new File(is("sd", false) && s != null ? part(s, sec) : files(), "RomFS"); }
    JSONObject done() { try { String s = SetupService.read(new File(files(), "setup.json")); return s == null ? null : new JSONObject(s); } catch (Exception e) { return null; } }
    boolean installed() { JSONObject o = done(); return o != null && o.optInt("format") == 1 && new File(o.optString("romfs"), MARK[sec]).exists(); }
    static File child(File d, String n) { if (d == null) return null; File f = new File(d, n); if (f.exists()) return f; File[] l = d.listFiles((x, m) -> m.equalsIgnoreCase(n)); return l != null && l.length > 0 ? l[0] : null; }
    static boolean rom(File d) { return new File(d, MARK[INF]).isDirectory() || new File(d, MARK[BS1]).isFile(); }
    /** The ExeFS and RomFS of a chosen folder: the folder that holds both, or either of the two itself */
    static File[] game(File d) {
        File e = child(d, "ExeFS"), r = child(d, "RomFS"); if (e != null && r != null) return new File[]{e, r};
        if (rom(d)) { e = child(d.getParentFile(), "ExeFS"); return e != null ? new File[]{e, d} : null; }
        if (new File(d, "main").isFile() && new File(d, "sdk").isFile()) { r = child(d.getParentFile(), "RomFS"); return r != null ? new File[]{d, r} : null; }
        return null;
    }
    static String build(File exefs) { try (RandomAccessFile f = new RandomAccessFile(new File(exefs, "main"), "r")) { byte[] b = new byte[0x50]; f.readFully(b); if (b[0] != 'N' || b[1] != 'S') return ""; StringBuilder s = new StringBuilder(); for (int i = 0x40; i < 0x50; i++) s.append(String.format("%02x", b[i])); return s.toString(); } catch (IOException e) { return ""; } }
    void look() {   // what the chosen files are, in a word or two
        File[] g = str("game").isEmpty() ? null : game(new File(str("game")));
        String other = ""; if (g != null) for (int k = 0; k < 3; k++) if (k != sec && build(g[0]).equals(BUILD[k])) other = k == INF ? "That is Infinite" : "That is " + GAMES[k];
        if (!other.isEmpty()) { verdict = other; if (v != null) v.invalidate(); return; }
        verdict = str("game").isEmpty() ? "" : g == null ? "Not found" : !new File(g[1], MARK[sec]).exists() ? "Not " + GAMES[sec] : build(g[0]).equals(BUILD[sec]) ? "Ready, " + VERSION[sec] : "Another version"; if (v != null) v.invalidate();
    }
    boolean filesReady() { return access() && (nspMode() ? new File(str("nspf")).isFile() && new File(str("keys")).isFile() : verdict.startsWith("Ready")); }
    boolean onVolume(File f, File g) { StorageManager m = getSystemService(StorageManager.class); try { return Objects.equals(m.getStorageVolume(f).getUuid(), m.getStorageVolume(g).getUuid()); } catch (Exception e) { return false; } }
    static long there(File d) { long n = 0; File[] l = d.listFiles(); if (l != null) for (File f : l) n += f.isDirectory() ? there(f) : f.length(); return n; }
    static String gb(long n) { return String.format(Locale.US, "%.1f GB", n / 1e9); }
    long free(File f) { while (f != null && !f.exists()) f = f.getParentFile(); return f == null ? 0 : f.getUsableSpace(); }
    String spaceProblem() {
        File in = getExternalFilesDir(null), s = sd(); if (is("sd", false) && s == null) return "There is no SD card in this device. Choose internal storage.";
        long part = target().isDirectory() ? there(target()) : 0, rom = copies() ? Math.max(0, rom() - part) : 0; boolean toSd = is("sd", false);
        if (free(in) < WORK + (toSd ? 0 : rom)) return "Internal storage needs " + gb(WORK + (toSd ? 0 : rom)) + " free, and has " + gb(free(in)) + ".";
        if (toSd && free(s) < rom) return "The SD card needs " + gb(rom) + " free, and has " + gb(free(s)) + "."; return null;
    }
    static boolean cpu() { try (BufferedReader r = new BufferedReader(new FileReader("/proc/cpuinfo"))) { for (String s; (s = r.readLine()) != null; ) if (s.startsWith("Features")) return (" " + s + " ").contains(" asimdhp ") && s.contains("asimddp") && s.contains(" aes"); } catch (IOException e) { } return true; }
    static String renderer() {
        EGLDisplay d = EGL14.eglGetDisplay(0); int[] a = new int[2], n = new int[1]; EGL14.eglInitialize(d, a, 0, a, 1); EGLConfig[] c = new EGLConfig[1];
        EGL14.eglChooseConfig(d, new int[]{EGL14.EGL_RENDERABLE_TYPE, 4, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE}, 0, c, 0, 1, n, 0); if (n[0] == 0) return "";
        EGLContext x = EGL14.eglCreateContext(d, c[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0); EGLSurface s = EGL14.eglCreatePbufferSurface(d, c[0], new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        EGL14.eglMakeCurrent(d, s, s, x); String r = GLES20.glGetString(GLES20.GL_RENDERER); EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(d, s); EGL14.eglDestroyContext(d, x); return r == null ? "" : r;
    }
    void ask() { try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); } }

    // ---- the pages ----
    void put(String k, Object o) { k = KEY[sec] + k; SharedPreferences.Editor e = sp.edit(); if (o instanceof Boolean) e.putBoolean(k, (Boolean) o); else e.putString(k, (String) o); e.apply(); look(); }
    static String name(String p) { return p.isEmpty() ? "Choose" : new File(p).getName(); }
    void build() {
        rows = new ArrayList<>(); if (pick != 0) { browse(); return; }
        if (tab == FILES) {
            if (!access()) rows.add(new Row("File access", "Allow", "The app needs to read the game files you choose. Turn it on in the page that opens, then come back.", false, d -> ask()));
            rows.add(new Row("Your files are", nspMode() ? "NSP or XCI" : "Extracted folders", nspMode() ? (sec == INF ? "The game and its 1.0.3 update" : "The game and its update") + " as files dumped from your own console." : "A folder that holds ExeFS and RomFS, from your own copy of the game.", true, d -> put("nsp", !nspMode())));
            if (!nspMode()) {
                rows.add(new Row("Game folder", str("game").isEmpty() ? "Choose" : verdict, str("game").isEmpty() ? "Pick the folder that holds ExeFS and RomFS." : verdict.equals("Another version") ? "This app needs " + (sec == INF ? "update 1.0.3." : "the game with its newest update.") : str("game"), false, d -> open(GAME)));
            } else {
                rows.add(new Row("Game", name(str("nspf")), "The game's NSP or XCI file.", false, d -> open(NSP)));
                rows.add(new Row(sec == INF ? "Update 1.0.3" : "Update", str("upd").isEmpty() ? "Choose" : name(str("upd")), "The newest update's NSP file. Leave it out only if the game file already holds the update.", false, d -> open(UPDATE)));
                rows.add(new Row("Keys", name(str("keys")), "The prod.keys file from your own console. It opens the files, and is not kept.", false, d -> open(KEYS)));
            }
        } else if (tab == STORAGE) {
            File s = sd(); boolean toSd = is("sd", false);
            rows.add(new Row("Install to", toSd ? "SD card" : "Internal storage", s == null ? "There is no SD card in this device." : toSd ? "Leaves room on the phone. A fast card keeps loading short." : "The fastest loading.", true, d -> { if (s != null || toSd) put("sd", !toSd); }));
            if (!nspMode()) rows.add(new Row("Game files", copies() ? "Copy them" : "Play where they are", copies() ? "Copied into the app. You can delete your folder afterwards." : "No copy and no extra space. Do not move or delete your folder.", true, d -> put("inplace", copies())));
            long rom = copies() ? rom() : 0; rows.add(new Row("Internal storage", "Needs " + gb(WORK + (toSd ? 0 : rom)) + ", " + gb(free(getExternalFilesDir(null))) + " free", "The install needs " + gb(WORK + (toSd ? 0 : rom)) + " here. " + gb(WORK - 250_000_000L) + " of it comes back at the end.", false, null));
            if (s != null) rows.add(new Row("SD card", (toSd && rom > 0 ? "Needs " + gb(rom) + ", " : "") + gb(free(s)) + " free", toSd && rom > 0 ? "The game files need " + gb(rom) + " here." : "Nothing goes here with these choices.", false, null));
        } else if (tab == EXTRAS) {
            rows.add(new Row("Lossless Scaling", str("dll").isEmpty() ? "Choose the DLL" : name(str("dll")), "Optional: Lossless.dll from your own copy, for its frame generation. The built-in one works without it.", false, d -> { if (str("dll").isEmpty()) open(DLL); else put("dll", ""); }));
            boolean t = is("turnip", true); rows.add(new Row("Graphics driver", t ? "Turnip" : "The phone's own", (gpu.contains("Adreno") ? "Turnip is what the port is made with. This device: " : "Turnip needs a Snapdragon chip. This device: ") + (gpu.isEmpty() ? "unknown" : gpu), true, d -> put("turnip", !t)));
        } else {
            int s = st();
            if (s == SetupService.RUNNING || s == SetupService.FAILED) return;
            rows.add(new Row("Game files", filesReady() ? "Ready" : "Not chosen yet", filesReady() ? "" : "Choose them on the first page.", false, d -> go(FILES)));
            rows.add(new Row("Install to", !copies() ? "Where they are" : is("sd", false) ? "SD card" : "Internal storage", "Change it on the storage page.", false, d -> go(STORAGE)));
            rows.add(new Row("Lossless Scaling", str("dll").isEmpty() ? "Off" : "Your own copy", "Change it on the extras page.", false, d -> go(EXTRAS)));
            rows.add(new Row("This device", gpu.contains("Adreno") ? "Snapdragon" : "Not tested", gpu.contains("Adreno") ? gpu : "The port is only tested on Snapdragon chips. It may not run well here: " + gpu, false, null));
        }
    }
    /** To another game's section, on the page that suits it: d -1 or 1 from the controller, or the section itself */
    void section(int to, boolean keep) {
        to = (to + 3) % 3; if (to == sec) return; from = sec; turned = SystemClock.uptimeMillis(); sec = to; sp.edit().putInt("section", sec).apply(); pick = 0; confirmStop = false; h.removeCallbacksAndMessages("stop");
        go(installed() || st() != SetupService.IDLE ? INSTALL : FILES); if (keep) sel = -1; v.invalidate();
    }
    void go(int t) { tab = (t + 4) % 4; half = 1; sel = tab == INSTALL ? rowsOf(INSTALL) + 1 : 1; scroll = 0; about = null; look(); }
    int rowsOf(int t) { int k = tab; tab = t; build(); int n = rows.size(); tab = k; return n; }
    void open(int what) { if (!access()) { ask(); return; } pick = what; half = 1; at = null; sel = 0; scroll = 0; v.invalidate(); }
    boolean match(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT); if (f.isDirectory()) return pick == GAME && game(f) != null;
        return (pick == NSP || pick == UPDATE) && (n.endsWith(".nsp") || n.endsWith(".xci")) || pick == KEYS && n.endsWith(".keys") || pick == DLL && n.equals("lossless.dll");
    }
    void browse() {
        if (at == null) {
            for (StorageVolume s : getSystemService(StorageManager.class).getStorageVolumes()) { File d = s.getDirectory(); if (d != null && Environment.MEDIA_MOUNTED.equals(s.getState())) rows.add(new Row(s.isPrimary() ? "Internal storage" : s.isRemovable() ? "SD card: " + s.getDescription(this) : s.getDescription(this), "", d.getPath(), false, x -> into(d))); }
            return;
        }
        if (pick == GAME && game(at) != null) rows.add(new Row("Use this folder", "Game found", at.getPath(), false, x -> chosen(at)));
        File[] l = at.listFiles(); if (l == null) l = new File[0]; Arrays.sort(l, (a, b) -> a.isDirectory() != b.isDirectory() ? (a.isDirectory() ? -1 : 1) : a.getName().compareToIgnoreCase(b.getName()));
        for (File f : l) { if (f.getName().startsWith(".")) continue; boolean m = match(f); if (f.isDirectory()) rows.add(new Row(f.getName(), m ? "Game found" : "", at.getPath(), false, x -> { if (m) chosen(f); else into(f); })); else if (m) rows.add(new Row(f.getName(), gb(f.length()).equals("0.0 GB") ? "" : gb(f.length()), at.getPath(), false, x -> chosen(f))); }
        if (rows.isEmpty()) rows.add(new Row("Nothing here fits", "", at.getPath(), false, null));
    }
    void into(File d) { at = d; sel = 0; scroll = 0; v.invalidate(); }
    void chosen(File f) { put(new String[]{"", "game", "nspf", "upd", "keys", "dll"}[pick], f.getPath()); int p = pick; pick = 0; sel = 1; half = 1; scroll = 0; build(); for (int i = 0; i < rows.size(); i++) if (rows.get(i).act != null && (p == GAME && rows.get(i).label.equals("Game folder") || p == NSP && rows.get(i).label.startsWith("Update") || p == UPDATE && rows.get(i).label.equals("Keys"))) sel = i + 1; v.invalidate(); }
    void up() {
        if (pick == 0) { if (tab != FILES) go(tab - 1); else finish(); v.invalidate(); return; }
        if (at == null) { pick = 0; sel = 1; } else { boolean root = false; for (StorageVolume s : getSystemService(StorageManager.class).getStorageVolumes()) root |= at.equals(s.getDirectory()); at = root ? null : at.getParentFile(); sel = 0; } scroll = 0; v.invalidate();
    }

    // ---- the two buttons at the bottom ----
    String left() { if (pick != 0) return at == null ? "Cancel" : "Up"; if (tab == INSTALL) switch (st()) { case SetupService.RUNNING: return null; case SetupService.FAILED: return "Change choices"; } return tab == FILES ? "Exit" : "Back"; }
    String right() {
        if (pick != 0) return at == null ? null : "Cancel"; if (tab != INSTALL) return "Next";
        switch (st()) { case SetupService.RUNNING: return confirmStop ? "Press again to stop" : "Stop"; case SetupService.FAILED: return "Try again"; } return installed() ? "Play" : "Install";
    }
    boolean canInstallAgain() { return tab == INSTALL && pick == 0 && installed() && st() != SetupService.RUNNING && st() != SetupService.FAILED; }
    void press(boolean r) {
        if (pick != 0) { if (r && at != null) { pick = 0; sel = 1; scroll = 0; } else up(); return; }
        if (tab != INSTALL) { if (r) go(tab + 1); else up(); return; }
        int s = st();
        if (s == SetupService.RUNNING) { if (!r) return; if (confirmStop) SetupService.cancel(); else { confirmStop = true; h.postDelayed(() -> { confirmStop = false; v.invalidate(); }, "stop", 4000); } return; }
        if (s == SetupService.FAILED) { SetupService.state = SetupService.IDLE; if (r) start(); else go(FILES); return; }
        if (!r) { up(); return; } if (installed()) play(); else start();
    }
    void play() { startActivity(new Intent().setClassName(this, sec == BS1 ? "org.nx2a.setup.BioShock1" : sec == BS2 ? "org.nx2a.setup.BioShock2" : "android.app.NativeActivity")); finish(); }
    void start() {
        about = null; if (busy()) { about = GAMES[SetupService.sec] + " is being installed. Wait until it is done."; return; }
        if (!cpu()) { about = "This phone's processor is too old for the port."; return; }
        if (!access()) { about = "Allow file access first, on the first page."; return; } look(); if (!filesReady()) { about = "Choose your game files first, on the first page."; return; }
        about = spaceProblem(); if (about != null) return;
        ArrayList<String> a = new ArrayList<>(); File in = new File(files(), "RomFS"), s = part(sd(), sec); Collections.addAll(a, "--game", ID[sec]);
        if (nspMode()) { Collections.addAll(a, "--nsp", str("nspf"), "--keys", str("keys")); if (!str("upd").isEmpty()) Collections.addAll(a, "--update", str("upd")); }
        else { File[] g = game(new File(str("game"))); Collections.addAll(a, "--exefs", g[0].getPath(), "--romfs", g[1].getPath()); }
        if (copies()) Collections.addAll(a, "--copy-to", target().getPath());
        if (!str("dll").isEmpty() && new File(str("dll")).isFile()) Collections.addAll(a, "--lossless", str("dll"));
        Collections.addAll(a, "--turnip", is("turnip", true) ? "1" : "0", "--own", in.getPath() + (s == null ? "" : ":" + s.getPath() + "/RomFS"));
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        startForegroundService(new Intent(this, SetupService.class).putStringArrayListExtra("args", a).putExtra("sec", sec).putExtra("out", files().getPath())); sel = 0;
    }

    // ---- drawing and input. sel: -1 the games' signs, 0 the tabs, 1.. the rows, rows + 1 the bottom (half: which button); in the browser the rows start at 0 ----
    int half = 1; static final float RH = 96, X0 = 118, TOP = 342; static final int SHOWN = 5;
    int first() { return pick != 0 ? 0 : 1; } int last() { return rows.size() + first(); }
    static String up(String s) { return s.toUpperCase(Locale.ROOT); }
    static String clock(long ms) { long s = Math.max(0, ms / 1000); return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60); }
    static String ascii(String s) { StringBuilder b = new StringBuilder(); s.codePoints().forEach(c -> b.appendCodePoint(c >= 32 && c < 0x250 ? c : '?')); return b.toString(); }

    final class Panel extends View {
        Bitmap bmp; float W, H; int px, py; static final float STRIP = 0.095f; float ds, dx, dy; boolean drag; final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); final Rect src = new Rect(), dst = new Rect(); long hat;
        Panel(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { if (w < h) return; int ph = Math.min(Math.round(h * 0.985f), 1440), pw = Math.min(Math.round(ph * (1 - STRIP) * 1.50f), Math.round(w * 0.97f)); bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888); H = ph - (int) (ph * STRIP); W = pw * 1000f / H; px = (w - pw) / 2; py = (h - ph) / 2; new Thread(() -> { for (int k = 1; k <= 2; k++) Ui.warm(pw, ph, STRIP, k); }, "panels").start(); }
        void backdrop(Canvas c, int k, int alpha) { Bitmap b = back[k]; if (b == null) return; float r = 1.2f * Math.max(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());   // 20% closer than filling the screen
            int w = Math.round(b.getWidth() * r), ht = Math.round(b.getHeight() * r); dst.set((getWidth() - w) / 2, (getHeight() - ht) / 2, (getWidth() + w) / 2, (getHeight() + ht) / 2); p.setAlpha(alpha); c.drawBitmap(b, null, dst, p); p.setAlpha(255); }
        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xff101418); if (bmp == null) return;
            float t = from < 0 ? 1 : Math.min(1, (SystemClock.uptimeMillis() - turned) / 260f); if (t < 1) { backdrop(c, from, 255); postInvalidateOnAnimation(); } backdrop(c, sec, Math.round(255 * t));   // the pictures fade into each other
            SetupActivity.this.build(); Ui.begin(bmp.getWidth(), bmp.getHeight(), STRIP, LOOK[sec]); if (pick == 0) signs(); paint(); Ui.blit(bmp); c.drawBitmap(bmp, px, py, null);
        }
        float signW() { return (W - 90) / 3; }
        void signs() { float w = signW(); for (int k = 0; k < 3; k++) Ui.sign(LOOK[k], 45 + k * w + 8, 16, 45 + (k + 1) * w - 8, 86, GAMES[k], k == sec, k == sec && sel == -1); }
        void title(String t, String note) {
            Ui.title(206, W - 206, 134, up(t), 46); float room = W - 250; if (sec == INF || Ui.width(note, 25) <= room) { Ui.mid(136, W - 136, 208, note, 25, Ui.INK); return; }
            int m = note.length() / 2, a = note.lastIndexOf(' ', m), b = note.indexOf(' ', m), at = a < 0 ? b : b < 0 || m - a <= b - m ? a : b; if (at < 0) at = note.length();   // the Rapture letters are wider: two lines
            Ui.mid(125, W - 125, 199, note.substring(0, at), 24, Ui.INK); Ui.mid(125, W - 125, 233, note.substring(at).trim(), 24, Ui.INK);
        }
        void button(float a, float b, String s, boolean on, boolean fill, boolean red) { if (s == null) return; Ui.box(a, 836, b, 903, on, fill, red); Ui.mid(a + 24, b - 24, 869.5f, up(s), 32, on || red ? Ui.CREAM : Ui.INK); }
        void paint() {
            int st = st(); boolean run = tab == INSTALL && pick == 0 && (st == SetupService.RUNNING || st == SetupService.FAILED); if (sel != -1 || pick != 0) sel = Math.max(run ? rows.size() + 1 : 0, Math.min(sel, last())); Row r = sel >= first() && sel < last() ? rows.get(sel - first()) : null;
            String note = about != null ? about : r != null && r.note != null && !r.note.isEmpty() ? r.note : tab == FILES ? "This app has no game files. It makes the game from your own copy." : tab == STORAGE ? "Where the game is kept on your phone" : tab == EXTRAS ? "All of these are optional" : run ? (st == SetupService.FAILED ? "The setup did not finish" : "You can leave the app, it goes on in the background") : installed() ? "The game is installed. Have fun in " + (sec == INF ? "Columbia!" : "Rapture!") : "Check your choices, then start";
            if (pick != 0) title(new String[]{"", "Choose the game folder", "Choose the game file", "Choose the update", "Choose your keys file", "Choose Lossless.dll"}[pick], ascii(at == null ? "Where are the files?" : at.getPath()));
            else title(tab == INSTALL ? (st == SetupService.RUNNING ? "Installing" : installed() && st != SetupService.FAILED ? "Ready to play" : "Install") : TABS[tab], ascii(note));
            float x1 = W - 118; int shown = pick != 0 ? SHOWN + 1 : SHOWN; float top = pick != 0 ? TOP - RH : TOP;
            if (pick == 0 && !run) { float tw = (x1 - X0) / 4; for (int k = 0; k < 4; k++) { float a = X0 + k * tw; if (k == tab) Ui.box(a + 5, 263, a + tw - 5, 326, sel == 0, true, false); Ui.mid(a + 12, a + tw - 12, 294.5f, up(TABS[k]), 26, k == tab ? (sel == 0 ? Ui.CREAM : Ui.INK) : Ui.SOFT); } }
            if (run) progress(x1); else {
                int i0 = sel - first(); if (!drag && sel >= first() && sel < last()) { if (i0 < scroll) scroll = i0; if (i0 > scroll + shown - 1) scroll = i0 - shown + 1; } scroll = Math.max(0, Math.min(scroll, rows.size() - shown)); int s0 = Math.round(scroll);
                for (int i = s0; i < rows.size() && i < s0 + shown; i++) row(rows.get(i), top + (i - s0) * RH + RH / 2, x1, i == i0);
                if (rows.size() > shown) { float hh = shown * RH, th = Math.max(50, hh * shown / rows.size()), y = top + (hh - th) * s0 / (rows.size() - shown), x = W - 96; Ui.rect(x - 1, top, x + 1, top + hh, Ui.SOFT); Ui.rect(x - 5, y, x + 5, y + th, Ui.INK); }
            }
            boolean bot = sel == last(); float m = W / 2; if (left() == null) half = 1; if (right() == null) half = 0;
            if (left() == null || right() == null) button(m - 300, m + 300, left() == null ? right() : left(), bot, right() == null, confirmStop); else if (canInstallAgain()) { float w = (x1 - X0) / 3; button(X0 + 12, X0 + w - 8, left(), bot && half == 0, false, false); button(X0 + w + 8, X0 + 2 * w - 8, "Install again", bot && half == 2, false, false); button(X0 + 2 * w + 8, x1 - 12, "Play", bot && half == 1, true, false); }
            else { button(X0 + 12, m - 12, left(), bot && half == 0, right() == null, false); button(m + 12, x1 - 12, right(), bot && half == 1, true, false); }
        }
        void row(Row r, float cy, float x1, boolean on) {
            int ink = on ? Ui.CREAM : Ui.INK; float w = x1 - X0, za = X0 + w * (pick != 0 ? 0.74f : 0.50f), zb = x1 - 6, aw = RH * 0.62f; if (on) Ui.band(X0 - 12, cy - RH * 0.40f, x1 + 4, cy + RH * 0.40f);
            Ui.text(X0 + 6, cy, ascii(pick != 0 ? r.label : up(r.label)), 32, (r.value.isEmpty() ? x1 : za) - X0 - 6 - RH * 0.55f, r.info && !on ? Ui.SOFT : ink); if (on && !r.value.isEmpty()) Ui.star(za - RH * 0.25f, cy, RH * 0.15f, Ui.CREAM); if (r.value.isEmpty()) return;
            if (r.arrows) { Ui.arrow(za + aw / 2, cy, RH * 0.21f, -1, ink); Ui.arrow(zb - aw / 2, cy, RH * 0.21f, 1, ink); }
            Ui.mid(r.arrows ? za + aw * 1.1f : za, r.arrows ? zb - aw * 1.1f : zb, cy, ascii(up(r.value)), pick != 0 ? 24 : 32, r.info && !on ? Ui.SOFT : ink);
        }
        void progress(float x1) {
            float a = X0 + 12, b = x1 - 12;
            if (st() == SetupService.FAILED) { float y = 330; for (String l : wrap(ascii(SetupService.error), 34, b - a)) { Ui.mid(a, b, y, l, 34, Ui.INK); y += 62; if (y > 780) break; } return; }
            float phase = (SystemClock.uptimeMillis() % 1800) / 1800f, all = SetupService.all; long d = SetupService.done, t = SetupService.total, el = SystemClock.elapsedRealtime() - SetupService.started;
            Ui.text(a, 300, "WHOLE INSTALL", 32, 0, Ui.INK); String s = (int) (all * 100) + "%"; Ui.text(b - Ui.width(s, 32), 300, s, 32, 0, Ui.INK); Ui.bar(a, 332, b, 402, all, phase);
            Ui.text(a, 500, up(SetupService.name), 32, (b - a) * 0.66f, Ui.INK); s = "STEP " + SetupService.step + " OF " + SetupService.steps; Ui.text(b - Ui.width(s, 32), 500, s, 32, 0, Ui.INK); Ui.bar(a, 532, b, 602, t > 0 ? d / (float) t : 0, phase);
            boolean by = "bytes".equals(SetupService.unit); s = t <= 0 ? "Working" : by ? gb(d) + " of " + gb(t) : t == 100 ? d + "%" : String.format(Locale.US, "%,d of %,d %s", d, t, SetupService.unit); Ui.mid(a, b, 642, s, 28, Ui.INK);
            Ui.mid(a, b, 740, "Time so far " + clock(el) + (SetupService.left >= 0 ? "     About " + Math.max(1, Math.round(SetupService.left / 60f)) + " min left" : !by && !copies() && all > 0.12f && el > 60000 ? "     About " + Math.max(1, Math.round(el * (1 - all) / all / 60000)) + " min left" : ""), 28, Ui.SOFT);
        }
        List<String> wrap(String s, float cap, float room) { List<String> o = new ArrayList<>(); String l = ""; for (String w : s.split(" ")) { if (!l.isEmpty() && Ui.width(l + " " + w, cap) > room) { o.add(l); l = w; } else l = l.isEmpty() ? w : l + " " + w; } o.add(l); return o; }

        void tap(float x, float y) {
            about = null; if (y < 0) { float sx = (x - 45) / signW(); if (pick == 0 && sx >= 0 && sx < 3) section((int) sx, false); invalidate(); return; } int st = st(); boolean run = tab == INSTALL && pick == 0 && (st == SetupService.RUNNING || st == SetupService.FAILED); float x1 = W - 118;
            if (y > 825 && y < 915) { if (left() == null) press(true); else if (right() == null) press(false); else if (canInstallAgain()) { float w = (x1 - X0) / 3; if (x < X0 + w) press(false); else if (x < X0 + 2 * w) start(); else press(true); } else if (x < W / 2) press(false); else if (right() != null) press(true); invalidate(); return; }
            if (run) return; if (pick == 0 && y > 255 && y < 335) { int k = (int) ((x - X0) / ((x1 - X0) / 4)); if (k >= 0 && k < 4) go(k); invalidate(); return; }
            float top = pick != 0 ? TOP - RH : TOP; int i = (int) Math.floor((y - top) / RH) + Math.round(scroll); if (y < top || y > top + (pick != 0 ? SHOWN + 1 : SHOWN) * RH || i < 0 || i >= rows.size()) return;
            Row r = rows.get(i); sel = i + first(); if (r.act != null) { if (r.arrows) { if (x > X0 + (x1 - X0) * 0.5f) r.act.go(x < (X0 + (x1 - X0) * 0.75f) ? -1 : 1); } else r.act.go(0); } invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (bmp == null) return true; float k = 1000f / H, x = (e.getX() - px) * k, y = (e.getY() - py - (bmp.getHeight() - H)) * k;
            switch (e.getActionMasked()) { case MotionEvent.ACTION_DOWN: dx = x; dy = y; ds = scroll; drag = false; break; case MotionEvent.ACTION_MOVE: if (Math.abs(y - dy) > 30 && rows.size() > SHOWN) drag = true; if (drag) { scroll = ds + (dy - y) / RH; invalidate(); } break; case MotionEvent.ACTION_UP: if (!drag) tap(x, y); else { int s = Math.round(scroll); sel = Math.max(s + first(), Math.min(sel, s + first() + SHOWN - 1)); drag = false; } break; }
            return true;
        }
        void move(int d) { about = null; int s = st(); boolean run = tab == INSTALL && pick == 0 && (s == SetupService.RUNNING || s == SetupService.FAILED); sel = run ? (d < 0 ? -1 : last()) : Math.max(pick == 0 ? -1 : 0, Math.min(last(), sel + d)); invalidate(); }
        void side(int d) {
            if (sel == -1 && pick == 0) { section(sec + d, true); return; }
            if (sel == last()) { if (canInstallAgain()) { int[] o = {0, 2, 1}; int i = half == 0 ? 0 : half == 2 ? 1 : 2; half = o[Math.max(0, Math.min(2, i + d))]; } else if (left() != null && right() != null) half = d < 0 ? 0 : 1; }
            else if (pick == 0 && sel == 0) { go(tab + d); sel = 0; } else if (sel >= first() && rows.get(sel - first()).arrows) rows.get(sel - first()).act.go(d); invalidate();
        }
        void ok() {
            if (sel == -1 && pick == 0) { move(1); return; }
            if (sel == last()) { if (half == 2 && canInstallAgain()) start(); else press(left() == null || half != 0); } else if (sel >= first()) { Row r = rows.get(sel - first()); if (r.act != null) r.act.go(1); } else sel = 1; invalidate();
        }
        @Override public boolean onKeyDown(int k, KeyEvent e) {
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_UP: move(-1); return true; case KeyEvent.KEYCODE_DPAD_DOWN: move(1); return true; case KeyEvent.KEYCODE_DPAD_LEFT: side(-1); return true; case KeyEvent.KEYCODE_DPAD_RIGHT: side(1); return true;
                case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_SPACE: if (e.getRepeatCount() == 0) ok(); return true;
                case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_ESCAPE: if (e.getRepeatCount() == 0) { if (tab == INSTALL && pick == 0 && st() == SetupService.RUNNING) moveTaskToBack(true); else if (tab == INSTALL && pick == 0 && st() == SetupService.FAILED) press(false); else if (tab == INSTALL && pick == 0 && installed()) finish(); else up(); } invalidate(); return true;
                case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_BUTTON_R1: if (pick == 0 && st() != SetupService.RUNNING) go(tab + (k == KeyEvent.KEYCODE_BUTTON_L1 ? -1 : 1)); invalidate(); return true;
                case KeyEvent.KEYCODE_BUTTON_L2: case KeyEvent.KEYCODE_BUTTON_R2: if (e.getRepeatCount() == 0) trigger(k == KeyEvent.KEYCODE_BUTTON_L2 ? -1 : 1); return true;
            }
            return super.onKeyDown(k, e);
        }
        @Override public boolean onGenericMotionEvent(MotionEvent e) {   // the hat and the left stick, with a repeat while held
            if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) return super.onGenericMotionEvent(e);
            float lt = Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)), rt = Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)); int tr = lt > 0.6f ? -1 : rt > 0.6f ? 1 : 0; if (tr != trig) { trig = tr; if (tr != 0) trigger(tr); }
            float x = e.getAxisValue(MotionEvent.AXIS_HAT_X), y = e.getAxisValue(MotionEvent.AXIS_HAT_Y); if (Math.abs(x) + Math.abs(y) < 0.5f) { x = e.getAxisValue(MotionEvent.AXIS_X); y = e.getAxisValue(MotionEvent.AXIS_Y); }
            int d = Math.max(Math.abs(x), Math.abs(y)) < 0.6f ? 0 : Math.abs(x) > Math.abs(y) ? (x < 0 ? 1 : 2) : y < 0 ? 3 : 4; if (d != held) { held = d; h.removeCallbacks(rep); if (d != 0) { step(d); h.postDelayed(rep, 420); } } return true;
        }
        int trig; long lastTrig; void trigger(int d) { long t = SystemClock.uptimeMillis(); if (pick != 0 || t - lastTrig < 200) return; lastTrig = t; section(sec + d, false); }   // L2 and R2, which a pad sends as keys, as axes, or as both
        int held; final Runnable rep = new Runnable() { public void run() { if (held == 0 || !resumed) return; step(held); h.postDelayed(this, 130); } };
        void step(int d) { if (d == 1) side(-1); else if (d == 2) side(1); else move(d == 3 ? -1 : 1); }
    }
}
