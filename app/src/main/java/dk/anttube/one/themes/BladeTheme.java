package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import dk.anttube.one.AppEntry;
import dk.anttube.one.AppRepo;
import dk.anttube.one.HomeTheme;
import dk.anttube.one.Host;
import dk.anttube.one.IconCache;
import dk.anttube.one.TvSystem;
import android.media.tv.TvInputInfo;
import dk.anttube.one.Ui;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 2 — BLADE. Original ANTTUBE implementation of the 2005-era "blade" navigation idea:
 * stacked blades left/right, LEFT/RIGHT on the remote slides between them, UP/DOWN moves in the list.
 * No third-party logos, fonts or artwork are used.
 */
public final class BladeTheme implements HomeTheme {
    static final String[] BLADES = {"anttube", "apps", "sources", "recent", "settings"};
    static final String[] TITLES = {"ANTTUBE ONE", "Applications", "Sources", "Recent", "Settings"};
    static final String[] SPINES = {"anttube one", "applications", "sources", "recent", "settings"};
    static final int TAB = 34, MARGIN = 20, PANEL_W = 960 - 2 * MARGIN - 4 * TAB, SPINE = 40;
    static final int G_DARK = 0xFF2F7A1F, G_MID = 0xFF5DB33F, G_LIGHT = 0xFFA6E08A, SILVER = 0xFFD9DEDB, SILVER_D = 0xFF9EA6A2;

    private Host host; private Context c;
    private FrameLayout root, panel, leftTabs, rightTabs;
    private LinearLayout list; private ScrollView scroll;
    private TextView title, descTitle, descBody, clock, cardName;
    private ImageView cardIcon; private TextView[] statVals = new TextView[3];
    private int index = 0;
    private final List<View> rows = new ArrayList<>();
    private List<View> appsRows; // cached Applications blade rows (see showBlade)
    private static final android.view.animation.Interpolator DECEL = new android.view.animation.DecelerateInterpolator(1.6f);
    private View pill; private FrameLayout spine; private Ui.VText spineLabel;

    interface Act { void run(); }
    static final class Row { String t, d; AppEntry app; int glyph; Act a; Row(String t, String d, AppEntry app, int g, Act a) { this.t = t; this.d = d; this.app = app; glyph = g; this.a = a; } }

    @Override public String id() { return "blade"; }

