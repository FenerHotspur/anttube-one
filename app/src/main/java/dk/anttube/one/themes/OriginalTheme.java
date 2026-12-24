package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
import dk.anttube.one.Ui;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 1 — ANTTUBE ORIGINAL. Charcoal/black surfaces, one restrained brass accent,
 * editorial hierarchy: wordmark → selected title → rows. Motion = 140 ms scale + accent rule only.
 */
public final class OriginalTheme implements HomeTheme {
    static final int BG = 0xFF0C0D0F, SURFACE = 0xFF16171A, LINE = 0xFF25272B, INK = 0xFFF2EFE8, MUTED = 0xFF8A8A90, ACC = 0xFFE8B04A;

    private Host host; private Context c; private FrameLayout root;
    private TextView heroTitle, heroSub, heroKicker, clock, date;
    private final List<TileRow> rows = new ArrayList<>();
    private final List<View> blocks = new ArrayList<>();
    private LinearLayout rowsBox;
    private final List<View> topButtons = new ArrayList<>();
    private int rowIndex = 0;

    @Override public String id() { return "original"; }

    @Override public View build(Host h) {
        host = h; c = h.ctx();
        root = new FrameLayout(c);
        root.setBackgroundColor(BG);
        View band = new View(c); band.setBackgroundColor(0xFF111215);
        root.addView(band, Ui.at(-1, dp(320), 0, dp(222)));

        // top bar
        LinearLayout brand = new LinearLayout(c); brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.addView(new Mark(c), new LinearLayout.LayoutParams(dp(16), dp(14)));
        TextView wm = Ui.text(c, "ANTTUBE", 13, INK, Ui.MED); wm.setLetterSpacing(.42f);
        brand.addView(wm, Ui.lin(-2, -2, dp(12), 0, 0, 0));
        TextView one = Ui.text(c, "ONE", 13, ACC, Ui.LIGHT); one.setLetterSpacing(.42f);
        brand.addView(one, Ui.lin(-2, -2, dp(4), 0, 0, 0));
        root.addView(brand, Ui.at(-2, -2, dp(56), dp(34)));

        LinearLayout right = new LinearLayout(c); right.setGravity(Gravity.CENTER_VERTICAL);
        right.addView(topButton("Control Center", () -> host.openControlCenter("sources")));
        right.addView(topButton("Themes", () -> host.openThemePicker()), Ui.lin(-2, -2, dp(10), 0, dp(22), 0));
        LinearLayout cl = new LinearLayout(c); cl.setOrientation(LinearLayout.VERTICAL); cl.setGravity(Gravity.END);
        clock = Ui.text(c, "", 20, INK, Ui.LIGHT); date = Ui.text(c, "", 9.5f, MUTED, Ui.REG); date.setLetterSpacing(.15f);
        cl.addView(clock); cl.addView(date, Ui.lin(-2, -2, 0, dp(3), 0, 0));
        right.addView(cl);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        rlp.topMargin = dp(26); rlp.rightMargin = dp(56);
        root.addView(right, rlp);

        // hero
        heroKicker = Ui.text(c, "SELECTED", 9.5f, ACC, Ui.MED); heroKicker.setLetterSpacing(.3f);
        root.addView(heroKicker, Ui.at(-2, -2, dp(56), dp(98)));
        heroTitle = Ui.text(c, "", 40, INK, Ui.LIGHT);
        root.addView(heroTitle, Ui.at(dp(700), -2, dp(54), dp(114)));
        heroSub = Ui.text(c, "", 12, MUTED, Ui.REG);
        root.addView(heroSub, Ui.at(dp(700), -2, dp(56), dp(172)));

        // rows: Integrated · Favourites · All applications (vertical carousel, 2 rows visible)
        rowsBox = new LinearLayout(c); rowsBox.setOrientation(LinearLayout.VERTICAL); rowsBox.setClipChildren(false);
        root.addView(rowsBox, Ui.at(-1, dp(900), 0, dp(236))); // tall on purpose: with wrap_content the box stops at the screen edge and the lower rows were focusable but never drawn
        List<AppEntry> integ = new ArrayList<>();
        for (String[] role : dk.anttube.one.AppRepo.ROLES) { AppEntry e = host.apps().byRole.get(role[0]); if (e != null) integ.add(e); }
        AppEntry live = host.apps().byRole.get("livetv"); if (live != null) integ.add(live);
        if (!integ.isEmpty()) addRow("Integrated", integ, 176, 99);
        List<AppEntry> fav = new ArrayList<>();
        for (AppEntry e : host.apps().favourites(host.recents(), 20)) if (!integ.contains(e)) fav.add(e);
        if (!fav.isEmpty()) addRow("Favourites", fav, 176, 99); // an empty row would trap the remote
        addRow("All applications · " + host.apps().all.size(), new ArrayList<>(host.apps().all), 128, 72);
        tick();
        return root;
    }

    private View topButton(String label, Runnable r) {
        TextView t = Ui.text(c, label, 11, MUTED, Ui.MED);
        t.setLetterSpacing(.12f);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        final android.graphics.drawable.Drawable off = Ui.round(0, 14, LINE, 1), on = Ui.round(INK, 14, INK, 1);
        t.setBackground(off);
        Ui.focusable(t, 1.04f, (v, has) -> {
            ((TextView) v).setTextColor(has ? BG : MUTED);
            v.setBackground(has ? on : off);
        });
        Ui.click(t, r);
        topButtons.add(t);
        return t;
    }

