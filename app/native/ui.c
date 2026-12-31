// The setup's drawing, on a canvas that Java shows as a bitmap. Look 0 is the in-game menu's Columbia style itself (nx2android overlay_columbia.h, drawn by code, with League Gothic); 1 and 2 are the Rapture looks (overlay_rapture.h).
// The canvas holds the strip with the three games' signs and, under it, the panel. Every place and size from Java is in thousandths of the panel's height, as in the menu. LOOK builds it on the computer: test/look.sh.
#ifndef LOOK
#include <android/bitmap.h>
#include <jni.h>
#endif
#include <math.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "pixel_font.h"
#pragma clang diagnostic ignored "-Wunused-function"
#define STBTT_STATIC
#define STB_TRUETYPE_IMPLEMENTATION
#include "../third_party/stb_truetype/stb_truetype.h"
#include "ui_font_gothic.h"
#include "ui_font_kaisei.h"
#include "ui_font_josefin.h"
typedef struct { uint8_t *px; uint32_t stride, x0, y0, w, h; } ov_canvas;
static void cv_blend(const ov_canvas *cv, int x, int y, const uint8_t c[4], float cov) {   // gfx_vk_present.c
    if (x < 0 || y < 0 || (uint32_t)x >= cv->w || (uint32_t)y >= cv->h || cov <= 0) return;
    uint8_t *p = cv->px + 4 * ((size_t)(cv->y0 + y) * cv->stride + cv->x0 + x); float a = c[3] / 255.0f * (cov > 1 ? 1 : cov);
    for (int k = 0; k < 3; k++) p[k] = (uint8_t)(c[k] * a + p[k] * (1 - a) + 0.5f);
}
static const struct { const unsigned char *d; float size, gap; } FONT[3] = {{UI_FONT_GOTHIC, 1, 0.085f}, {UI_FONT_KAISEI, 0.80f, 0.05f}, {UI_FONT_JOSEFIN, 0.80f, 0.06f}};   // size: the Rapture letters are wider, so smaller
static struct { stbtt_fontinfo f; float cap; } g_font[3]; static int g_look;
#define g_f g_font[g_look].f
#define g_cap g_font[g_look].cap
#define GAP FONT[g_look].gap
static void font(void) { int a, b, c, d = 1; if (g_cap) return; stbtt_InitFont(&g_f, FONT[g_look].d, 0); stbtt_GetCodepointBox(&g_f, 'H', &a, &b, &c, &d); g_cap = (float)d; }
static float bk_text_w(const char *s, float cap) {
    font(); float k = cap / g_cap, w = 0; int was = 0;
    while (*s) { int c = (int)pf_next(&s), adv, l; stbtt_GetCodepointHMetrics(&g_f, c, &adv, &l); if (was) w += k * stbtt_GetCodepointKernAdvance(&g_f, was, c); w += k * adv + cap * GAP; was = c; }
    return w;
}
static float bk_fit(const char *s, float cap, float room) { float w = bk_text_w(s, cap); return w > room && w > 0 ? cap * room / w : cap; }
static void bk_text(const ov_canvas *cv, float x, float cy, const char *s, float cap, const uint8_t c[4]) {
    font(); float base = roundf(cy + cap / 2), k = cap / g_cap; int was = 0;
    while (*s) {
        int g = (int)pf_next(&s), adv, l, w, h, ox, oy; stbtt_GetCodepointHMetrics(&g_f, g, &adv, &l); if (was) x += k * stbtt_GetCodepointKernAdvance(&g_f, was, g);
        float ix = floorf(x); unsigned char *b = stbtt_GetCodepointBitmapSubpixel(&g_f, k, k, x - ix, 0, g, &w, &h, &ox, &oy);
        if (b) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) if (b[j * w + i]) cv_blend(cv, (int)ix + ox + i, (int)base + oy + j, c, b[j * w + i] / 255.0f); stbtt_FreeBitmap(b, NULL); }
        x += k * adv + cap * GAP; was = g;
    }
}
#include "overlay_columbia.h"
#include "overlay_rapture.h"

