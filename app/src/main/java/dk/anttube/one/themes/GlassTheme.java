package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import dk.anttube.one.AppEntry;
import dk.anttube.one.AppRepo;
import dk.anttube.one.HomeTheme;
import dk.anttube.one.Host;
import dk.anttube.one.IconCache;
import dk.anttube.one.Prefs;
import dk.anttube.one.Ui;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 6 — GLASS. Original ANTTUBE implementation of a calm "glass" home screen idea:
 * a featured top shelf, a frosted glass shelf of six favourites, the app drawer peeking in below,
 * a profile pill tinted by the featured artwork, and drawn scenes (aurora, night desert, dusk ocean, dark).
 * No third-party code, logos or artwork.
 *
 * Performance: the frosted glass is NOT a live blur. The scene is blurred once (two downscales,
 * ~60×34 px) and drawn through a BitmapShader, so every frame costs one textured rounded rect.
 * The featured shelf rotates every 12 s only while the screen has focus and no key was pressed
 * for 9 s; it stops completely when another app is in front.
 */
public final class GlassTheme implements HomeTheme {
    static final int INK = 0xFFF5F7FA, MUTED = 0xB3E3E8EE, DIM = 0x80E3E8EE;
    static final int SHELF_X = 48, SHELF_Y = 300, SHELF_W = 864, SHELF_H = 118, BODY_Y = 300;
    static final int TILE_W = 118, TILE_H = 66, SHELF_N = 6, COLS = 6, DT_W = 134, DT_H = 76, DT_GAP = 10, DT_LABEL = 20;
    static final String[] SCENES = {"aurora", "desert", "ocean", "dark"};
    static final String[] SCENE_NAMES = {"Aurora", "Night desert", "Dusk ocean", "Dark"};
    static final int AREA_TOP = 0, AREA_SHELF = 1, AREA_DRAWER = 2;

    static final class Pos { final int area, row, col; Pos(int a, int r, int c) { area = a; row = r; col = c; } }

    private Host host; private Context c; private Prefs prefs;
    private FrameLayout root, hero, artCard; private LinearLayout body;
    private Backdrop backdrop; private Glass shelf; private View shelfBoxV;
    private GradientDrawable pillBg; private int tintCol = 0xFF33415C;
    private TextView kicker, title, sub, clock, sceneChip, shelfLabel, pillText;
    private View pill, themesChip;
    private final List<View> shelfTiles = new ArrayList<>(), topItems = new ArrayList<>();
    private final List<List<View>> drawerRows = new ArrayList<>();
    private final List<AppEntry> featured = new ArrayList<>();
    private View lastShelf; private int drawerRow = -1, featIdx = 0;
    private AppEntry heroFor; private Runnable pendingHero;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean released, rotating; private long lastKeyAt;
    private Bitmap sceneBmp, blurBmp; private int sceneIdx;
    private List<String> sceneIds = new ArrayList<>(), sceneLabels = new ArrayList<>();

    @Override public String id() { return "glass"; }

