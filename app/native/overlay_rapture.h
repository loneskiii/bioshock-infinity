// The two Rapture looks of the setup, drawn by code like overlay_columbia.h (whose helpers they use), nothing of the games' in them:
// 1, BioShock: a brass Art Deco frame with stepped corners round dark green lacquer, a sunburst fan at the top and the bottom, gold letters.
// 2, BioShock 2: a riveted frame of sea-worn copper round wet glass, light through water, a station sign's title with speed lines.
// Places are thousandths of the panel's height, as there. Included by ui.c.
static const uint8_t RP_COL[2][7][4] = {   // ink, soft, letters on the chosen, red, the chosen, a filled box, the light on a bar
    {{236, 208, 142, 255}, {170, 144, 94, 255}, {30, 20, 8, 255}, {150, 38, 26, 255}, {214, 166, 82, 255}, {34, 72, 60, 255}, {255, 240, 190, 150}},
    {{226, 240, 226, 255}, {134, 178, 164, 255}, {6, 30, 30, 255}, {158, 52, 30, 255}, {104, 208, 182, 255}, {22, 92, 88, 255}, {220, 255, 240, 150}}};
static float rp_step(float v, float a, float b) { v = pm_clamp((v - a) / (b - a)); return v * v * (3 - 2 * v); }
static float rp_round(float x, float y, float hw, float hh, float r) { return pm_box_sd(x, y, hw - r, hh - r) - r; }
static float rp_deco(float x, float y, float hw, float hh, float s) {   // a box whose corners go in by two steps
    return fminf(pm_box_sd(x, y, hw, hh - 2 * s), fminf(pm_box_sd(x, y, hw - s, hh - s), pm_box_sd(x, y, hw - 2 * s, hh))); }
static void rp_metal(float c[3], float v, const float base[3], const float lit[3], const float dark[3]) { memcpy(c, base, 12); if (v > 0.5f) pm_mix(c, lit, (v - 0.5f) * 1.7f); else pm_mix(c, dark, (0.5f - v) * 1.9f); }
static float rp_dome(float x, float y, float r) {   // a rivet's light at (x, y) from its middle, below 0: outside
    float q = hypotf(x, y) / r; if (q > 1) return -1; float z = sqrtf(1 - q * q); return pm_clamp(0.18f + 0.75f * fmaxf(0, (-x - 1.2f * y) / r * 0.55f + z * 0.62f) + (hypotf(x + r * 0.34f, y + r * 0.40f) < r * 0.20f ? 0.3f : 0)); }