static ov_canvas g_all, g_cv; static float U;
static const uint8_t GREEN[4] = {150, 162, 120, 255}, LIGHT[4] = {206, 214, 170, 150};
static const uint8_t *col(int i) { static const uint8_t *const c[] = {PM_INK, PM_SOFT, PM_CREAM, PM_RED, PM_BAND, GREEN, LIGHT}; return g_look ? RP_COL[g_look - 1][i] : c[i]; }
static float cap_(float cap) { return cap * U * FONT[g_look].size; }
static void ui_begin(int w, int h, float strip, int look) {   // strip: the part of the height above the panel
    if (g_all.w != (uint32_t)w || g_all.h != (uint32_t)h) { free(g_all.px); g_all = (ov_canvas){calloc((size_t)w * h, 4), (uint32_t)w, 0, 0, (uint32_t)w, (uint32_t)h}; }
    int top = (int)(h * strip); g_look = look; memset(g_all.px, 0, (size_t)w * h * 4); g_cv = g_all; g_cv.y0 = (uint32_t)top; g_cv.h = (uint32_t)(h - top); U = g_cv.h / 1000.0f;
    if (look) rp_panel(&g_cv, look); else pm_panel(&g_cv, 1);
}
static void ui_box(float x0, float y0, float x1, float y1, int sel, int fill, int red) { if (g_look) rp_box(&g_cv, g_look, U, x0 * U, y0 * U, x1 * U, y1 * U, sel, fill, red); else pm_box(&g_cv, x0 * U, y0 * U, x1 * U, y1 * U, sel, fill, red); }
static void ui_band(float x0, float y0, float x1, float y1) { if (g_look) rp_band(&g_cv, g_look, U, x0 * U, y0 * U, x1 * U, y1 * U); else pm_rect(&g_cv, x0 * U, y0 * U, x1 * U, y1 * U, PM_BAND); }
static void ui_title(float x0, float x1, float cy, const char *s, float cap) { if (g_look) rp_title(&g_cv, g_look, U, x0 * U, x1 * U, cy * U, s, cap_(cap)); else pm_mid(&g_cv, x0 * U, x1 * U, cy * U, s, cap_(cap), PM_INK); }
static void ui_mid(float x0, float x1, float cy, const char *s, float cap, int c) { pm_mid(&g_cv, x0 * U, x1 * U, cy * U, s, cap_(cap), col(c)); }
static void ui_text(float x, float cy, const char *s, float cap, float room, int c) { float q = room > 0 ? bk_fit(s, cap_(cap), room * U) : cap_(cap); pm_text(&g_cv, x * U, cy * U, s, q, col(c)); }
static void ui_arrow(float cx, float cy, float s, int dir, int c) { if (g_look) rp_arrow(&g_cv, g_look, cx * U, cy * U, s * U, dir, col(c)); else pm_arrow(&g_cv, cx * U, cy * U, s * U, dir, 0, col(c)); }
static void ui_star(float cx, float cy, float r, int c) { if (g_look) rp_mark(&g_cv, g_look, cx * U, cy * U, r * U, col(c)); else pm_star(&g_cv, cx * U, cy * U, r * U, col(c)); }
// a game's sign in the strip, in that game's own look and letters; places from the canvas's top left. on: its section is open; sel: the controller is on it
static void ui_sign(int look, float x0, float y0, float x1, float y1, const char *s, int on, int sel) {
    int was = g_look; ov_canvas cv = g_cv; g_cv = g_all; g_look = look; float a = x0 * U, b = y0 * U, c = x1 * U, d = y1 * U, cx = (a + c) / 2, cy = (b + d) / 2, hw = (c - a) / 2, hh = (d - b) / 2, gl = (sel ? 16 : on ? 9 : 0) * U;
    static const uint8_t lit[3][4] = {{255, 236, 190, 255}, {255, 206, 110, 255}, {130, 240, 210, 255}}; float dim = on || sel ? 1 : 0.62f;
    for (int y = (int)(b - gl) - 1; y <= (int)(d + gl) + 1; y++) for (int x = (int)(a - gl) - 1; x <= (int)(c + gl) + 1; x++) {
        if (x < 0 || y < 0 || (uint32_t)x >= g_all.w || (uint32_t)y >= g_all.h) continue;
        float px = x + 0.5f - cx, py = y + 0.5f - cy, e = look ? rp_shape(look, px, py, hw, hh) : pm_scallop(px, py, hw, hh, hh * 0.36f), v = -py / hh, n = pm_noise(x * 0.02f, y * 0.12f) - 0.5f, k[3]; uint8_t *q = g_all.px + 4 * ((size_t)y * g_all.stride + x);
        if (sel && fabsf(e - 6 * U) < 1.6f * U) { for (int i = 0; i < 3; i++) q[i] = lit[look][i]; q[3] = 255; continue; }
        if (e > 0.5f) { float g = gl > 0 ? (sel ? 0.75f : 0.45f) * expf(-e / (5 * U)) * pm_clamp((gl - e) / (2 * U)) : 0; if (g > 0) { for (int i = 0; i < 3; i++) q[i] = (uint8_t)(lit[look][i] * g); q[3] = (uint8_t)(255 * g); } continue; }
        static const float face[3][3] = {{232, 202, 152}, {17, 50, 44}, {24, 74, 70}}; float t = -e / U; memcpy(k, face[look], 12); for (int i = 0; i < 3; i++) k[i] += 16 * v + 12 * n;
        if (look == 0) { static const float red[3] = {150, 40, 26}, gold[3] = {240, 160, 92}; if (t < 7) { memcpy(k, red, 12); pm_mix(k, gold, 0.35f * pm_clamp(v)); } else if (t < 9) memcpy(k, gold, 12); }
        else if (look == 1) { if (t < 4.5f || (t > 7.5f && t < 9)) rp_metal(k, 0.60f + 0.3f * v + 0.3f * n, BR_BASE, BR_LIT, BR_DARK); }
        else { if (t < 8) { rp_metal(k, 0.50f + 0.28f * v + 0.4f * n, CU_BASE, CU_LIT, CU_DARK); pm_mix(k, RUST, 0.5f * rp_step(n, 0.0f, 0.3f)); } else if (t < 9.5f) memcpy(k, LIP, 12); float r = rp_dome((fabsf(px) - hw + hh * 0.62f) * (px < 0 ? -1 : 1), py, 5.5f * U); if (r >= 0) rp_metal(k, r, CU_BASE, CU_LIT, CU_DARK); }
        float al = pm_clamp(0.5f - e); for (int i = 0; i < 3; i++) { float z = k[i] * dim; q[i] = (uint8_t)((z < 0 ? 0 : z > 255 ? 255 : z) * al); } q[3] = (uint8_t)(255 * al);
    }
    static const uint8_t ink[3][2][4] = {{{58, 32, 27, 255}, {40, 22, 18, 255}}, {{246, 216, 146, 255}, {160, 136, 90, 255}}, {{240, 250, 236, 255}, {140, 172, 160, 255}}};
    pm_mid(&g_cv, a + hh * 1.1f, c - hh * 1.1f, cy, s, cap_(30), ink[look][!(on || sel)]); g_cv = cv; g_look = was;
}
// a progress bar: the look's button outline, filled up to f; phase (0 to 1) moves a light along the filled part, so that a slow step is seen to live
static void ui_bar(float x0, float y0, float x1, float y1, float f, float phase) {
    float a = x0 * U, b = y0 * U, c = x1 * U, d = y1 * U, cx = (a + c) / 2, cy = (b + d) / 2, hw = (c - a) / 2, hh = (d - b) / 2, in = 5 * U, end = a + in + (c - a - 2 * in) * pm_clamp(f), lx = a - 60 * U + (end - a + 120 * U) * phase; const uint8_t *ink = col(0), *fill = col(g_look ? 4 : 5), *li = col(6);
    for (int y = (int)b - 1; y <= (int)d + 1; y++) for (int x = (int)a - 1; x <= (int)c + 1; x++) {
        float s = g_look ? rp_shape(g_look, x + 0.5f - cx, y + 0.5f - cy, hw, hh) : pm_scallop(x + 0.5f - cx, y + 0.5f - cy, hw, hh, hh * 0.36f), t = fmaxf(1.5f, hh * 0.06f), ins = fminf(0.5f - s - in, end - x);
        cv_blend(&g_cv, x, y, ink, fminf(0.5f - s, s + t + 0.5f));
        if (ins > 0) { cv_blend(&g_cv, x, y, fill, ins); float q = 1 - fabsf(x + (y - cy) * 0.5f - lx) / (50 * U); if (q > 0) cv_blend(&g_cv, x, y, li, q * fminf(1, ins)); if (end - x < 3 * U && f < 1) cv_blend(&g_cv, x, y, ink, 0.8f); }
    }
}
#ifndef LOOK
#define J(r, n, ...) JNIEXPORT r JNICALL Java_org_nx2a_setup_Ui_##n(JNIEnv *e, jclass k, ##__VA_ARGS__)
#define STR(v, j) const char *v = (*e)->GetStringUTFChars(e, j, NULL)
#define END(v, j) (*e)->ReleaseStringUTFChars(e, j, v)
J(void, begin, jint w, jint h, jfloat strip, jint look) { ui_begin(w, h, strip, look); }
J(void, warm, jint w, jint h, jfloat strip, jint look) { ov_canvas c = {NULL, 0, 0, 0, (uint32_t)w, (uint32_t)(h - (int)(h * strip))}; rp_panel(&c, look); }   // makes a Rapture panel ahead, on any thread
J(void, sign, jint look, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jstring s, jboolean on, jboolean sel) { STR(v, s); ui_sign(look, x0, y0, x1, y1, v, on, sel); END(v, s); }
J(void, title, jfloat x0, jfloat x1, jfloat cy, jstring s, jfloat cap) { STR(v, s); ui_title(x0, x1, cy, v, cap); END(v, s); }
J(void, text, jfloat x, jfloat cy, jstring s, jfloat cap, jfloat room, jint c) { STR(v, s); ui_text(x, cy, v, cap, room, c); END(v, s); }
J(void, mid, jfloat x0, jfloat x1, jfloat cy, jstring s, jfloat cap, jint c) { STR(v, s); ui_mid(x0, x1, cy, v, cap, c); END(v, s); }
J(jfloat, width, jstring s, jfloat cap) { STR(v, s); float w = bk_text_w(v, cap * 4 * FONT[g_look].size) / 4; END(v, s); return w; }
J(void, box, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jboolean sel, jboolean fill, jboolean red) { ui_box(x0, y0, x1, y1, sel, fill, red); }
J(void, band, jfloat x0, jfloat y0, jfloat x1, jfloat y1) { ui_band(x0, y0, x1, y1); }
J(void, rect, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jint c) { pm_rect(&g_cv, x0 * U, y0 * U, x1 * U, y1 * U, col(c)); }
J(void, arrow, jfloat cx, jfloat cy, jfloat s, jint dir, jint c) { ui_arrow(cx, cy, s, dir, c); }
J(void, star, jfloat cx, jfloat cy, jfloat r, jint c) { ui_star(cx, cy, r, c); }
J(void, bar, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jfloat f, jfloat phase) { ui_bar(x0, y0, x1, y1, f, phase); }
J(void, blit, jobject bmp) {
    void *p; AndroidBitmapInfo i; if (AndroidBitmap_getInfo(e, bmp, &i) || i.width != g_all.w || i.height != g_all.h || AndroidBitmap_lockPixels(e, bmp, &p)) return;
    for (uint32_t y = 0; y < i.height; y++) memcpy((char *)p + (size_t)y * i.stride, g_all.px + (size_t)y * i.width * 4, (size_t)i.width * 4);
    AndroidBitmap_unlockPixels(e, bmp);
}
#else   // one page of a look as raw RGBA: look <0-2> <file>
#include <stdio.h>
int main(int n, char **v) {
    if (n < 3) return 1; int look = atoi(v[1]), w = 1420, h = 1048; float W; ui_begin(w, h, 0.095f, look); W = w / U; static const char *const N[] = {"BioShock", "BioShock 2", "BioShock Infinite"}; float sw = (W - 60) / 3;
    for (int i = 0; i < 3; i++) ui_sign((i + 1) % 3, 30 + i * sw + 8, 14, 30 + (i + 1) * sw - 8, 84, N[i], (i + 1) % 3 == look, 0);
    ui_title(206, W - 206, 134, "GAME FILES", 46); ui_mid(136, W - 136, 208, "A folder that holds ExeFS and RomFS, from your own copy.", 25, 0); float tw = (W - 236) / 4; static const char *const T[] = {"GAME FILES", "STORAGE", "EXTRAS", "INSTALL"};
    for (int i = 0; i < 4; i++) { float a = 118 + i * tw; if (!i) ui_box(a + 5, 263, a + tw - 5, 326, 0, 1, 0); ui_mid(a + 12, a + tw - 12, 294.5f, T[i], 26, i ? 1 : 0); }
    static const char *const R[][2] = {{"YOUR FILES ARE", "EXTRACTED FOLDERS"}, {"GAME FOLDER", "CHOOSE"}, {"LOSSLESS SCALING", "CHOOSE THE DLL"}}; float x1 = W - 118, za = 118 + (x1 - 118) * 0.5f, aw = 60;
    for (int i = 0; i < 3; i++) {
        float cy = 390 + 96 * i; int c = i == 0 ? 2 : i == 2 ? 1 : 0; if (!i) { ui_band(106, cy - 38, x1 + 4, cy + 38); ui_star(za - 24, cy, 14, 2); }
        ui_text(124, cy, R[i][0], 32, 540, c); ui_mid(za + 66, x1 - 72, cy, R[i][1], 32, c); if (i < 2) { ui_arrow(za + aw / 2, cy, 20, -1, c); ui_arrow(x1 - 6 - aw / 2, cy, 20, 1, c); } }
    ui_bar(130, 680, x1 - 12, 750, 0.6f, 0.5f); ui_box(130, 836, W / 2 - 12, 903, 0, 0, 0); ui_mid(150, W / 2 - 30, 869.5f, "BACK", 32, 0); ui_box(W / 2 + 12, 836, x1 - 12, 903, look != 0, 1, 0); ui_mid(W / 2 + 30, x1 - 30, 869.5f, "NEXT", 32, look ? 2 : 0);
    FILE *f = fopen(v[2], "wb"); if (!f) return 1; fwrite(g_all.px, 4, (size_t)w * h, f); return fclose(f);
}
#endif
