package org.nx2a.setup;
import android.graphics.Bitmap;
/** The setup's drawing (native/ui.c). look: 0 Columbia, the in-game menu's; 1 BioShock; 2 BioShock 2. strip: the part of the canvas above the panel, for the games' signs. Places and sizes are thousandths of the panel's height. Colours: */
final class Ui {
    static { System.loadLibrary("setupui"); }
    static final int INK = 0, SOFT = 1, CREAM = 2, RED = 3, BAND = 4, GREEN = 5;
    static native void begin(int w, int h, float strip, int look);
    static native void warm(int w, int h, float strip, int look);
    static native void sign(int look, float x0, float y0, float x1, float y1, String s, boolean on, boolean sel);
    static native void title(float x0, float x1, float cy, String s, float cap);
    static native void band(float x0, float y0, float x1, float y1);
    static native void text(float x, float cy, String s, float cap, float room, int c);
    static native void mid(float x0, float x1, float cy, String s, float cap, int c);
    static native float width(String s, float cap);
    static native void box(float x0, float y0, float x1, float y1, boolean sel, boolean fill, boolean red);
    static native void rect(float x0, float y0, float x1, float y1, int c);
    static native void arrow(float cx, float cy, float s, int dir, int c);
    static native void star(float cx, float cy, float r, int c);
    static native void bar(float x0, float y0, float x1, float y1, float f, float phase);
    static native void blit(Bitmap b);
}
