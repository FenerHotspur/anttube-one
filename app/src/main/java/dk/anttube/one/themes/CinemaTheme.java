package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import dk.anttube.one.AppEntry;
import dk.anttube.one.AppRepo;
import dk.anttube.one.HomeTheme;
import dk.anttube.one.Host;
import dk.anttube.one.IconCache;
import dk.anttube.one.Ui;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 4 — CINEMA. A private screening room: one large artwork that follows focus
 * (debounced, max one decode per 180 ms), velvet-dark rows, brass type.
 * Plex: launched through its public launcher entry (no private Plex API is used).
 */
public final class CinemaTheme implements HomeTheme {
    static final int BLACK = 0xFF07060A, BRASS = 0xFFD9B27C, INK = 0xFFF3ECE2, MUTED = 0xFF8F877E;
    static final int ROW_PITCH = 132;

    private Host host; private Context c; private FrameLayout root; private LinearLayout rowsBox;
    private TextView heroEmpty;
    private ImageView hero, heroIcon; private View featured; private TextView title, kicker, meta, clock;
    private final List<TileRow> rows = new ArrayList<>();
    private int rowIndex = 0; private AppEntry vhsVia;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Runnable pendingHero; private Bitmap defaultHero; private AppEntry heroFor; private float featuredTarget = 1f;

    @Override public String id() { return "cinema"; }

    @Override public View build(Host hst) {
        host = hst; c = hst.ctx();
        root = new FrameLayout(c); root.setBackgroundColor(BLACK);
        defaultHero = Ui.userImage(c, "bg_cinema.jpg", 1280);
        if (defaultHero == null) defaultHero = Ui.resImage(c, dk.anttube.one.R.drawable.bg_cinema);
        ImageView bg = Ui.image(c, defaultHero, ImageView.ScaleType.CENTER_CROP);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new Vignette(c), new FrameLayout.LayoutParams(-1, -1));
        // featured artwork: large framed screen on the right, follows focus
        FrameLayout screen = new FrameLayout(c);
        screen.setBackground(Ui.round(0xFF0B0709, 4, 0x55D9B27C, 1));
        screen.setElevation(dp(24)); screen.setClipToOutline(true);
        hero = new ImageView(c); hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
        screen.addView(hero, new FrameLayout.LayoutParams(-1, -1));
        heroIcon = new ImageView(c);
        screen.addView(heroIcon, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
        heroEmpty = Ui.text(c, "", 30, 0x99F3ECE2, Ui.SERIF); heroEmpty.setGravity(Gravity.CENTER);
        screen.addView(heroEmpty, new FrameLayout.LayoutParams(-1, -1));
        root.addView(screen, Ui.at(dp(400), dp(225), dp(504), dp(62)));
        featured = screen;

        TextView brand = Ui.text(c, "ANTTUBE  CINEMA", 11, BRASS, Ui.MED); brand.setLetterSpacing(.45f);
        root.addView(brand, Ui.at(-2, -2, dp(56), dp(34)));
        clock = Ui.text(c, "", 14, INK, Ui.LIGHT);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.TOP); clp.rightMargin = dp(56); clp.topMargin = dp(30);
        root.addView(clock, clp);

        kicker = Ui.text(c, "NOW SHOWING", 10, BRASS, Ui.MED); kicker.setLetterSpacing(.35f);
        root.addView(kicker, Ui.at(-2, -2, dp(56), dp(120)));
        title = Ui.text(c, "Your private cinema", 40, INK, Ui.SERIF);
        title.setShadowLayer(dp(6), 0, dp(2), 0xCC000000);
        root.addView(title, Ui.at(dp(430), -2, dp(54), dp(138)));
        meta = Ui.text(c, "", 12.5f, 0xFFC9BEB2, Ui.REG); meta.setSingleLine(false); meta.setMaxLines(2);
        meta.setShadowLayer(dp(4), 0, dp(1), 0xCC000000);
        root.addView(meta, Ui.at(dp(420), -2, dp(56), dp(196)));