    @Override public View build(Host hst) {
        host = hst; c = hst.ctx(); prefs = new Prefs(c);
        root = new FrameLayout(c); // no own fill: the scene covers the screen (one full-screen layer less)
        backdrop = new Backdrop(c);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        // the left shade, bottom fade and top scrim are baked into the backdrop bitmap (see compose()):
        // one opaque full-screen quad per frame instead of four blended layers

        // ---- featured top shelf ----
        hero = new FrameLayout(c);
        root.addView(hero, Ui.at(-1, dp(290), 0, 0));
        kicker = Ui.text(c, "FEATURED", 10, MUTED, Ui.MED); kicker.setLetterSpacing(.3f);
        hero.addView(kicker, Ui.at(-2, -2, dp(SHELF_X + 2), dp(104)));
        title = Ui.text(c, "", 36, INK, Ui.LIGHT);
        title.setShadowLayer(dp(4), 0, dp(1), 0x66000000);
        hero.addView(title, Ui.at(dp(470), -2, dp(SHELF_X), dp(120)));
        sub = Ui.text(c, "", 12.5f, MUTED, Ui.REG); sub.setSingleLine(false); sub.setMaxLines(2);
        hero.addView(sub, Ui.at(dp(440), -2, dp(SHELF_X + 2), dp(172)));
        artCard = new FrameLayout(c);                    // holds one uniform AppleTile for the featured app
        hero.addView(artCard, Ui.at(dp(352), dp(198), dp(560), dp(78)));

        // ---- body: glass shelf + app drawer (slides up as one) ----
        body = new LinearLayout(c); body.setOrientation(LinearLayout.VERTICAL); body.setClipChildren(false);
        root.addView(body, Ui.at(-1, -2, 0, dp(BODY_Y)));
        FrameLayout shelfBox = new FrameLayout(c); shelfBox.setClipChildren(false);
        shelf = new Glass(c, root, 28);
        shelfBox.addView(shelf, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER); row.setClipChildren(false);
        shelfBox.addView(row, new FrameLayout.LayoutParams(-1, -1));
        List<AppEntry> fav = new ArrayList<>(host.apps().recents(host.recents(), SHELF_N, false)); // most recently used first
        for (AppEntry e : host.apps().favourites(host.recents(), SHELF_N * 2)) { if (fav.size() >= SHELF_N) break; if (!fav.contains(e)) fav.add(e); }
        for (int i = 0; i < fav.size(); i++) row.addView(shelfTile(fav.get(i), i), Ui.lin(dp(TILE_W), dp(TILE_H), dp(11), 0, dp(11), 0));
        if (fav.isEmpty()) row.addView(Ui.text(c, "Your favourite apps appear here", 12, MUTED, Ui.REG));
        body.addView(shelfBox, Ui.lin(dp(SHELF_W), dp(SHELF_H), dp(SHELF_X), 0, 0, 0));
        shelfBoxV = shelfBox;
        shelfLabel = Ui.text(c, "", 12, INK, Ui.MED); shelfLabel.setGravity(Gravity.CENTER);
        body.addView(shelfLabel, Ui.lin(dp(160), -2, 0, dp(10), 0, dp(14)));

        List<AppEntry> all = new ArrayList<>(host.apps().recents(host.recents(), 12, false)); // most recently used first, then A-Z
        for (AppEntry e : host.apps().all) if (!all.contains(e)) all.add(e);
        TextView dh = Ui.text(c, "ALL APPLICATIONS · " + all.size(), 10, DIM, Ui.MED); dh.setLetterSpacing(.25f);
        body.addView(dh, Ui.lin(-2, -2, dp(SHELF_X + 2), 0, 0, dp(10)));
        LinearLayout line = null;
        for (int i = 0; i < all.size(); i++) {
            int r = i / COLS, col = i % COLS;
            if (col == 0) {
                line = new LinearLayout(c); line.setClipChildren(false);
                body.addView(line, Ui.lin(-1, dp(DT_H + DT_LABEL), dp(SHELF_X), 0, 0, dp(DT_GAP)));
                drawerRows.add(new ArrayList<>());
            }
            LinearLayout cell = new LinearLayout(c); cell.setOrientation(LinearLayout.VERTICAL); cell.setClipChildren(false);
            View t = drawerTile(all.get(i), r, col);
            cell.addView(t, new LinearLayout.LayoutParams(dp(DT_W), dp(DT_H)));
            TextView name = Ui.text(c, all.get(i).label, 10, MUTED, Ui.REG); name.setGravity(Gravity.CENTER);
            cell.addView(name, Ui.lin(dp(DT_W), -2, 0, dp(6), 0, 0));
            line.addView(cell, Ui.lin(dp(DT_W), -1, 0, 0, col == COLS - 1 ? 0 : dp(DT_GAP + 2), 0));
            drawerRows.get(r).add(t);
        }

        int rows = drawerRows.size();
        body.getLayoutParams().height = dp(SHELF_H + 40 + 26 + rows * (DT_H + DT_LABEL + DT_GAP) + 40);

        // ---- top bar (added last: always drawn above the sliding body) ----
        LinearLayout p = new LinearLayout(c); p.setGravity(Gravity.CENTER_VERTICAL);
        p.setPadding(dp(5), dp(5), dp(16), dp(5));
        pillBg = new GradientDrawable(); pillBg.setCornerRadius(dp(20)); pillBg.setColor(0x40FFFFFF); pillBg.setStroke(dp(1), 0x40FFFFFF);
        p.setBackground(pillBg);
        TextView av = Ui.text(c, "A", 13, 0xFF10131A, Ui.BOLD); av.setGravity(Gravity.CENTER);
        GradientDrawable avBg = new GradientDrawable(); avBg.setShape(GradientDrawable.OVAL); avBg.setColor(0xF2F5F7FA);
        av.setBackground(avBg);
        p.addView(av, new LinearLayout.LayoutParams(dp(28), dp(28)));
        pillText = Ui.text(c, "ANTTUBE ONE", 11, INK, Ui.MED); pillText.setLetterSpacing(.15f);
        p.addView(pillText, Ui.lin(-2, -2, dp(10), 0, 0, 0));
        focusScale(p, 1.06f, (v, has) -> { pillBg.setStroke(dp(has ? 2 : 1), has ? 0xFFFFFFFF : 0x40FFFFFF); if (has) moveTo(-2); });
        Ui.click(p, () -> host.openControlCenter("sources"));
        p.setTag(new Pos(AREA_TOP, 0, 0));
        root.addView(p, Ui.at(-2, -2, dp(SHELF_X), dp(26)));
        pill = p; topItems.add(p);

        LinearLayout right = new LinearLayout(c); right.setGravity(Gravity.CENTER_VERTICAL);
        sceneChip = chip("Scene", this::nextScene, 1);
        right.addView(sceneChip);
        themesChip = chip("Themes", () -> host.openThemePicker(), 2);
        right.addView(themesChip, Ui.lin(-2, -2, dp(10), 0, dp(22), 0));
        clock = Ui.text(c, "", 22, INK, Ui.LIGHT);
        right.addView(clock);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        rlp.topMargin = dp(28); rlp.rightMargin = dp(SHELF_X);
        root.addView(right, rlp);

        // featured = integrations + recents + TV apps (the shelf owner's own content, no internet needed)
        featured.addAll(host.apps().favourites(host.recents(), 8));
        loadScenes();
        applyScene(Math.max(0, sceneIds.indexOf(prefs.get("glass_scene", sceneIds.get(0)))));
        if (!featured.isEmpty()) showHero(featured.get(0), false); else { title.setText("ANTTUBE ONE"); sub.setText("Install apps to fill your shelf"); }
        tick();
        return root;
    }

