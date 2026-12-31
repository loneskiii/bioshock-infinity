package org.nx2a.setup;
import android.app.NativeActivity;
import java.io.File;

/** BioShock's engine (libdmhost1.so), in a process of its own. The engine keeps everything in the two folders Android names here, so this game gets its own inside the app's: the other games' files, settings and saves are never in reach. */
public class BioShock1 extends NativeActivity {
    String part() { return "bioshock1"; }
    private File own(File f) { if (f == null) return null; File d = new File(f, part()); d.mkdirs(); return d; }
    @Override public File getFilesDir() { return own(super.getFilesDir()); }
    @Override public File getExternalFilesDir(String type) { return own(super.getExternalFilesDir(type)); }
}