        rowsBox = new LinearLayout(c); rowsBox.setOrientation(LinearLayout.VERTICAL); rowsBox.setClipChildren(false);
        root.addView(rowsBox, Ui.at(-1, dp(900), 0, dp(306))); // tall on purpose: with wrap_content the box stops at the screen edge and the lower rows were focusable but never drawn
        AppRepo a = host.apps();
        List<AppEntry> cont = a.recents(host.recents(), 10, false);
        if (!cont.isEmpty()) addRow("Continue", cont, null);
        addRow("The Cinema", new ArrayList<>(), cinemaRoles());
        addRow("Recently added to this TV", a.recentlyInstalled(10), null);
        rowsBox.addView(controls(), Ui.lin(-1, dp(60), 0, 0, 0, 0));
        tick();
        return root;
    }

    /** Integration slots in a fixed order; missing apps stay visible but clearly marked. */
    private String[][] cinemaRoles() { return new String[][]{{"plex", "Plex"}, {"vhs", "VHS Store"}, {"anttube", "Holte Station"}, {"karinca", "KarıncaTube"}, {"karli", "Karlı Ekran"}, {"livetv", "Live TV"}}; }
    static final String PLEX_PKG = "com.plexapp.android";

    private void addRow(String name, List<AppEntry> apps, String[][] roles) {
        LinearLayout block = new LinearLayout(c); block.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.text(c, name, 15, INK, Ui.SERIF);
        block.addView(t, Ui.lin(-2, -2, dp(56), 0, 0, dp(6)));
        TileRow row = new TileRow(c);
        row.strip.setPadding(dp(56), dp(6), dp(56), dp(10));
        if (roles != null) {
            for (String[] r : roles) {
                AppEntry e = host.apps().byRole.get(r[0]);
                String label = r[1];
                if (e == null && "vhs".equals(r[0]) && host.apps().vhsIsInsideAntTube()) { e = host.apps().byRole.get("anttube"); label = "VHS Store"; vhsVia = e; }
                if (e == null && "karli".equals(r[0])) continue;      // not on this TV: no empty tile
                if (e == null && "livetv".equals(r[0])) continue;
                row.add(tile(e, label), Ui.lin(dp(150), dp(84), 0, 0, dp(14), 0));
            }
        } else for (AppEntry e : apps) row.add(tile(e, e.label), Ui.lin(dp(150), dp(84), 0, 0, dp(14), 0));
        if (row.tiles.isEmpty()) {
            TextView none = Ui.text(c, "Nothing here yet — open something from The Cinema.", 11, MUTED, Ui.REG);
            row.strip.addView(none, Ui.lin(-2, -2, 0, dp(30), 0, 0));
        }
        block.addView(row.scroll, new LinearLayout.LayoutParams(-1, dp(100)));
        rowsBox.addView(block, new LinearLayout.LayoutParams(-1, dp(ROW_PITCH)));
        rows.add(row);
    }

    private View tile(final AppEntry e, final String label) {
        final FrameLayout f = new FrameLayout(c);
        f.setBackground(Ui.round(0xFF15121A, 3, 0xFF2A2430, 1)); f.setClipToOutline(true);
        if (e != null) {
            final ImageView img = new ImageView(c); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(img, new FrameLayout.LayoutParams(-1, -1));
            final LinearLayout fb = new LinearLayout(c); fb.setGravity(Gravity.CENTER_VERTICAL); fb.setPadding(dp(10), 0, dp(8), 0);
            ImageView ic = new ImageView(c); fb.addView(ic, new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView t = Ui.text(c, label, 11.5f, INK, Ui.SERIF); t.setSingleLine(false); t.setMaxLines(2);
            fb.addView(t, Ui.lin(-1, -2, dp(8), 0, 0, 0));
            f.addView(fb, new FrameLayout.LayoutParams(-1, -1));
            host.icons().bannerOrIcon(e, dp(150), dp(84), dp(30), dp(30), (b, banner) -> {
                if (banner) { img.setImageBitmap(b); fb.setVisibility(View.GONE); } else ic.setImageBitmap(b);
            });
        } else {
            LinearLayout fb = new LinearLayout(c); fb.setOrientation(LinearLayout.VERTICAL); fb.setGravity(Gravity.CENTER);
            fb.addView(Ui.text(c, label, 12, 0x99F3ECE2, Ui.SERIF), Ui.lin(-2, -2, 0, 0, 0, 0));
            fb.addView(Ui.text(c, "not installed", 9.5f, 0x99F3ECE2, Ui.REG), Ui.lin(-2, -2, 0, dp(4), 0, 0));
            f.addView(fb, new FrameLayout.LayoutParams(-1, -1));
            f.setBackground(Ui.round(0xFF100C12, 3, 0xFF2A2430, 1)); // dimmed by colour, not view alpha (alpha + outline clip cut the text)
        }
        final View edge = new View(c); edge.setBackground(Ui.round(0, 3, BRASS, 1.5f)); edge.setVisibility(View.INVISIBLE);
        f.addView(edge, new FrameLayout.LayoutParams(-1, -1));
        Ui.focusable(f, 1.08f, (v, has) -> {
            edge.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
            v.setElevation(has ? dp(12) : 0);
            if (has) select(e, label);
        });
        Ui.click(f, () -> {
            if (e != null) { host.launch(e); return; }
            if ("Plex".equals(label) && host.sys().start(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=" + PLEX_PKG)))) return;
            Toast.makeText(c, label + " is not installed on this TV", Toast.LENGTH_SHORT).show();
        });
        return f;
    }

    private View controls() {
        LinearLayout l = new LinearLayout(c); l.setPadding(dp(56), dp(6), 0, 0);
        l.addView(chip("Control Center", () -> host.openControlCenter("sources")));
        l.addView(chip("Themes", () -> host.openThemePicker()), Ui.lin(-2, -2, dp(12), 0, 0, 0));
        TileRow r = new TileRow(c); // used only for focus memory of the chips
        for (int i = 0; i < l.getChildCount(); i++) r.tiles.add(l.getChildAt(i));
        rows.add(new ChipRow(l, r));
        return l;
    }
    /** Tiny adapter so the chip line participates in row navigation. */
    static final class ChipRow extends TileRow { final LinearLayout line; ChipRow(LinearLayout l, TileRow r) { super(l.getContext()); line = l; tiles.addAll(r.tiles); }
        @Override boolean owns(View f) { return f != null && f.getParent() == line; } }

    private View chip(String s, Runnable r) {
        TextView t = Ui.text(c, s, 11, MUTED, Ui.MED); t.setLetterSpacing(.12f);
        final android.graphics.drawable.Drawable off = Ui.round(0, 16, 0xFF3A3236, 1), on = Ui.round(BRASS, 16, BRASS, 1);
        t.setPadding(dp(14), dp(7), dp(14), dp(7)); t.setBackground(off);
        Ui.focusable(t, 1.05f, (v, has) -> { ((TextView) v).setTextColor(has ? BLACK : MUTED); v.setBackground(has ? on : off); });
        Ui.click(t, r);
        return t;
    }

    private void select(final AppEntry e, String label) {
        boolean via = e != null && e == vhsVia && "VHS Store".equals(label);
        title.setText(e != null && !via ? e.label : label);
        heroEmpty.setText(e == null ? label + "\nnot installed" : "");
        boolean viaAntTube = e != null && e == vhsVia && "VHS Store".equals(label);
        kicker.setText(e == null ? "NOT INSTALLED" : viaAntTube ? "INSIDE " + e.label.toUpperCase(java.util.Locale.ROOT) : e.role != null ? "IN YOUR CINEMA" : "NOW SHOWING");
        meta.setText(e == null ? ("Plex".equals(label) ? "Press OK to open Plex on Google Play. It appears here automatically once installed." : "It appears here automatically once installed.")
                : viaAntTube ? "Opens " + e.label + " — choose VHS Store there (no direct link exists)." : e.pkg);
        if (pendingHero != null) h.removeCallbacks(pendingHero);
        if (e == heroFor) return;
        pendingHero = () -> {
            heroFor = e;
            if (e == null) { hero.setImageBitmap(null); heroIcon.setImageDrawable(null); swapHero(null); return; }
            heroIcon.setImageDrawable(null); hero.setImageBitmap(null);
            final AppEntry want = e;
            host.icons().load(e, IconCache.ICON, dp(96), dp(96), b -> { if (heroFor == want) heroIcon.setImageBitmap(b); });
            host.icons().load(e, IconCache.BANNER, dp(400), dp(225), b -> { if (heroFor == want) swapHero(b); });
            swapHero(null);
        };
        h.postDelayed(pendingHero, 180);
    }

    private void swapHero(Bitmap b) {
        hero.setImageBitmap(b);
        heroIcon.setVisibility(b == null ? View.VISIBLE : View.GONE);
        if (featuredTarget == 0f) return; // screen hidden while browsing lower rows: the new art appears when it fades back in
        featured.setAlpha(.35f); featured.animate().alpha(1f).setDuration(240).withLayer().start(); // one offscreen pass, not one per frame
    }

    @Override public void focusDefault() {
        for (int i = 0; i < rows.size(); i++) if (!rows.get(i).tiles.isEmpty()) { rowIndex = i; scrollTo(i); rows.get(i).focus(); return; }
    }

    private void scrollTo(int i) {
        float ty = -Math.max(0, Math.min(i, rows.size() - 1) - 1) * dp(ROW_PITCH) - (i >= 2 ? dp(40) : 0);
        rowsBox.animate().translationY(ty).setDuration(200).start();
        float fa = i >= 2 ? 0f : 1f;
        if (fa != featuredTarget) { featuredTarget = fa; featured.animate().alpha(fa).setDuration(200).withLayer().start();
            for (View t : new View[]{kicker, title, meta}) t.animate().alpha(fa).setDuration(160).start(); } // the rows slide up here: no text under them
        // track the target, not getAlpha(): a queued fade may not have started yet
    }

    private int rowOf(View f) { for (int i = 0; i < rows.size(); i++) if (rows.get(i).owns(f)) return i; return -1; }

    private boolean go(int from, int dir) {
        for (int i = from + dir; i >= 0 && i < rows.size(); i += dir)
            if (!rows.get(i).tiles.isEmpty()) { rowIndex = i; scrollTo(i); rows.get(i).focus(); return true; }
        return true;
    }

    @Override public boolean onKey(int code, KeyEvent e) {
        View f = root.findFocus(); int r = rowOf(f);
        if (r < 0) return false;
        TileRow row = rows.get(r);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN: return go(r, 1);
            case KeyEvent.KEYCODE_DPAD_UP: return go(r, -1);
            case KeyEvent.KEYCODE_DPAD_LEFT: return row.tiles.indexOf(f) == 0;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return row.tiles.indexOf(f) == row.tiles.size() - 1;
            case KeyEvent.KEYCODE_BACK:
                int first = -1; for (int i = 0; i < rows.size(); i++) if (!rows.get(i).tiles.isEmpty()) { first = i; break; }
                if (r != first) { go(-1, 1); return true; }
                return false;
        }
        return false;
    }

    @Override public void tick() { if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date())); }
    @Override public void release() { if (pendingHero != null) h.removeCallbacks(pendingHero); rows.clear(); }

    static final class Vignette extends View {
        final Paint p = new Paint(); Shader a, b;
        Vignette(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            a = new LinearGradient(0, 0, w * .62f, 0, 0xE607060A, 0x2207060A, Shader.TileMode.CLAMP);
            b = new LinearGradient(0, dp(230), 0, h, 0x0007060A, 0xF507060A, Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas cv) {
            if (a == null) return;
            p.setShader(a); cv.drawRect(0, 0, getWidth(), getHeight(), p);
            p.setShader(b); cv.drawRect(0, dp(230), getWidth(), getHeight(), p);
        }
    }
}