    // ---------------- pieces ----------------
    private interface OnFocus { void on(View v, boolean has); }

    /** Scale-only focus (no translationZ / elevation: no shadow pass on this GPU). */
    private static void focusScale(View v, float s, OnFocus cb) {
        v.setFocusable(true); v.setFocusableInTouchMode(false);
        v.setOnFocusChangeListener((view, has) -> {
            view.animate().cancel();
            view.animate().scaleX(has ? s : 1f).scaleY(has ? s : 1f).setDuration(has ? 140 : 110).start();
            if (cb != null) cb.on(view, has);
        });
    }

    private TextView chip(String s, Runnable r, int col) {
        final TextView t = Ui.text(c, s, 11, MUTED, Ui.MED); t.setLetterSpacing(.12f);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        final android.graphics.drawable.Drawable off = Ui.round(0x26FFFFFF, 16, 0x33FFFFFF, 1), on = Ui.round(0xF2F5F7FA, 16, 0xFFFFFFFF, 1);
        t.setBackground(off);
        focusScale(t, 1.06f, (v, has) -> { t.setTextColor(has ? 0xFF10131A : MUTED); v.setBackground(has ? on : off); if (has) moveTo(-2); });
        Ui.click(t, r);
        t.setTag(new Pos(AREA_TOP, 0, col));
        topItems.add(t);
        return t;
    }

    private View shelfTile(final AppEntry e, int i) {
        final FrameLayout f = dk.anttube.one.AppleTile.make(c, host.icons(), e, dp(TILE_W), dp(TILE_H), null);
        focusScale(f, 1.12f, (v, has) -> {
            dk.anttube.one.AppleTile.focus(v, has);
            if (has) { lastShelf = v; moveTo(-1); showShelfLabel(v, e.label); heroSoon(e); }
        });
        Ui.click(f, () -> host.launch(e));
        f.setTag(new Pos(AREA_SHELF, 0, i));
        shelfTiles.add(f);
        return f;
    }

    private View drawerTile(final AppEntry e, int r, int col) {
        final FrameLayout f = dk.anttube.one.AppleTile.make(c, host.icons(), e, dp(DT_W), dp(DT_H), null);
        focusScale(f, 1.1f, (v, has) -> { dk.anttube.one.AppleTile.focus(v, has); if (has) moveTo(r); });
        Ui.click(f, () -> host.launch(e));
        f.setTag(new Pos(AREA_DRAWER, r, col));
        return f;
    }

