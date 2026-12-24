package dk.anttube.one;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

import static dk.anttube.one.Ui.dp;

/** Unified TV Control Center. Every row carries a badge saying what it really does. */
public class ControlCenterActivity extends Activity {
    static final String[] IDS = {"sources", "audio", "display", "network", "system", "performance"};
    static final String[] NAMES = {"Sources", "Audio", "Display", "Network", "System", "Performance"};
    static final int BG = 0xF20B0C0E, INK = 0xFFF0EEE9, MUTED = 0xFF8C8B88, LINE = 0xFF26272B;

    private int accent; private TvSystem sys; private AppRepo apps = new AppRepo();
    private LinearLayout nav, detail; private ScrollView detailScroll; private TextView heading;
    private final List<View> navItems = new ArrayList<>();
    private int current = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        accent = getIntent().getIntExtra("accent", 0xFFE8B04A);
        sys = new TvSystem(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        TextView t = Ui.text(this, "CONTROL CENTER", 11, accent, Ui.MED); t.setLetterSpacing(.35f);
        root.addView(t, Ui.at(-2, -2, dp(48), dp(34)));
        TextView legend = Ui.text(this, "DIRECT = done by ANTTUBE ONE · TV APP = handed to the TV's input app · SETTINGS = opens Android Settings · N/A = not available to apps", 9, MUTED, Ui.REG);
        root.addView(legend, Ui.at(dp(860), -2, dp(48), dp(510)));

        nav = new LinearLayout(this); nav.setOrientation(LinearLayout.VERTICAL);
        root.addView(nav, Ui.at(dp(200), -2, dp(40), dp(80)));
        for (int i = 0; i < IDS.length; i++) {
            final int idx = i;
            TextView n = Ui.text(this, NAMES[i], 17, MUTED, Ui.LIGHT);
            n.setPadding(dp(12), dp(9), dp(12), dp(9));
            Ui.focusable(n, 1.0f, (v, has) -> {
                ((TextView) v).setTextColor(has ? 0xFF0B0C0E : idx == current ? INK : MUTED);
                v.setBackground(has ? Ui.round(INK, 6, 0, 0) : idx == current ? Ui.round(0x14FFFFFF, 6, 0, 0) : null);
                if (has && idx != current) show(idx);
            });
            Ui.click(n, () -> focusDetail());
            nav.addView(n, Ui.lin(-1, -2, 0, 0, 0, dp(4)));
            navItems.add(n);
        }
        View div = new View(this); div.setBackgroundColor(LINE);
        root.addView(div, Ui.at(dp(1), dp(400), dp(262), dp(80)));

        heading = Ui.text(this, "", 26, INK, Ui.LIGHT);
        root.addView(heading, Ui.at(-2, -2, dp(290), dp(76)));
        detailScroll = new ScrollView(this); detailScroll.setVerticalScrollBarEnabled(false); detailScroll.setClipToPadding(false);
        detail = new LinearLayout(this); detail.setOrientation(LinearLayout.VERTICAL);
        detail.setPadding(0, dp(4), dp(8), dp(20));
        detailScroll.addView(detail);
        root.addView(detailScroll, Ui.at(dp(630), dp(380), dp(290), dp(120)));

        setContentView(root);
        String want = getIntent().getStringExtra("section");
        int start = 0; for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(want)) start = i;
        show(start);
        navItems.get(start).requestFocus();
        // Reading every app name takes long on a weak TV: do it after the screen is up (only Sources needs it)
        final android.content.Context app = getApplicationContext();
        Bg.run(() -> {
            final AppRepo r = AppRepo.load(app);
            Bg.MAIN.post(() -> { if (isDestroyed()) return; apps = r; if ("sources".equals(IDS[current])) refresh(); });
        });
    }

    /** Rebuilds the open section and keeps the focused row. */
    private void refresh() {
        View f = getCurrentFocus(); int pos = f == null ? -1 : detail.indexOfChild(f);
        show(current);
        if (pos >= 0 && detail.getChildCount() > 0) detail.getChildAt(Math.min(pos, detail.getChildCount() - 1)).requestFocus();
    }

    private void show(int idx) {
        current = idx;
        for (int i = 0; i < navItems.size(); i++) {
            View v = navItems.get(i);
            if (!v.isFocused()) { ((TextView) v).setTextColor(i == idx ? INK : MUTED); v.setBackground(i == idx ? Ui.round(0x14FFFFFF, 6, 0, 0) : null); }
        }
        heading.setText(NAMES[idx]);
        detail.removeAllViews();
        detailScroll.scrollTo(0, 0);
        List<TvSystem.Item> items;
        switch (IDS[idx]) {
            case "sources": items = sys.sources(apps); break;
            case "audio": items = sys.audio(); break;
            case "display": items = sys.display(); break;
            case "network": items = sys.network(); break;
            case "system": items = sys.system(); break;
            default:
                Perf.I.sampleMemory(this);
                items = new ArrayList<>();
                for (String line : Perf.I.report().split("\n")) {
                    int c = line.indexOf(':');
                    items.add(new TvSystem.ItemPublic(line.substring(0, c), line.substring(c + 1).trim()).item());
                }
                items.add(new TvSystem.ItemPublic("Raw log", "adb logcat -s ANTTUBE_PERF").item());
        }
        for (TvSystem.Item it : items) detail.addView(row(it));
    }

    private View row(final TvSystem.Item it) {
        LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(10), dp(14), dp(10));
        r.setBackground(Ui.round(0x0AFFFFFF, 8, LINE, 1));
        LinearLayout txt = new LinearLayout(this); txt.setOrientation(LinearLayout.VERTICAL);
        final TextView a = Ui.text(this, it.title, 14, it.kind == TvSystem.Kind.NONE ? MUTED : INK, Ui.REG);
        TextView b = Ui.text(this, it.value, 11, MUTED, Ui.REG); b.setSingleLine(false); b.setMaxLines(3);
        txt.addView(a); txt.addView(b, Ui.lin(-1, -2, 0, dp(3), 0, 0));
        r.addView(txt, new LinearLayout.LayoutParams(0, -2, 1));
        String badge; int bc;
        switch (it.kind) {
            case DIRECT: badge = "DIRECT"; bc = accent; break;
            case TV_APP: badge = "TV APP"; bc = 0xFF6FB7FF; break;
            case SETTINGS: badge = "SETTINGS"; bc = 0xFFB9B6AE; break;
            case NONE: badge = "N/A"; bc = 0xFF6A6966; break;
            default: badge = "INFO"; bc = 0xFF6A6966;
        }
        TextView bd = Ui.text(this, badge, 9, bc, Ui.MED); bd.setLetterSpacing(.15f);
        bd.setPadding(dp(8), dp(3), dp(8), dp(3)); bd.setBackground(Ui.round(0, 10, bc, 1));
        r.addView(bd, Ui.lin(-2, -2, dp(12), 0, 0, 0));
        // every row is focusable so the remote can read it; only real actions do something
        Ui.focusable(r, 1.0f, (v, has) -> v.setBackground(Ui.round(has ? 0x1FFFFFFF : 0x0AFFFFFF, 8, has ? accent : LINE, has ? 1.5f : 1)));
        r.setOnClickListener(v -> {
            if (it.action != null) { it.action.run(); if (it.kind == TvSystem.Kind.DIRECT) refreshSoon(); }
            else if (it.kind == TvSystem.Kind.NONE) Toast.makeText(this, "Not available to apps on this TV", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams lp = Ui.lin(-1, -2, 0, 0, 0, dp(8));
        r.setLayoutParams(lp);
        return r;
    }

    private void refreshSoon() {
        detail.postDelayed(() -> {
            View f = getCurrentFocus(); int pos = f == null ? 0 : detail.indexOfChild(f);
            show(current);
            if (pos >= 0 && pos < detail.getChildCount()) detail.getChildAt(pos).requestFocus();
        }, 250);
    }

    private void focusDetail() { if (detail.getChildCount() > 0) detail.getChildAt(0).requestFocus(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getAction() == KeyEvent.ACTION_DOWN) Perf.I.onKey(); return super.dispatchKeyEvent(e); }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        View f = getCurrentFocus();
        boolean inNav = f != null && f.getParent() == nav;
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT && inNav) { focusDetail(); return true; }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT && !inNav) { navItems.get(current).requestFocus(); return true; }
        if ((code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) && f != null) {
            View n = f.focusSearch(code == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : View.FOCUS_DOWN);
            if (n == null || n.getParent() != f.getParent()) return true; // never jump between columns vertically
        }
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT && !inNav) return true;
        return super.onKeyDown(code, e);
    }

    @Override public void onBackPressed() {
        View f = getCurrentFocus();
        if (f != null && f.getParent() == detail) { navItems.get(current).requestFocus(); return; }
        super.onBackPressed();
        overridePendingTransition(0, 0);
    }

    private boolean resumed;
    @Override protected void onResume() { super.onResume(); if (!resumed) { resumed = true; return; } if (detail.getChildCount() > 0 && !"performance".equals(IDS[current])) { View f = getCurrentFocus(); boolean d = f != null && f.getParent() == detail; int p = d ? detail.indexOfChild(f) : -1; show(current); if (p >= 0 && p < detail.getChildCount()) detail.getChildAt(p).requestFocus(); } }
}