    @Override public View build(Host h) {
        host = h; c = h.ctx();
        root = new FrameLayout(c);
        root.addView(new Backdrop(c), new FrameLayout.LayoutParams(-1, -1));
        leftTabs = new FrameLayout(c); rightTabs = new FrameLayout(c);
        root.addView(leftTabs, Ui.at(-1, -1, 0, 0));
        root.addView(rightTabs, Ui.at(-1, -1, 0, 0));

        // centre blade
        panel = new FrameLayout(c);
        GradientDrawable pg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0x5591D873, 0x3A79C95A, 0x30A6E08A});
        pg.setCornerRadius(dp(26)); pg.setStroke(dp(1.5f), 0xB3E6FFD9);
        panel.setBackground(pg);
        panel.setElevation(dp(10));
        root.addView(panel, Ui.at(dp(PANEL_W), dp(560), dp(MARGIN), dp(-24)));
        spine = new FrameLayout(c);
        GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF3C9227, 0xFF6CC24E});
        sg.setCornerRadii(new float[]{dp(26), dp(26), 0, 0, 0, 0, dp(26), dp(26)}); sg.setStroke(dp(1), 0x80E6FFD9);
        spine.setBackground(sg);
        spineLabel = new Ui.VText(c, "", 20, 0xFFF4FFEE, Ui.REG, true);
        spine.addView(spineLabel, new FrameLayout.LayoutParams(-1, -1));
        panel.addView(spine, Ui.at(dp(SPINE), -1, 0, 0));

        title = Ui.text(c, "", 25, Color.WHITE, Ui.MED);
        title.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
        panel.addView(title, Ui.at(-2, -2, dp(SPINE + 24), dp(40)));

        // profile-style card (original): name strip + tile + three live stats
        LinearLayout card = new LinearLayout(c); card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(0x3D0E3A08, 8, 0x40FFFFFF, 1));
        cardName = Ui.text(c, "ANTTUBE ONE", 15, 0xCCFFFFFF, Ui.COND);
        cardName.setPadding(dp(12), dp(5), dp(12), dp(5));
        cardName.setBackground(Ui.round(0x99102A0C, 8, 0, 0));
        card.addView(cardName, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout cr = new LinearLayout(c); cr.setPadding(dp(10), dp(8), dp(14), dp(10));
        cardIcon = new ImageView(c); cardIcon.setBackground(Ui.round(0xFFE6E36A, 3, 0x80FFFFFF, 1.5f));
        cardIcon.setPadding(dp(6), dp(6), dp(6), dp(6));
        cr.addView(cardIcon, new LinearLayout.LayoutParams(dp(62), dp(62)));
        LinearLayout stats = new LinearLayout(c); stats.setOrientation(LinearLayout.VERTICAL);
        String[] sn = {"Applications", "Sources", "Recent"};
        for (int i = 0; i < 3; i++) {
            LinearLayout sr = new LinearLayout(c);
            TextView k = Ui.text(c, sn[i], 14, 0xFFF2FFEC, Ui.REG); k.setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
            statVals[i] = Ui.text(c, "", 14, 0xFFF2FFEC, Ui.REG); statVals[i].setGravity(Gravity.END);
            statVals[i].setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
            sr.addView(k, new LinearLayout.LayoutParams(0, -2, 1)); sr.addView(statVals[i], new LinearLayout.LayoutParams(dp(60), -2));
            stats.addView(sr, Ui.lin(-1, -2, 0, i == 0 ? 0 : dp(4), 0, 0));
        }
        cr.addView(stats, Ui.lin(0, -2, dp(14), dp(2), 0, 0)); ((LinearLayout.LayoutParams) stats.getLayoutParams()).weight = 1;
        card.addView(cr);
        panel.addView(card, Ui.at(dp(350), -2, dp(SPINE + 20), dp(84)));

        // emblem (original ANTTUBE mark, not a console logo)
        panel.addView(new Emblem(c), Ui.at(dp(220), dp(110), dp(SPINE + 440), dp(76)));

        // list of blade items
        scroll = new ScrollView(c); scroll.setVerticalScrollBarEnabled(false); scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false);
        list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        panel.addView(scroll, Ui.at(dp(350), dp(236), dp(SPINE + 20), dp(212)));

        descTitle = Ui.text(c, "", 19, Color.WHITE, Ui.REG);
        descTitle.setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
        panel.addView(descTitle, Ui.at(dp(300), -2, dp(SPINE + 400), dp(222)));
        descBody = Ui.text(c, "", 15, 0xF2FFFFFF, Ui.REG);
        descBody.setSingleLine(false); descBody.setMaxLines(6); descBody.setLineSpacing(dp(3), 1f);
        descBody.setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
        panel.addView(descBody, Ui.at(dp(300), -2, dp(SPINE + 400), dp(254)));

        // tray-style pill → theme picker (always reachable, bottom of every blade)
        LinearLayout p = new LinearLayout(c); p.setGravity(Gravity.CENTER_VERTICAL);
        p.setBackground(Ui.round(0x26FFFFFF, 22, 0x80FFFFFF, 1.2f));
        View ring = new View(c); ring.setBackground(oval(0x33FFFFFF, 0x99FFFFFF));
        p.addView(ring, Ui.lin(dp(42), dp(42), dp(2), 0, dp(14), 0));
        TextView pt = Ui.text(c, "Change theme", 16, 0xF2FFFFFF, Ui.REG); pt.setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
        p.addView(pt);
        final android.graphics.drawable.Drawable pOff = p.getBackground(), pOn = Ui.round(0x66FFFFFF, 22, 0xFFFFFFFF, 2f);
        Ui.focusable(p, 1.02f, (v, has) -> v.setBackground(has ? pOn : pOff));
        Ui.click(p, () -> host.openThemePicker());
        panel.addView(p, Ui.at(dp(PANEL_W - SPINE - 50), dp(44), dp(SPINE + 22), dp(458)));
        pill = p;

        // button hints (neutral glyphs)
        clock = Ui.text(c, "", 13, 0xE6FFFFFF, Ui.REG);
        root.addView(hint("◀ ▶", "Blades"), Ui.at(-2, -2, dp(170), dp(512)));
        root.addView(hint("BACK", "Back"), Ui.at(-2, -2, dp(296), dp(512)));
        root.addView(hint("OK", "Select"), Ui.at(-2, -2, dp(700), dp(512)));
        root.addView(clock, Ui.at(-2, -2, dp(740), dp(14)));

        refreshStats();
        showBlade(0, 0);
        return root;
    }

    private View hint(String btn, String what) {
        LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL);
        TextView b = Ui.text(c, btn, 10, 0xFF1D4A14, Ui.BOLD); b.setGravity(Gravity.CENTER);
        b.setPadding(dp(7), dp(2), dp(7), dp(2)); b.setBackground(Ui.round(0xE6F2F7EE, 10, 0, 0));
        l.addView(b);
        TextView t = Ui.text(c, what, 14, 0xF2FFFFFF, Ui.REG); t.setShadowLayer(dp(1.5f), 0, dp(1), 0x66000000);
        l.addView(t, Ui.lin(-2, -2, dp(8), 0, 0, 0));
        return l;
    }

    private static GradientDrawable oval(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(fill); g.setStroke(dp(1.5f), stroke); return g;
    }

    private void refreshStats() {
        statVals[0].setText(String.valueOf(host.apps().all.size()));
        statVals[1].setText(String.valueOf(host.sys().inputs().size()));
        statVals[2].setText(String.valueOf(host.recents().size()));
    }

    private List<Row> rowsFor(int b) {
        List<Row> out = new ArrayList<>();
        AppRepo a = host.apps();
        switch (BLADES[b]) {
            case "anttube":
                for (String[] role : AppRepo.ROLES) {
                    final AppEntry e = a.byRole.get(role[0]);
                    if (e != null) out.add(new Row(e.label, roleDesc(e), e, 0, () -> host.launch(e)));
                    else if ("vhs".equals(role[0]) && a.vhsIsInsideAntTube()) {
                        final AppEntry at = a.byRole.get("anttube");
                        out.add(new Row("VHS Store", "Part of " + at.label + " (no direct link).\nOpens " + at.label + " - choose VHS Store there.", at, 0, () -> host.launch(at)));
                    } else out.add(new Row(role[1], "Not installed on this TV.\nIt appears here automatically once installed.", null, 3, null));
                }
                for (AppEntry e : a.favourites(host.recents(), 10)) if (e.role == null) out.add(new Row(e.label, roleDesc(e), e, 0, () -> host.launch(e)));
                break;
            case "apps":
                for (AppEntry e : a.all) out.add(new Row(e.label, (e.tvNative ? "TV application" : "Phone application (may need a mouse)") + "\n" + e.pkg, e, 0, () -> host.launch(e)));
                break;
            case "sources":
                TvSystem s = host.sys();
                for (final TvInputInfo in : s.inputs()) {
                    if (!in.isPassthroughInput()) continue;
                    out.add(new Row(s.inputLabel(in), TvSystem.typeName(in.getType()) + " input.\nSwitches through the TV's own input app.", null, 1, () -> s.switchToInput(in)));
                }
                final AppEntry live = a.byRole.get("livetv");
                if (live != null) out.add(new Row("Live TV", "Opens the TV's Live TV app.", live, 0, () -> host.launch(live)));
                if (out.isEmpty()) out.add(new Row("No inputs published", "This TV does not list its inputs to apps.\nUse Settings > Sources.", null, 3, null));
                break;
            case "recent":
                for (AppEntry e : a.recents(host.recents(), 12, false)) out.add(new Row(e.label, "Recently opened from ANTTUBE ONE.", e, 0, () -> host.launch(e)));
                if (out.isEmpty()) out.add(new Row("Nothing yet", "Apps you open from ANTTUBE ONE appear here.", null, 2, null));
                break;
            default:
                out.add(new Row("Sources", "HDMI inputs and Live TV.\nSwitching uses the TV's own input app.", null, 1, () -> host.openControlCenter("sources")));
                out.add(new Row("Audio", "Volume, mute, outputs, ARC/eARC status.", null, 2, () -> host.openControlCenter("audio")));
                out.add(new Row("Display", "Resolution, HDR, display & picture settings.", null, 1, () -> host.openControlCenter("display")));
                out.add(new Row("Network", "Wi-Fi / Ethernet status and settings.", null, 2, () -> host.openControlCenter("network")));
                out.add(new Row("System", "Device, memory, storage, Android settings.", null, 1, () -> host.openControlCenter("system")));
                out.add(new Row("Performance", "Measured startup, memory and frame data.", null, 2, () -> host.openControlCenter("performance")));
                out.add(new Row("Themes", "Switch between the " + dk.anttube.one.Themes.IDS.length + " ANTTUBE ONE themes.", null, 1, () -> host.openThemePicker()));
        }
        return out;
    }

    private String roleDesc(AppEntry e) {
        if (e.role == null) return "Open " + e.label + ".";
        switch (e.role) {
            case "plex": return "Your Plex library and VHS collection.\nOpens the Plex app.";
            case "anttube": return "Danish retro TV.\nOpens your installed " + e.label + ".";
            case "karinca": return "Turkish retro TV.\nOpens your installed KarıncaTube.";
            case "karli": return "Opens Karlı Ekran.";
            case "vhs": return "Your VHS Video Store.";
            default: return "Open " + e.label + ".";
        }
    }

    private void showBlade(int i, int dir) {
        index = i;
        title.setText(TITLES[i]);
        spineLabel.setText(SPINES[i]);
        float x = dp(MARGIN + i * TAB);
        buildTabs();
        list.removeAllViews(); rows.clear();
        // The Applications blade holds one row per installed app: build it once per theme session and
        // re-attach it afterwards instead of re-creating every row (and icon request) on each LEFT/RIGHT.
        // Icon loads are no longer cancelled per blade, so cached rows always finish loading their icons.
        boolean apps = "apps".equals(BLADES[i]);
        if (apps && appsRows != null) { for (View v : appsRows) { list.addView(v); rows.add(v); } }
        else {
            for (Row r : rowsFor(i)) addRow(r);
            if (apps) appsRows = new ArrayList<>(rows);
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panel.getLayoutParams();
        lp.leftMargin = (int) x; panel.setLayoutParams(lp);
        if (dir != 0) { // classic blade swing: the new blade slides in from the side it came from
            panel.setTranslationX(dp(90) * dir); panel.setAlpha(.4f);
            // withLayer(): the translucent, elevated panel is drawn into a GPU layer once and then only
            // moved/faded; without it the alpha fade forces an offscreen pass of the whole panel every frame.
            panel.animate().translationX(0).alpha(1f).setDuration(220).setInterpolator(DECEL).withLayer().start();
        }
        scroll.scrollTo(0, 0);
        if (!rows.isEmpty()) rows.get(0).requestFocus(); else pill.requestFocus();
    }

    private void addRow(final Row r) {
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), 0, dp(10), 0);
        ImageView ic = new ImageView(c);
        if (r.app != null) host.icons().into(ic, r.app, IconCache.ICON, dp(28), dp(28));
        else { ic.setImageDrawable(new Glyph(r.glyph)); }
        row.addView(ic, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView t = Ui.text(c, r.t, 17, r.a == null ? 0x99FFFFFF : 0xFFFFFFFF, Ui.REG);
        t.setShadowLayer(dp(1.5f), 0, dp(1), 0x55000000);
        row.addView(t, Ui.lin(-1, -2, dp(18), 0, 0, 0));
        final android.graphics.drawable.Drawable[] bg = {rowBg(false), null}; // [off, on] built once per row
        row.setBackground(bg[0]);
        row.setFocusable(true);
        row.setOnFocusChangeListener((v, has) -> {
            if (has && bg[1] == null) bg[1] = rowBg(true);
            v.setBackground(has ? bg[1] : bg[0]);
            t.setTextColor(has ? 0xFF16400D : r.a == null ? 0x99FFFFFF : 0xFFFFFFFF); // white on the near-white focus bar was unreadable
            t.setShadowLayer(has ? 0 : dp(1.5f), 0, has ? 0 : dp(1), 0x55000000);
            if (has) { descTitle.setText(r.t); descBody.setText(r.d); if (r.app != null) host.icons().into(cardIcon, r.app, IconCache.ICON, dp(50), dp(50)); else cardIcon.setImageDrawable(new Glyph(r.glyph)); }
        });
        row.setOnClickListener(v -> { if (r.a != null) r.a.run(); });
        list.addView(row, new LinearLayout.LayoutParams(-1, dp(39)));
        rows.add(row);
    }

    private android.graphics.drawable.Drawable rowBg(boolean focused) {
        if (focused) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xCCF4FFE9, 0x99D7F7C4});
            g.setCornerRadius(dp(4)); g.setStroke(dp(1.5f), 0xFFFFFFFF); return g;
        }
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{new BottomRule()});
    }

    private void buildTabs() {
        leftTabs.removeAllViews(); rightTabs.removeAllViews();
        for (int b = 0; b < index; b++) {          // passed blades stack on the left, nearest on top
            View t = tab(SPINES[b], 0, b == index - 1);
            leftTabs.addView(t, Ui.at(dp(TAB + 26), dp(560), dp(MARGIN + b * TAB - 26), dp(-12)));
        }
        for (int b = BLADES.length - 1; b > index; b--) { // upcoming blades on the right, nearest on top
            int slot = b - index - 1;
            View t = tab(SPINES[b], 0, false);
            rightTabs.addView(t, Ui.at(dp(TAB + 26), dp(560), dp(MARGIN + index * TAB + PANEL_W + slot * TAB - 6), dp(-12)));
        }
    }

    private View tab(String label, int color, boolean green) {
        FrameLayout f = new FrameLayout(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                green ? new int[]{0xFF2F7F1E, 0xFF5DB33F, 0xFF8BD46B} : new int[]{0xFF8E9792, SILVER, 0xFFF4F6F5});
        g.setCornerRadius(dp(24)); g.setStroke(dp(1), 0x99FFFFFF);
        f.setBackground(g);
        FrameLayout.LayoutParams vl = new FrameLayout.LayoutParams(dp(TAB), -1, android.view.Gravity.END);
        f.addView(new Ui.VText(c, label, 17, green ? 0xFFF4FFEE : 0xFF5A625E, Ui.REG, true), vl);
        f.setAlpha(green ? 1f : .92f);
        return f;
    }

    @Override public void focusDefault() { if (!rows.isEmpty()) rows.get(0).requestFocus(); else pill.requestFocus(); }

    @Override public boolean onKey(int code, KeyEvent e) {
        View f = root.findFocus();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: if (index > 0) showBlade(index - 1, -1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (index < BLADES.length - 1) showBlade(index + 1, 1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (f != null && !rows.isEmpty() && f == rows.get(rows.size() - 1)) { pill.requestFocus(); return true; }
                return f == pill;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (f == pill && !rows.isEmpty()) { rows.get(rows.size() - 1).requestFocus(); return true; }
                return !rows.isEmpty() && f == rows.get(0);
            case KeyEvent.KEYCODE_BACK:
                if (index != 0) { showBlade(0, -1); return true; }
                if (f != null && !rows.isEmpty() && f != rows.get(0)) { scroll.smoothScrollTo(0, 0); rows.get(0).requestFocus(); return true; }
                return false;
        }
        return false;
    }

    @Override public void tick() {
        if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        if (statVals[0] != null) refreshStats();
    }
    @Override public void release() { rows.clear(); appsRows = null; }

    // ---------- drawn artwork ----------
    static final class Backdrop extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Shader a, b, s;
        Backdrop(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            a = new LinearGradient(0, 0, w, h, new int[]{0xFF1F5E12, 0xFF4FA834, 0xFF7CC95E, 0xFF3C8E26}, null, Shader.TileMode.CLAMP);
            b = new RadialGradient(w * .62f, h * .58f, w * .45f, 0x66D9FFC7, 0x00D9FFC7, Shader.TileMode.CLAMP);
            s = new LinearGradient(0, h * .2f, w, h * .8f, new int[]{0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF}, new float[]{.3f, .5f, .7f}, Shader.TileMode.CLAMP);
        }
        android.graphics.Bitmap cache; final android.graphics.Rect dst = new android.graphics.Rect();
        @Override protected void onDraw(Canvas cv) {
            if (a == null) return;
            if (cache == null) { // rendered once at 1/4 size (RGB_565), then just scaled by the GPU
                int w = Math.max(1, getWidth() / 4), h = Math.max(1, getHeight() / 4);
                cache = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.RGB_565);
                Canvas c = new Canvas(cache); c.scale(.25f, .25f);
                p.setShader(a); c.drawPaint(p); p.setShader(b); c.drawPaint(p); p.setShader(s); c.drawPaint(p); p.setShader(null);
                p.setFilterBitmap(true);
            }
            dst.set(0, 0, getWidth(), getHeight());
            cv.drawBitmap(cache, null, dst, p);
        }
    }

    static final class BottomRule extends android.graphics.drawable.Drawable {
        final Paint p = new Paint(); BottomRule() { p.setColor(0x80E8FFE0); }
        @Override public void draw(Canvas c) { android.graphics.Rect b = getBounds(); c.drawRect(b.left, b.bottom - dp(1.5f), b.right, b.bottom, p); }
        @Override public void setAlpha(int a) {} @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Simple drawn glyphs for system rows (no icon assets). */
    static final class Glyph extends android.graphics.drawable.Drawable {
        final int kind; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int k) { kind = k; p.setColor(0xF2FFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds(); float cx = b.exactCenterX(), cy = b.exactCenterY(), r = b.width() * .36f;
            if (kind == 1) c.drawRoundRect(cx - r, cy - r * .7f, cx + r, cy + r * .7f, dp(3), dp(3), p);
            else if (kind == 2) { c.drawCircle(cx, cy, r, p); c.drawCircle(cx, cy, r * .35f, p); }
            else { c.drawCircle(cx, cy, r, p); c.drawLine(cx - r * .7f, cy + r * .7f, cx + r * .7f, cy - r * .7f, p); }
        }
        @Override public void setAlpha(int a) {} @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Original ANTTUBE emblem: chrome ring + triangle + wordmark. */
    static final class Emblem extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final Path tri = new Path();
        Emblem(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), cx = getWidth() / 2f, cy = h * .34f, r = h * .27f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFFF4F7F5, 0xFF8E9993, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, r, p);
            p.setShader(new RadialGradient(cx, cy, r * .8f, 0xFF9BE07A, 0xFF2F7A1F, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, r * .8f, p);
            p.setShader(null); p.setColor(0xFFF4FFEE);
            tri.reset(); tri.moveTo(cx, cy - r * .5f); tri.lineTo(cx + r * .48f, cy + r * .38f); tri.lineTo(cx - r * .48f, cy + r * .38f); tri.close();
            cv.drawPath(tri, p);
            p.setTextSize(h * .2f); p.setTypeface(Ui.LIGHT); p.setTextAlign(Paint.Align.CENTER);
            p.setColor(0xFFF4FFEE); p.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
            cv.drawText("ANTTUBE ONE", cx, h * .9f, p);
            p.clearShadowLayer();
        }
    }
}