    private void showShelfLabel(final View tile, String text) {
        shelfLabel.setText(text);
        tile.post(() -> {
            if (released) return;
            float cx = dp(SHELF_X) + ((View) tile.getParent()).getLeft() + tile.getLeft() + tile.getWidth() / 2f;
            shelfLabel.setTranslationX(cx - shelfLabel.getLeft() - shelfLabel.getWidth() / 2f);
        });
    }

    // ---------------- featured shelf ----------------
    private void heroSoon(final AppEntry e) {
        if (pendingHero != null) h.removeCallbacks(pendingHero);
        if (e == heroFor) return;
        pendingHero = () -> showHero(e, true);
        h.postDelayed(pendingHero, 160); // debounce: one artwork decode per pause, not per key repeat
    }

    private void showHero(final AppEntry e, boolean fade) {
        if (released) return;
        heroFor = e;
        title.setText(e.label);
        sub.setText(describe(e));
        kicker.setText(e.role != null ? "IN YOUR ANTTUBE" : e.tvNative ? "TV APPLICATION" : "APPLICATION");
        artCard.removeAllViews();
        artCard.addView(dk.anttube.one.AppleTile.make(c, host.icons(), e, dp(352), dp(198), col -> { if (heroFor == e && !released) tint(col); }),
                new FrameLayout.LayoutParams(-1, -1));
        if (fade) { hero.setAlpha(.25f); hero.animate().alpha(drawerRow >= 0 ? 0f : 1f).setDuration(220).withLayer().start(); }
    }

    private String describe(AppEntry e) {
        if (e.role == null) return e.tvNative ? "Opens " + e.label + " on this TV." : e.label + " · phone app (may need a mouse)";
        switch (e.role) {
            case "plex": return "Your Plex library and VHS collection.";
            case "anttube": return "Danish retro TV · opens your installed " + e.label + ".";
            case "karinca": return "Turkish retro TV · opens your installed KarıncaTube.";
            case "karli": return "Opens " + e.label + " (Karlı Ekran).";
            case "livetv": return "The TV's own Live TV.";
            default: return "Opens " + e.label + ".";
        }
    }

    /** Adaptive tint: the pill and the left shade take the featured artwork's colour. */
    private void tint(int col) {
        int d = Ui.darker(col, .45f);
        pillBg.setColor((0x66 << 24) | (Ui.darker(col, .8f) & 0xFFFFFF));
        if (Math.abs(Color.red(col) - Color.red(tintCol)) + Math.abs(Color.green(col) - Color.green(tintCol)) + Math.abs(Color.blue(col) - Color.blue(tintCol)) < 24) return;
        tintCol = col; compose(); // ~1 ms at 480×270; only when the colour really changes
    }

    private static int averageColor(Bitmap b) {
        try {
            Bitmap s = Bitmap.createScaledBitmap(b, 12, 7, true);
            long r = 0, g = 0, bl = 0; int n = 0;
            for (int y = 0; y < s.getHeight(); y++) for (int x = 0; x < s.getWidth(); x++) {
                int p = s.getPixel(x, y); if (Color.alpha(p) < 40) continue;
                r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++;
            }
            if (s != b) s.recycle();
            return n == 0 ? 0xFF33415C : Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
        } catch (Throwable t) { return 0xFF33415C; }
    }

    private final Runnable rotate = new Runnable() { @Override public void run() {
        if (released) { rotating = false; return; }
        boolean front = root.hasWindowFocus();
        if (front && drawerRow == -1 && featured.size() > 1 && SystemClock.uptimeMillis() - lastKeyAt > 9000) {
            featIdx = (featIdx + 1) % featured.size();
            showHero(featured.get(featIdx), true);
        }
        if (front) h.postDelayed(this, 12_000); else rotating = false; // stops while another app is in front
    }};

    // ---------------- scenes ----------------
    private void loadScenes() {
        sceneIds.clear(); sceneLabels.clear();
        if (new java.io.File(c.getExternalFilesDir(null), "bg_glass.jpg").isFile()) { sceneIds.add("photo"); sceneLabels.add("Your photo"); }
        for (int i = 0; i < SCENES.length; i++) { sceneIds.add(SCENES[i]); sceneLabels.add(SCENE_NAMES[i]); }
    }