static const float BR_BASE[3] = {166, 122, 58}, BR_LIT[3] = {255, 226, 150}, BR_DARK[3] = {38, 24, 10}, VERD[3] = {64, 104, 84};
static int rp_fan(float x, float y, float R, float c[3]) {   // a deco fan that opens downwards from (0, 0); 1: this place is the fan's
    float r = hypotf(x, y), a = atan2f(x, y), lobes = 7, k = (a / 1.18f + 1) / 2 * lobes; if (y < 0 || fabsf(a) > 1.18f || r > R * 1.06f) return 0;
    float f = k - floorf(k), tip = R * (0.90f + 0.10f * sqrtf(fmaxf(0, 1 - (2 * f - 1) * (2 * f - 1)))); if (r > tip + 3) return 0;
    float gap = fminf(f, 1 - f) * r * 2.36f / lobes; rp_metal(c, r > tip - 3 || r < R * 0.24f ? 0.10f : 0.34f + 0.5f * (1 - f) + 0.12f * r / R, BR_BASE, BR_LIT, BR_DARK); if (r > R * 0.24f && gap < 2.4f) memcpy(c, BR_DARK, 12); if (r < R * 0.20f) rp_metal(c, 0.75f - r / R, BR_BASE, BR_LIT, BR_DARK); return 1;
}
static float rp_pixel1(float X, float Y, float W, float c[3]) {   // BioShock's panel; gives how much of the place it covers
    float x = X - W / 2, y = Y - 500, hw = W / 2 - 2, hh = 498, s = rp_deco(x, y, hw, hh, 24), d = -s, cover = pm_clamp(0.5f + d), n = pm_noise(X * 0.011f, Y * 0.013f), m = pm_noise(X * 0.4f, Y * 0.4f), wear = pm_noise(X * 0.03f + 40, Y * 0.03f), up = fabsf(y) / hh > fabsf(x) / hw ? (y < 0 ? 1 : -1) : (x < 0 ? 0.6f : -0.6f);
    if (cover <= 0) return 0;
    int brass = d < 22 || (d > 29 && d < 35) || (d > 42 && d < 44.5f);
    if (brass) {
        float t = d < 22 ? d / 22 : 0.5f, sl = d < 22 ? (t < 0.22f ? 1 : t < 0.42f ? 0.2f : t < 0.60f ? -0.6f : t < 0.78f ? 0.7f : -0.8f) : 0.3f, v = 0.46f + 0.34f * sl * up + 0.26f * (n - 0.5f) + 0.10f * (m - 0.5f);
        rp_metal(c, v, BR_BASE, BR_LIT, BR_DARK); pm_mix(c, VERD, 0.75f * rp_step(wear, 0.60f, 0.85f)); if (d < 2) pm_mix(c, BR_DARK, 0.8f);
    } else if (d < 44.5f) { c[0] = 12; c[1] = 20; c[2] = 17; }
    else {   // lacquer: rays that rise from the bottom's middle, a little light behind the title, dark toward the edges
        float a = atan2f(x, 1080 - Y) * 14, ray = rp_step(fabsf(a - roundf(a)), 0.22f, 0.28f), glow = expf(-(x * x / (520 * 520) + (Y - 160) * (Y - 160) / (260 * 260))), in = d - 44;
        c[0] = 9 + 5 * ray + 15 * glow + 5 * n; c[1] = 31 + 7 * ray + 34 * glow + 14 * n; c[2] = 28 + 6 * ray + 28 * glow + 12 * n; float k = 0.62f + 0.38f * (1 - expf(-in / 90)); for (int i = 0; i < 3; i++) c[i] = c[i] * k + 5 * (m - 0.5f);
        for (int q = 0; q < 2; q++) { float ax = fabsf(x) - (hw - 78), ay = fabsf(y) - (hh - 78), r = hypotf(ax - 26, ay - 26), w = q ? 46 : 58; if (ax < 26 && ay < 26 && fabsf(r - w) < 1.6f) rp_metal(c, 0.5f, BR_BASE, BR_LIT, BR_DARK); }   // arcs in the corners
    }
    float p = rp_deco(x, Y - 134, W / 2 - 150, 40, 9);   // the title's plate
    if (p < 1) { float e = -p, k = pm_clamp(0.5f - p); float g[3]; if (e < 4.5f) rp_metal(g, 0.62f - (Y - 134) / 90 + 0.2f * (n - 0.5f), BR_BASE, BR_LIT, BR_DARK); else if (e < 8) { g[0] = 8; g[1] = 14; g[2] = 12; } else if (e < 9.6f) rp_metal(g, 0.42f, BR_BASE, BR_LIT, BR_DARK); else { float q = 1 - fabsf(Y - 134) / 40; g[0] = 12 + 20 * q; g[1] = 36 + 34 * q; g[2] = 32 + 26 * q; } pm_mix(c, g, k); }
    float f[3]; if (rp_fan(x, Y - 8, 74, f) || rp_fan(x, 992 - Y, 74, f)) { memcpy(c, f, 12); }
    float cx = fabsf(x) - (hw - 62), cy = fabsf(y) - (hh - 62), v = rp_dome(cx * (x < 0 ? -1 : 1), cy * (y < 0 ? -1 : 1), 9); if (v >= 0) rp_metal(c, v, BR_BASE, BR_LIT, BR_DARK);
    return cover;
}
static const float CU_BASE[3] = {74, 118, 102}, CU_LIT[3] = {176, 214, 190}, CU_DARK[3] = {14, 26, 24}, RUST[3] = {104, 52, 24}, LIP[3] = {186, 146, 78};
static float rp_pixel2(float X, float Y, float W, float c[3]) {   // BioShock 2's panel
    float x = X - W / 2, y = Y - 500, hw = W / 2 - 2, hh = 498, d = -rp_round(x, y, hw, hh, 74), cover = pm_clamp(0.5f + d), n = pm_noise(X * 0.012f, Y * 0.012f), m = pm_noise(X * 0.35f, Y * 0.35f), w1 = pm_noise(X * 0.035f + 9, Y * 0.022f), w2 = pm_noise(X * 0.11f, Y * 0.06f); if (cover <= 0) return 0;
    float ax = fabsf(x), o = -rp_round(x, y, hw - 52, hh - 52, 58);   // into the opening
    o = fminf(o, fmaxf(Y - 78, (ax - 190) * 0.72f + (Y - 52) * 0.4f)); o = fminf(o, fmaxf(946 - 14 - Y, (ax - 170) * 0.72f + (948 - Y) * 0.4f));   // the middle piece above and below
    float up = fabsf(y) / hh > ax / hw ? (y < 0 ? 1 : -1) : (x < 0 ? 0.6f : -0.6f), rust = rp_step(0.65f * w1 + 0.35f * w2 + 0.10f * (Y / 1000), 0.52f, 0.72f);
    if (o < 0) {
        float v = 0.42f + 0.24f * (n - 0.5f) + 0.22f * (m - 0.5f) * (0.5f + rust); if (d < 9) v += 0.36f * up * (1 - d / 9); else if (d < 13) v -= 0.22f; if (o > -7) v -= 0.30f * up; else if (o > -10) v += 0.22f * up;
        rp_metal(c, v, CU_BASE, CU_LIT, CU_DARK); pm_mix(c, RUST, 0.72f * rust);
        float ex = hw - ax, ey = hh - fabsf(y), r = 0, bx = 0, by = 0;   // bolts: a great one in each corner, small ones along the sides
        if (ex < 120 && ey < 120) { bx = (ex - 44) * (x < 0 ? 1 : -1); by = (ey - 44) * (y < 0 ? 1 : -1); r = 21; }
        else if (ey < 52) { float g = 118, u = ax / g; if (ax > 236) { bx = (u - floorf(u) - 0.5f) * g * (x < 0 ? -1 : 1); by = (ey - 27) * (y < 0 ? 1 : -1); r = 9; } }
        else if (ex < 52) { float g = 118, u = fabsf(y) / g + 0.5f; by = (u - floorf(u) - 0.5f) * g * (y < 0 ? -1 : 1); bx = (ex - 27) * (x < 0 ? 1 : -1); r = 9; }
        if (r > 0) { float q = hypotf(bx - r * 0.18f, by - r * 0.22f) / r; if (q < 1.35f) pm_mix(c, CU_DARK, 0.75f * pm_clamp((1.35f - q) * 3)); float t = rp_dome(bx, by, r); if (t >= 0) { rp_metal(c, t * 0.95f, CU_BASE, CU_LIT, CU_DARK); pm_mix(c, RUST, 0.45f * w2 + 0.25f * rust); } }
        for (int k = 0; k < 2; k++) {   // the ribs of the middle pieces
            float yy = k ? 1000 - Y : Y, h = k ? 66 : 76; if (ax < 150 && yy < h && yy > 8) { float a = k ? atan2f(ax, 96 - yy) * 5.2f : ax / 26; float f = fabsf(a - roundf(a)); if (ax < (k ? 118 : 130) && f < (k ? 0.05f + 1.0f / (100 - yy) : 0.06f)) pm_mix(c, CU_DARK, 0.75f); else if (f < 0.13f) pm_mix(c, LIP, 0.35f); } }
        return cover;
    }
    // wet glass: light from the upper right, ripples near the top, drops that ran down
    float s = (x * 0.92f + (Y - 40) * 0.55f) / 95, ray = pm_noise(s, 3.1f) * 0.65f + pm_noise(s * 2.7f, 8.4f) * 0.35f, fall = expf(-(Y - 50) / 520), side = 0.55f + 0.45f * x / hw;
    float rp = 1 - fabsf(2 * pm_noise(X * 0.012f + 1.7f * n, Y * 0.045f) - 1); rp = powf(rp, 7) * expf(-(Y - 50) / 110);
    float col = floorf(X / 17), hx = pm_hash((int)col, 71), run = 0; if (hx > 0.72f) { float len = 180 + 620 * pm_hash((int)col, 5), mx = (col + 0.5f) * 17 + 3 * sinf(Y * 0.03f + hx * 40); run = expf(-(X - mx) * (X - mx) / 5) * (Y < len ? 0.16f + 0.10f * pm_noise(Y * 0.05f, col) : 0); float q = hypotf(X - mx, (Y - len) * 0.6f); if (q < 5) run += 0.5f * (1 - q / 5); }
    float l = 0.20f + 0.75f * fall * side * rp_step(ray, 0.30f, 0.80f) + 0.10f * (n - 0.5f), k = 0.50f + 0.50f * (1 - expf(-o / 55));
    c[0] = 5 + 40 * l + 90 * rp + 70 * run; c[1] = 24 + 96 * l + 130 * rp + 100 * run; c[2] = 27 + 88 * l + 112 * rp + 94 * run; for (int i = 0; i < 3; i++) c[i] = c[i] * k + 5 * (m - 0.5f);
    if (o < 10) { if (o < 5) { rp_metal(c, 0.45f - 0.25f * up + 0.2f * (m - 0.5f), LIP, CU_LIT, CU_DARK); } else for (int i = 0; i < 3; i++) c[i] *= 0.35f; }
    return cover;
}
static void rp_panel(const ov_canvas *cv, int th) {   // the empty panel over the canvas, made once for a size and kept; its outside stays clear
    static struct { uint8_t *px; uint32_t w, h; } keep[2]; pthread_mutex_lock(&g_pm_mu); typeof(&keep[0]) q = &keep[th - 1]; uint32_t w = cv->w, h = cv->h;
    if (!q->px || q->w != w || q->h != h) {
        free(q->px); q->px = malloc((size_t)w * h * 4); q->w = w; q->h = h; float k = 1000.0f / h;
        for (uint32_t y = 0; q->px && y < h; y++) for (uint32_t x = 0; x < w; x++) { float c[3] = {0, 0, 0}, a = (th == 1 ? rp_pixel1 : rp_pixel2)((x + 0.5f) * k, (y + 0.5f) * k, w * k, c); uint8_t *o = q->px + 4 * ((size_t)y * w + x); for (int i = 0; i < 3; i++) o[i] = (uint8_t)((c[i] < 0 ? 0 : c[i] > 255 ? 255 : c[i]) * a); o[3] = (uint8_t)(255 * a); }
    }
    if (cv->px) for (uint32_t y = 0; q->px && y < h; y++) memcpy(cv->px + 4 * ((size_t)(cv->y0 + y) * cv->stride + cv->x0), q->px + 4 * (size_t)y * w, (size_t)w * 4);
    pthread_mutex_unlock(&g_pm_mu);
}
static void rp_put(const ov_canvas *cv, int x, int y, const float c[3], float a) { uint8_t q[4]; for (int i = 0; i < 3; i++) q[i] = (uint8_t)(c[i] < 0 ? 0 : c[i] > 255 ? 255 : c[i]); q[3] = 255; cv_blend(cv, x, y, q, a); }
static float rp_shape(int th, float x, float y, float hw, float hh) { return th == 1 ? rp_deco(x, y, hw, hh, hh * 0.17f) : rp_round(x, y, hw, hh, hh * 0.62f); }
static void rp_box(const ov_canvas *cv, int th, float U, float x0, float y0, float x1, float y1, int sel, int fill, int red) {   // a button
    float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, hw = (x1 - x0) / 2, hh = (y1 - y0) / 2, t = fmaxf(1.5f, hh * 0.07f), gl = sel ? 12 * U : 0; const uint8_t (*C)[4] = RP_COL[th - 1]; const uint8_t *f = red ? C[3] : sel ? C[4] : C[5];
    for (int y = (int)(y0 - gl) - 1; y <= (int)(y1 + gl) + 1; y++) for (int x = (int)(x0 - gl) - 1; x <= (int)(x1 + gl) + 1; x++) {
        float px = x + 0.5f - cx, py = y + 0.5f - cy, d = rp_shape(th, px, py, hw, hh), v = -py / hh;
        if (d > 0 && gl > 0) cv_blend(cv, x, y, C[4], 0.35f * expf(-d / (4.5f * U)) * pm_clamp((gl - d) / (2 * U)));
        if (d > 0.5f) continue;
        if (fill || sel || red) { float c[3] = {f[0] + 26 * v, f[1] + 26 * v, f[2] + 22 * v}; rp_put(cv, x, y, c, 0.5f - d); } else { static const uint8_t dim[4] = {0, 0, 0, 90}; cv_blend(cv, x, y, dim, 0.5f - d); }
        float e[3]; if (th == 1) rp_metal(e, 0.62f + 0.30f * v, BR_BASE, BR_LIT, BR_DARK); else rp_metal(e, 0.55f + 0.30f * v, CU_BASE, CU_LIT, CU_DARK);
        rp_put(cv, x, y, e, fminf(0.5f - d, d + t + 0.5f)); if (th == 1) rp_put(cv, x, y, e, 0.6f * fminf(1, 0.9f - fabsf(d + t * 2.6f)));
        if (th == 2) { float q = rp_dome(fabsf(px) * (px < 0 ? -1 : 1) - (px < 0 ? -1 : 1) * (hw - hh * 0.55f), py, hh * 0.15f); if (q >= 0) { rp_metal(e, q, CU_BASE, CU_LIT, CU_DARK); rp_put(cv, x, y, e, 1); } }
    }
}
static void rp_band(const ov_canvas *cv, int th, float U, float x0, float y0, float x1, float y1) {   // behind the chosen row
    float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, hw = (x1 - x0) / 2, hh = (y1 - y0) / 2; const uint8_t *f = RP_COL[th - 1][4];
    for (int y = (int)y0 - 1; y <= (int)y1 + 1; y++) for (int x = (int)x0 - 1; x <= (int)x1 + 1; x++) {
        float px = x + 0.5f - cx, py = y + 0.5f - cy, d = rp_shape(th, px, py, hw, hh), v = -py / hh, m = pm_noise(x * 0.012f, y * 0.10f) - 0.5f; if (d > 0.5f) continue;
        float c[3] = {f[0] + 24 * v + 18 * m, f[1] + 24 * v + 18 * m, f[2] + 20 * v + 14 * m}; if (th == 2) { float g = pm_clamp((v - 0.25f) * 1.2f); static const float w[3] = {236, 255, 246}; pm_mix(c, w, 0.42f * g); }
        rp_put(cv, x, y, c, 0.5f - d); if (th == 1 && fabsf(d + 5 * U) < 1) { static const float k[3] = {92, 58, 20}; rp_put(cv, x, y, k, 0.7f); } }
}
static void rp_arrow(const ov_canvas *cv, int th, float cx, float cy, float s, int dir, const uint8_t c[4]) {   // 1: a head with two bars that shrink behind it; 2: a head on three speed lines
    for (int y = (int)(cy - s) - 1; y <= (int)(cy + s) + 1; y++) for (int x = (int)(cx - 1.5f * s) - 1; x <= (int)(cx + 1.5f * s) + 1; x++) {
        float u = (x + 0.5f - cx) * dir / s, v = fabsf(y + 0.5f - cy) / s, w = (y + 0.5f - cy) / s, k = fminf(u - 0.25f, (1.35f - u) * 0.66f - v);
        if (th == 1) { k = fmaxf(k, fminf(0.09f - fabsf(u + 0.02f), 0.50f - v)); k = fmaxf(k, fminf(0.07f - fabsf(u + 0.40f), 0.32f - v)); }
        else for (int i = -1; i <= 1; i++) k = fmaxf(k, fminf(0.065f - fabsf(w - i * 0.32f), fminf(u + 1.30f - 0.32f * abs(i) - (i > 0 ? 0.18f : 0), 0.16f - u)));
        cv_blend(cv, x, y, c, k * s + 0.5f); }
}
static void rp_mark(const ov_canvas *cv, int th, float cx, float cy, float r, const uint8_t c[4]) {   // the chosen row's mark: a deco lozenge, or a bubble
    for (int y = (int)(cy - r) - 1; y <= (int)(cy + r) + 1; y++) for (int x = (int)(cx - r) - 1; x <= (int)(cx + r) + 1; x++) {
        float a = fabsf(x + 0.5f - cx), b = fabsf(y + 0.5f - cy), k; if (th == 1) { float d = a * 1.5f + b; k = fmaxf(fminf(r - d, d - r * 0.72f), r * 0.45f - d); } else { float q = hypotf(a, b); k = fmaxf(fminf(r * 0.82f - q, q - r * 0.58f), r * 0.17f - hypotf(x + 0.5f - cx + r * 0.22f, y + 0.5f - cy + r * 0.22f)); }
        cv_blend(cv, x, y, c, k + 0.5f); }
}
static void rp_title(const ov_canvas *cv, int th, float U, float x0, float x1, float cy, const char *s, float cap) {   // lit letters; 2: with the sign's speed lines on both sides
    static const uint8_t lamp[4] = {255, 214, 122, 255}; float q = bk_fit(s, cap, (x1 - x0) * (th == 2 ? 0.74f : 0.94f)), w = bk_text_w(s, q), cx = (x0 + x1) / 2, a = cx - w / 2; const uint8_t *c = th == 2 ? lamp : RP_COL[0][0];
    for (int y = (int)(cy - 60 * U); y <= (int)(cy + 60 * U); y++) for (int x = (int)(a - 70 * U); x <= (int)(a + w + 70 * U); x++) { float d = pm_box_sd(x - cx, y - cy, w / 2, q * 0.35f) / U; cv_blend(cv, x, y, lamp, 0.17f * expf(-(d > 0 ? d : 0) / 17) * pm_clamp((60 - fabsf(y - cy) / U) / 20)); }
    static const uint8_t sh[4] = {0, 0, 0, 150}; pm_text(cv, a + 2 * U, cy + 3 * U, s, q, sh); pm_text(cv, a, cy, s, q, c);
    if (th == 2) for (int i = 0; i < 4; i++) { float y = cy + (i - 1.5f) * q * 0.31f, off = i * 20 * U, len = (150 - 8 * abs(i - 1)) * U, g = 34 * U; pm_rect(cv, fmaxf(x0, a - g - len + off * 0.4f - 20 * U), y - 1.8f * U, a - g + off * 0.4f - 20 * U, y + 1.8f * U, lamp); pm_rect(cv, a + w + g - off * 0.4f + 20 * U, y - 1.8f * U, fminf(x1, a + w + g + len - off * 0.4f + 20 * U), y + 1.8f * U, lamp); }
}
