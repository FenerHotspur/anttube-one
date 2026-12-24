package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.tv.TvInputInfo;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import dk.anttube.one.AppEntry;
import dk.anttube.one.HomeTheme;
import dk.anttube.one.Host;
import dk.anttube.one.IconCache;
import dk.anttube.one.TvSystem;
import dk.anttube.one.Ui;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 5 — SIGNAL. Industrial control instrument: charcoal, chamfered panels,
 * monospace readouts, one orange signal colour. Live data comes from TvSystem (public APIs).
 */
public final class SignalTheme implements HomeTheme {
    static final int BG = 0xFF111111, PANEL = 0xFF1A1A1A, EDGE = 0xFF2E2E2E, ORANGE = 0xFFFF6A1A, INK = 0xFFE8E6E1, DIM = 0xFF7A7873;

    private Host host; private Context c; private FrameLayout root;
    private LinearLayout status; private TextView clock, header;
    private final List<View> tiles = new ArrayList<>();
    private View first;

    @Override public String id() { return "signal"; }

    @Override public View build(Host h) {
        host = h; c = h.ctx();
        root = new FrameLayout(c); root.setBackgroundColor(BG);
        root.addView(new Grid(c), new FrameLayout.LayoutParams(-1, -1));

        header = Ui.text(c, "ANTTUBE // SIGNAL", 11, ORANGE, Ui.MONO); header.setLetterSpacing(.2f);
        root.addView(header, Ui.at(-2, -2, dp(40), dp(26)));
        clock = Ui.text(c, "", 22, INK, Ui.MONO);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); clp.rightMargin = dp(40); clp.topMargin = dp(18);
        root.addView(clock, clp);

        // left: live status readout
        status = new LinearLayout(c); status.setOrientation(LinearLayout.VERTICAL);
        status.setPadding(dp(16), dp(14), dp(16), dp(14));
        status.setBackground(new Ui.Chamfer(PANEL, EDGE, 14, 1));
        root.addView(status, Ui.at(dp(250), dp(452), dp(40), dp(62)));

        int x0 = 310, y = 62;
        y = section("SOURCES", x0, y);
        List<View> src = new ArrayList<>();
        int hdmi = 0;
        for (final TvInputInfo in : host.sys().inputs()) {
            if (!in.isPassthroughInput()) continue;
            if (in.getType() == TvInputInfo.TYPE_HDMI) hdmi++;
            src.add(tile(host.sys().inputLabel(in).toUpperCase(Locale.ROOT), TvSystem.typeName(in.getType()) + " · VIA TV APP", true, () -> host.sys().switchToInput(in)));
        }
        if (hdmi == 0) for (int n = 1; n <= 3; n++)
            src.add(tile("HDMI " + n, "NOT EXPOSED · SEE CTRL", false, () -> host.openControlCenter("sources")));
        final AppEntry live = host.apps().byRole.get("livetv");
        src.add(tile("LIVE TV", live != null ? "VIA TV APP" : "NOT FOUND", live != null, () -> { if (live != null) host.launch(live); else host.openControlCenter("sources"); }));
        y = grid(src, x0, y, 4);

        y = section("CONTROL", x0, y + 10);
        List<View> ctl = new ArrayList<>();
        String[][] secs = {{"AUDIO", "audio", "VOL · ARC · OUT"}, {"DISPLAY", "display", "MODE · HDR"}, {"NETWORK", "network", "WI-FI · ETH"},
                {"SYSTEM", "system", "DEVICE · STORAGE"}, {"PERFORMANCE", "performance", "MEASURED"}, };
        for (String[] s : secs) ctl.add(tile(s[0], s[2], true, () -> host.openControlCenter(s[1])));
        ctl.add(tile("THEMES", dk.anttube.one.Themes.IDS.length + " INSTALLED", true, () -> host.openThemePicker()));
        y = grid(ctl, x0, y, 4);

