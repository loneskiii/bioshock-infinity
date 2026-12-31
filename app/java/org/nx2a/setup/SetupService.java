package org.nx2a.setup;
import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.lang.Process;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Runs the setup (Python in a process of its own) as a foreground service, so it goes on with the app in the background or the screen off. */
public class SetupService extends Service {
    static final int IDLE = 0, RUNNING = 1, DONE = 2, FAILED = 3;
    static volatile int state, step, steps, sec = SetupActivity.INF; static volatile long done, total, started, ended, left; static volatile float all; static volatile String name = "", error = "", unit = "";
    private static volatile Process proc; private static volatile boolean cancelled;
    private PowerManager.WakeLock wake; private long noted;

    static void cancel() { cancelled = true; Process p = proc; if (p != null) p.destroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent in, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("setup", "Setup progress", NotificationManager.IMPORTANCE_LOW));
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(1, note());
        if (in == null) { stop(); return START_NOT_STICKY; }
        if (state == RUNNING) return START_NOT_STICKY;
        sec = in.getIntExtra("sec", SetupActivity.INF); state = RUNNING; step = 0; steps = 1; done = total = 0; left = -1; all = 0; name = "Preparing"; unit = ""; error = ""; cancelled = false; started = SystemClock.elapsedRealtime();
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nx2a:setup"); wake.acquire(4 * 3600_000L);
        final ArrayList<String> args = in.getStringArrayListExtra("args"); final String out = in.getStringExtra("out");
        new Thread(() -> { try { run(args, out); } catch (Exception e) { fail("The setup could not run: " + e); } finally { ended = SystemClock.elapsedRealtime(); stop(); } }, "setup").start();
        return START_NOT_STICKY;
    }
    private void stop() { if (wake != null && wake.isHeld()) wake.release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
    private static void fail(String s) { error = cancelled ? "The setup was stopped. Nothing is lost: start it again when you like." : s; state = FAILED; }

    private Notification note() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "setup").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(SetupActivity.GAMES[sec] + ": " + Math.round(all * 100) + "%")
            .setContentText(name).setProgress(1000, Math.round(all * 1000), false).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).build();
    }

    private void run(ArrayList<String> args, String out) throws Exception {
        File base = getDir("setup", MODE_PRIVATE), home = new File(base, "pyhome"), stamp = new File(base, "stamp"); String want = getPackageManager().getPackageInfo(getPackageName(), 0).lastUpdateTime + "";
        if (!stamp.exists() || !want.equals(read(stamp))) { rm(home); unzip(home); try (FileWriter w = new FileWriter(stamp)) { w.write(want); } }
        String lib = getApplicationInfo().nativeLibraryDir; ArrayList<String> cmd = new ArrayList<>(Arrays.asList(lib + "/libpyrun.so", home + "/setup_main.py",
            "--out", out, "--work", base + "/work", "--xlate", lib + "/libxlate.so", "--nx", lib + "/libnxextract.so")); cmd.addAll(args);
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(base).redirectErrorStream(true); Map<String, String> env = pb.environment();
        env.put("LD_LIBRARY_PATH", lib); env.put("PYTHONHOME", home.getPath()); env.put("LIBCAPSTONE_PATH", lib); env.put("HOME", base.getPath());
        Process p = proc = pb.start(); boolean ok = false; String err = null; ArrayDeque<String> other = new ArrayDeque<>();   // its stdin stays open: when this app dies it closes, and the setup ends too
        if (cancelled) p.destroy();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            for (String s; (s = r.readLine()) != null; ) {
                if (!s.startsWith("{")) { other.add(s); if (other.size() > 6) other.remove(); continue; }
                JSONObject o = new JSONObject(s);
                if (o.has("error")) err = o.getString("error"); else if (o.has("ok")) ok = true;
                else { steps = o.getInt("of"); done = o.getLong("done"); total = o.getLong("total"); unit = o.optString("unit"); left = o.optLong("left", -1); name = o.getString("name"); step = o.getInt("step"); all = Math.max(all, o.getInt("all") / 1000f);
                    long t = SystemClock.elapsedRealtime(); if (t - noted > 1000) { noted = t; getSystemService(NotificationManager.class).notify(1, note()); } }
            }
        }
        int rc = p.waitFor(); proc = null;
        if (ok) { all = 1; state = DONE; } else fail(err != null ? err : "The setup stopped early (code " + rc + "). " + String.join(" ", other));
    }
    private void unzip(File to) throws IOException {
        String root = to.getCanonicalPath() + "/"; byte[] b = new byte[1 << 16];
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(getAssets().open("pyhome.zip"), 1 << 16))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                File f = new File(to, e.getName()); if (!(f.getCanonicalPath() + "/").startsWith(root)) throw new IOException("bad entry"); if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs(); try (OutputStream o = new FileOutputStream(f)) { for (int n; (n = z.read(b)) > 0; ) o.write(b, 0, n); }
            }
        }
    }
    static String read(File f) { try (BufferedReader r = new BufferedReader(new FileReader(f))) { return r.readLine(); } catch (IOException e) { return null; } }
    static void rm(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) rm(x); f.delete(); }
}