    private void addRow(String title, List<AppEntry> apps, int w, int h) {
        LinearLayout block = new LinearLayout(c); block.setOrientation(LinearLayout.VERTICAL); block.setClipChildren(false);
        TextView t = Ui.text(c, title.toUpperCase(Locale.ROOT), 10, MUTED, Ui.MED); t.setLetterSpacing(.25f);
        block.addView(t, Ui.lin(-2, -2, dp(56), 0, 0, dp(2)));
        TileRow row = new TileRow(c);
        row.strip.setPadding(dp(56), dp(8), dp(56), dp(14));
        for (AppEntry e : apps) row.add(tile(e, w, h), Ui.lin(dp(w), dp(h), 0, 0, dp(16), 0));
        block.addView(row.scroll, new LinearLayout.LayoutParams(-1, dp(h + 24)));
        rowsBox.addView(block, new LinearLayout.LayoutParams(-1, -2));
        blocks.add(block);
        rows.add(row);
    }

    /** Keep the focused row in view: rows above slide up, hero fades so nothing overlaps. */
    private void reveal(int r) {
        float ty = 0;
        for (int i = 0; i < Math.max(0, r - 1); i++) ty -= blocks.get(i).getHeight();
        rowsBox.animate().translationY(ty).setDuration(200).start();
        float heroA = r >= 2 ? 0f : 1f;
        heroTitle.animate().alpha(heroA).setDuration(160).start(); heroSub.animate().alpha(heroA).setDuration(160).start(); heroKicker.animate().alpha(heroA).setDuration(160).start();
    }

    private View tile(final AppEntry e, int w, int h) {
        final FrameLayout f = new FrameLayout(c);
        final android.graphics.drawable.Drawable off = Ui.round(SURFACE, 6, LINE, 1), on = Ui.round(SURFACE, 6, 0x66F2EFE8, 1);
        f.setBackground(off);
        f.setClipToOutline(true);
        final ImageView img = new ImageView(c); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(img, new FrameLayout.LayoutParams(-1, -1));
        final ImageView ic = new ImageView(c);
        int is = dp(h * .42f);
        f.addView(ic, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        host.icons().bannerOrIcon(e, dp(w), dp(h), is, is, (b, banner) -> {
            if (banner) { img.setImageBitmap(b); ic.setVisibility(View.GONE); } else ic.setImageBitmap(b);
        });
        final View rule = new View(c); rule.setBackgroundColor(ACC); rule.setVisibility(View.INVISIBLE);
        f.addView(rule, new FrameLayout.LayoutParams(-1, dp(2.5f), Gravity.BOTTOM));
        Ui.focusable(f, 1.07f, (v, has) -> {
            rule.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
            v.setBackground(has ? on : off);
            v.setElevation(has ? dp(10) : 0);
            if (has) { heroTitle.setText(e.label); heroSub.setText(sub(e)); heroKicker.setText(e.role != null ? "INTEGRATED" : e.tvNative ? "TV APPLICATION" : "APPLICATION"); }
        });
        Ui.click(f, () -> host.launch(e));
        return f;
    }

    private String sub(AppEntry e) {
        if ("plex".equals(e.role)) return "Plex · your library and VHS collection";
        if ("anttube".equals(e.role)) return e.label + " · opens your installed app, untouched";
        if ("karinca".equals(e.role)) return "KarıncaTube · opens your installed app, untouched";
        return e.pkg;
    }

    @Override public void focusDefault() { rowIndex = 0; if (!rows.isEmpty() && rows.get(0).focus()) return; if (!topButtons.isEmpty()) topButtons.get(0).requestFocus(); }

    private int rowOf(View f) { for (int i = 0; i < rows.size(); i++) if (rows.get(i).owns(f)) return i; return -1; }

    @Override public boolean onKey(int code, KeyEvent e) {
        View f = root.findFocus(); int r = rowOf(f);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (r >= 0 && r < rows.size() - 1) { reveal(r + 1); rows.get(r + 1).focus(); return true; }
                if (topButtons.contains(f)) { reveal(0); rows.get(0).focus(); return true; }
                return r == rows.size() - 1;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (r > 0) { reveal(r - 1); rows.get(r - 1).focus(); return true; }
                if (r == 0) { topButtons.get(topButtons.size() - 1).requestFocus(); return true; }
                return topButtons.contains(f);
            case KeyEvent.KEYCODE_DPAD_LEFT: return r >= 0 && rows.get(r).isFirst(f) || f == topButtons.get(0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return r >= 0 && rows.get(r).isLast(f) || f == topButtons.get(topButtons.size() - 1);
            case KeyEvent.KEYCODE_BACK:
                if (r > 0 || topButtons.contains(f)) { reveal(0); rows.get(0).focus(); return true; }
                if (r == 0 && !rows.get(0).isFirst(f)) { rows.get(0).home(); return true; }
                return false;
        }
        return false;
    }

    @Override public void tick() {
        if (clock == null) return;
        Date d = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(d));
        date.setText(new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(d).toUpperCase(Locale.getDefault()));
    }
    @Override public void release() { rows.clear(); topButtons.clear(); }

    static final class Mark extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final Path t = new Path();
        Mark(Context c) { super(c); p.setColor(ACC); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(); t.reset(); t.moveTo(w / 2, 0); t.lineTo(w, h); t.lineTo(0, h); t.close(); cv.drawPath(t, p);
        }
    }
}