        y = section("APPLICATIONS", x0, y + 10);
        LinearLayout apps = new LinearLayout(c);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false); hs.setOverScrollMode(View.OVER_SCROLL_NEVER); hs.setClipToPadding(false);
        hs.addView(apps); apps.setPadding(0, dp(4), dp(40), dp(4));
        for (AppEntry e : host.apps().favourites(host.recents(), 30)) apps.addView(appTile(e), Ui.lin(dp(52), dp(52), 0, 0, dp(10), 0));
        root.addView(hs, Ui.at(dp(960 - x0), dp(62), dp(x0), dp(y)));

        tick();
        return root;
    }

    private int section(String name, int x, int y) {
        LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL);
        View sq = new View(c); sq.setBackgroundColor(ORANGE);
        l.addView(sq, new LinearLayout.LayoutParams(dp(6), dp(6)));
        TextView t = Ui.text(c, name, 10, DIM, Ui.MONO); t.setLetterSpacing(.25f);
        l.addView(t, Ui.lin(-2, -2, dp(8), 0, 0, 0));
        View rule = new View(c); rule.setBackgroundColor(EDGE);
        l.addView(rule, Ui.lin(0, dp(1), dp(12), 0, 0, 0)); ((LinearLayout.LayoutParams) rule.getLayoutParams()).weight = 1;
        root.addView(l, Ui.at(dp(960 - 40 - x), -2, dp(x), dp(y)));
        return y + 20;
    }

    private int grid(List<View> v, int x, int y, int cols) {
        int w = 142, hgt = 62, gap = 10;
        for (int i = 0; i < v.size(); i++)
            root.addView(v.get(i), Ui.at(dp(w), dp(hgt), dp(x + (i % cols) * (w + gap)), dp(y + (i / cols) * (hgt + gap))));
        return y + ((v.size() + cols - 1) / cols) * (hgt + gap);
    }

    private View tile(String label, String sub, boolean live, Runnable r) {
        LinearLayout t = new LinearLayout(c); t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), dp(10), dp(10), dp(8));
        final Ui.Chamfer bg = new Ui.Chamfer(PANEL, EDGE, 10, 1); t.setBackground(bg);
        final TextView a = Ui.text(c, label, 12.5f, live ? INK : DIM, Ui.MONO);
        final TextView b = Ui.text(c, sub, 8.5f, DIM, Ui.MONO); b.setLetterSpacing(.08f);
        View dot = new View(c); dot.setBackgroundColor(live ? ORANGE : EDGE);
        t.addView(dot, new LinearLayout.LayoutParams(dp(14), dp(2)));
        t.addView(a, Ui.lin(-1, -2, 0, dp(8), 0, 0)); t.addView(b, Ui.lin(-1, -2, 0, dp(5), 0, 0));
        Ui.focusable(t, 1.04f, (v, has) -> { bg.stroke(has ? ORANGE : EDGE, has ? 2 : 1); a.setTextColor(has ? ORANGE : live ? INK : DIM); });
        Ui.click(t, r);
        tiles.add(t);
        if (first == null) first = t;
        return t;
    }

    private View appTile(final AppEntry e) {
        FrameLayout f = new FrameLayout(c);
        final Ui.Chamfer bg = new Ui.Chamfer(PANEL, EDGE, 8, 1); f.setBackground(bg);
        ImageView ic = new ImageView(c);
        f.addView(ic, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        host.icons().into(ic, e, IconCache.ICON, dp(32), dp(32));
        Ui.focusable(f, 1.1f, (v, has) -> { bg.stroke(has ? ORANGE : EDGE, has ? 2 : 1); header.setText(has ? "ANTTUBE // " + e.label.toUpperCase(Locale.ROOT) : "ANTTUBE // SIGNAL"); });
        Ui.click(f, () -> host.launch(e));
        tiles.add(f);
        return f;
    }

    private static final String[] RO_KEYS = {"DEVICE", "ANDROID", "OUTPUT", "HDR", "NETWORK", "IP", "MEMORY", "STORAGE"};
    private final TextView[] roVals = new TextView[RO_KEYS.length];
    private boolean released; private int tickGen;

    private void readout(int i, String k, String v) {
        TextView a = Ui.text(c, k, 8.5f, ORANGE, Ui.MONO); a.setLetterSpacing(.2f);
        TextView b = Ui.text(c, v, 11, INK, Ui.MONO); b.setSingleLine(false); b.setMaxLines(2);
        status.addView(a, Ui.lin(-1, -2, 0, status.getChildCount() == 0 ? 0 : dp(12), 0, 0));
        status.addView(b, Ui.lin(-1, -2, 0, dp(4), 0, 0));
        roVals[i] = b;
    }

    /** The eight live values. Several binder calls (display modes, network, memory, storage). */
    private static String[] readValues(TvSystem s) {
        List<TvSystem.Item> sys = s.system(), disp = s.display(), net = s.network();
        return new String[]{sys.get(0).value, sys.get(1).value, disp.get(0).value, disp.get(3).value,
                net.get(0).value, net.get(3).value, sys.get(2).value, sys.get(3).value};
    }

    private void apply(String[] v) {
        if (roVals[0] == null) { for (int i = 0; i < v.length; i++) readout(i, RO_KEYS[i], v[i]); return; }
        // update in place: no remove/re-add of 16 views and no relayout of the panel when nothing changed
        for (int i = 0; i < v.length; i++) { String nv = v[i] == null ? "" : v[i]; if (!nv.contentEquals(roVals[i].getText())) roVals[i].setText(nv); }
    }

    @Override public void tick() {
        if (clock == null) return;
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        final TvSystem s = host.sys();
        if (roVals[0] == null) { apply(readValues(s)); return; } // first build: same first frame as before
        final int gen = ++tickGen;
        dk.anttube.one.Bg.run(() -> {                        // minute / resume refresh: off the UI thread
            final String[] v;
            try { v = readValues(s); } catch (Throwable t) { return; }
            dk.anttube.one.Bg.MAIN.post(() -> { if (!released && gen == tickGen) apply(v); });
        });
    }

    @Override public void focusDefault() { if (first != null) first.requestFocus(); }

    @Override public boolean onKey(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK) { View f = root.findFocus(); if (f != first && first != null) { first.requestFocus(); return true; } }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) { View f = root.findFocus(); View n = f == null ? null : f.focusSearch(View.FOCUS_LEFT); return n == null; }
        return false;
    }

    @Override public void release() { released = true; tiles.clear(); }

    /** Faint engineering grid, drawn once per invalidate (static screen). */
    static final class Grid extends View {
        final Paint p = new Paint(); Grid(Context c) { super(c); p.setColor(0x0DFFFFFF); }
        @Override protected void onDraw(Canvas cv) {
            int step = dp(24);
            for (int x = 0; x < getWidth(); x += step) cv.drawLine(x, 0, x, getHeight(), p);
            for (int y = 0; y < getHeight(); y += step) cv.drawLine(0, y, getWidth(), y, p);
        }
    }
}