    private void nextScene() { applyScene((sceneIdx + 1) % sceneIds.size()); prefs.put("glass_scene", sceneIds.get(sceneIdx)); }

    private void applyScene(int i) {
        sceneIdx = i;
        String id = sceneIds.get(i);
        Bitmap b = "photo".equals(id) ? Ui.userImage(c, "bg_glass.jpg", 1280) : null;
        if (b == null) b = Scenes.draw("photo".equals(id) ? "aurora" : id);
        sceneBmp = b;
        compose();
        sceneChip.setText("Scene · " + sceneLabels.get(i));
    }

    /** Scene + adaptive left shade + bottom fade + top scrim, flattened once into an opaque bitmap. */
    private void compose() {
        if (sceneBmp == null || released) return;
        boolean photo = sceneBmp.getWidth() > 600;
        int w = photo ? 960 : 480, hh = photo ? 540 : 270;
        Bitmap out = Bitmap.createBitmap(w, hh, Bitmap.Config.RGB_565);
        Canvas cv = new Canvas(out);
        Matrix m = new Matrix(); cropMatrix(m, sceneBmp, w, hh);
        cv.drawBitmap(sceneBmp, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        Paint p = new Paint();
        int d = Ui.darker(tintCol, .45f) & 0xFFFFFF;
        p.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xB3000000 | d, 0x40000000 | d, d}, new float[]{0f, .5f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, hh, p);
        p.setShader(new LinearGradient(0, hh * .52f, 0, hh, 0x00000000, 0x99000000, Shader.TileMode.CLAMP));
        cv.drawRect(0, hh * .52f, w, hh, p);
        p.setShader(new LinearGradient(0, 0, 0, hh * .156f, 0xCC05070C, 0x0005070C, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, hh * .156f, p);
        backdrop.set(out);
        blurBmp = blur(out);
        shelf.set(blurBmp);
    }

    /** Frosted-glass source: two filtered downscales (≈ box blur), done once per scene. */
    private static Bitmap blur(Bitmap b) {
        int w1 = Math.max(8, b.getWidth() / 4), h1 = Math.max(5, b.getHeight() / 4);
        Bitmap a = Bitmap.createScaledBitmap(b, w1, h1, true);
        Bitmap s = Bitmap.createScaledBitmap(a, Math.max(4, w1 / 2), Math.max(3, h1 / 2), true);
        if (a != b && a != s) a.recycle();
        return s;
    }

    // ---------------- navigation ----------------
    /** -2 = top bar, -1 = shelf, 0..n = drawer row. Slides the body so the focused row is in view. */
    private void moveTo(int area) {
        int target = area < 0 ? -1 : area;
        if (target == drawerRow && area != -2) return;
        if (area == -2) { if (drawerRow == -1) return; target = -1; }
        drawerRow = target;
        float ty = 0;
        if (target >= 0 && target < drawerRows.size()) {
            View line = (View) drawerRows.get(target).get(0).getParent().getParent(); // tile -> cell -> row line
            ty = dp(132) - dp(BODY_Y) - line.getTop();
        }
        body.animate().translationY(ty).setDuration(220).start();
        // Always (re)start the fades: a fade queued by the previous key may not have begun yet, so
        // checking getAlpha() here would skip the reverse fade and leave the shelf invisible.
        float ha = target >= 0 ? 0f : 1f;
        hero.animate().alpha(ha).setDuration(180).withLayer().start();
        // the shelf leaves with the hero, so it never slides under the top bar
        shelfBoxV.animate().alpha(ha).setDuration(180).withLayer().start();
        shelfLabel.animate().alpha(ha).setDuration(180).start();
        shelf.postInvalidateDelayed(240); // glass re-samples the scene at its new position
    }

    private boolean focusRow(int r, int col) {
        if (r < 0 || r >= drawerRows.size()) return false;
        List<View> line = drawerRows.get(r);
        return line.get(Math.min(col, line.size() - 1)).requestFocus();
    }

    private boolean focusShelf() {
        View t = lastShelf != null ? lastShelf : shelfTiles.isEmpty() ? null : shelfTiles.get(0);
        return t != null && t.requestFocus();
    }

    @Override public void focusDefault() { if (!focusShelf()) pill.requestFocus(); }

    @Override public boolean onKey(int code, KeyEvent e) {
        lastKeyAt = SystemClock.uptimeMillis();
        View f = root.findFocus();
        Pos p = f != null && f.getTag() instanceof Pos ? (Pos) f.getTag() : null;
        if (p == null) return false;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (p.area == AREA_TOP) { if (!focusShelf()) focusRow(0, 0); return true; }
                if (p.area == AREA_SHELF) { int col = Math.round(p.col * (COLS - 1f) / Math.max(1, SHELF_N - 1)); focusRow(0, col); return true; }
                focusRow(p.row + 1, p.col); return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (p.area == AREA_TOP) return true;
                if (p.area == AREA_SHELF) { pill.requestFocus(); return true; }
                if (p.row == 0) { if (!focusShelf()) pill.requestFocus(); return true; }
                focusRow(p.row - 1, p.col); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (p.area == AREA_SHELF) return p.col == 0;
                if (p.area == AREA_DRAWER) return p.col == 0;
                return f == pill;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (p.area == AREA_SHELF) return p.col == shelfTiles.size() - 1;
                if (p.area == AREA_DRAWER) return p.col == drawerRows.get(p.row).size() - 1;
                return f == themesChip;
            case KeyEvent.KEYCODE_BACK:
                if (p.area == AREA_DRAWER || p.area == AREA_TOP) { if (!focusShelf()) return false; moveTo(-1); return true; }
                if (p.area == AREA_SHELF && p.col != 0 && !shelfTiles.isEmpty()) { shelfTiles.get(0).requestFocus(); return true; }
                return false;
        }
        return false;
    }

    @Override public void tick() {
        if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        if (!rotating && !released) { rotating = true; h.postDelayed(rotate, 12_000); }
    }

    @Override public void release() {
        released = true;
        h.removeCallbacksAndMessages(null);
        shelfTiles.clear(); topItems.clear(); drawerRows.clear(); featured.clear();
        sceneBmp = null; blurBmp = null;
    }

    // ---------------- drawn views ----------------
    /** Centre-crop helper shared by the backdrop and the glass so they line up exactly. */
    static void cropMatrix(Matrix m, Bitmap b, float w, float h) {
        float s = Math.max(w / b.getWidth(), h / b.getHeight());
        m.setScale(s, s);
        m.postTranslate((w - b.getWidth() * s) / 2f, (h - b.getHeight() * s) / 2f);
    }

    static final class Backdrop extends View {
        private Bitmap b; private final Matrix m = new Matrix(); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        Backdrop(Context c) { super(c); }
        void set(Bitmap bmp) { b = bmp; invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            if (b == null) return;
            cropMatrix(m, b, getWidth(), getHeight());
            cv.drawBitmap(b, m, p);
        }
    }

    /** Frosted panel: pre-blurred scene sampled at this view's screen position + white veil + hairline. */
    static final class Glass extends View {
        private final View ref; private final float rad;
        private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG),
                veil = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), hi = new Paint(Paint.ANTI_ALIAS_FLAG);
        private BitmapShader sh; private Bitmap b; private final Matrix m = new Matrix();
        private final RectF r = new RectF(); private final int[] a = new int[2], o = new int[2];
        Glass(Context c, View ref, float radDp) {
            super(c); this.ref = ref; rad = dp(radDp);
            veil.setColor(0x2EFFFFFF);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(1, dp(1))); line.setColor(0x4DFFFFFF);
        }
        void set(Bitmap bmp) { b = bmp; sh = bmp == null ? null : new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); img.setShader(sh); invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            hi.setShader(new LinearGradient(0, 0, 0, h * .5f, 0x26FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), half = line.getStrokeWidth() / 2f;
            r.set(half, half, w - half, h - half);
            if (sh != null && ref.getWidth() > 0) {
                getLocationInWindow(a); ref.getLocationInWindow(o);
                cropMatrix(m, b, ref.getWidth(), ref.getHeight());
                m.postTranslate(o[0] - a[0], o[1] - a[1]);
                sh.setLocalMatrix(m);
                cv.drawRoundRect(r, rad, rad, img);
            }
            cv.drawRoundRect(r, rad, rad, veil);
            cv.drawRoundRect(r, rad, rad, hi);
            cv.drawRoundRect(r, rad, rad, line);
        }
    }

    /** Original drawn scenes, rendered once at 480×270 and scaled by the GPU. */
    static final class Scenes {
        static Bitmap draw(String id) {
            int w = 480, h = 270;
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            Random rnd = new Random(id.hashCode());
            switch (id) {
                case "desert": {
                    p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF070B1E, 0xFF1C1640, 0xFF4A2752}, new float[]{0f, .6f, 1f}, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h, p); p.setShader(null);
                    stars(c, p, rnd, w, h * .6f, 90);
                    p.setShader(new RadialGradient(w * .74f, h * .26f, 46, 0x55FFF1D6, 0x00FFF1D6, Shader.TileMode.CLAMP));
                    c.drawCircle(w * .74f, h * .26f, 46, p); p.setShader(null);
                    p.setColor(0xFFF4EBD8); c.drawCircle(w * .74f, h * .26f, 14, p);
                    dune(c, p, w, h, .62f, 22, 0xFF2B1A3A, 1.1f);
                    dune(c, p, w, h, .72f, 18, 0xFF1E1229, 2.3f);
                    dune(c, p, w, h, .84f, 14, 0xFF120A19, 3.7f);
                    break;
                }
                case "ocean": {
                    p.setShader(new LinearGradient(0, 0, 0, h * .58f, new int[]{0xFF1B1F4A, 0xFF6B3A6E, 0xFFE07A5F, 0xFFF2B880}, new float[]{0f, .45f, .85f, 1f}, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h * .58f, p);
                    p.setShader(new RadialGradient(w * .5f, h * .58f, 120, 0x88FFD08A, 0x00FFD08A, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h * .58f, p); p.setShader(null);
                    p.setColor(0xFFFFE0A8); c.drawCircle(w * .5f, h * .58f, 26, p);
                    p.setShader(new LinearGradient(0, h * .58f, 0, h, 0xFF2E2A55, 0xFF0B0E22, Shader.TileMode.CLAMP));
                    c.drawRect(0, h * .58f, w, h, p); p.setShader(null);
                    for (int i = 0; i < 26; i++) {               // sun glitter on the water
                        float y = h * .6f + i * (h * .4f / 26f), half = (26 - i) * 2.2f + rnd.nextFloat() * 10;
                        p.setColor(Color.argb(150 - i * 5, 255, 214, 160));
                        c.drawRect(w * .5f - half, y, w * .5f + half, y + 1.2f, p);
                    }
                    break;
                }
                case "dark": {
                    p.setShader(new RadialGradient(w * .7f, h * .3f, w * .8f, 0xFF262A33, 0xFF07080B, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h, p); p.setShader(null);
                    break;
                }
                default: { // aurora
                    p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF040814, 0xFF0A1A2E, 0xFF0B2633}, null, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h, p); p.setShader(null);
                    stars(c, p, rnd, w, h * .8f, 120);
                    band(c, p, w, h, .30f, 0x9938F2A6, 1.3f, 40);
                    band(c, p, w, h, .42f, 0x7722C1D6, 2.1f, 34);
                    band(c, p, w, h, .24f, 0x55A06CF2, 0.7f, 28);
                    dune(c, p, w, h, .86f, 10, 0xFF03060C, 2.0f); // dark horizon line of hills
                }
            }
            return b;
        }
        private static void stars(Canvas c, Paint p, Random r, float w, float h, int n) {
            for (int i = 0; i < n; i++) {
                p.setColor(Color.argb(60 + r.nextInt(170), 255, 255, 255));
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, .4f + r.nextFloat() * .9f, p);
            }
        }
        private static void dune(Canvas c, Paint p, float w, float h, float y0, float amp, int color, float phase) {
            Path path = new Path(); path.moveTo(0, h);
            for (int x = 0; x <= w; x += 8) path.lineTo(x, h * y0 + (float) Math.sin(x / w * 3.1f + phase) * amp + (float) Math.sin(x / w * 7.3f + phase * 2) * amp * .35f);
            path.lineTo(w, h); path.close();
            p.setShader(null); p.setColor(color); c.drawPath(path, p);
        }
        private static void band(Canvas c, Paint p, float w, float h, float y0, int color, float phase, float thick) {
            for (int x = 0; x < w; x += 2) {
                float cy = h * y0 + (float) Math.sin(x / w * 4.2f + phase) * 22 + (float) Math.sin(x / w * 11f + phase) * 6;
                p.setShader(new LinearGradient(x, cy - thick, x, cy + thick * .3f, 0x00000000, color, Shader.TileMode.CLAMP));
                c.drawRect(x, cy - thick, x + 2, cy + thick * .3f, p);
            }
            p.setShader(null);
        }
    }
}
