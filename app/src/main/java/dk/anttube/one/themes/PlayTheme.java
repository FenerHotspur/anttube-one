package dk.anttube.one.themes;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import dk.anttube.one.AppEntry;
import dk.anttube.one.HomeTheme;
import dk.anttube.one.Host;
import dk.anttube.one.IconCache;
import dk.anttube.one.Ui;
import java.util.ArrayList;
import java.util.List;

import static dk.anttube.one.Ui.dp;

/**
 * THEME 3 — PLAY. Cinematic layout with a circular app row, inspired by a TV UI concept shot seen on Behance.
 * Every coordinate below is a fraction of the 960×540 dp canvas.
 */
public final class PlayTheme implements HomeTheme {
    // ---- reference geometry (dp on 960×540) ----
    static final int PLAY_X = 29, PLAY_Y = 22;                 // 3.0 %, 4.1 % (cap top 5.8 %)
    static final int ROW_CY = 232;                             // 42.9 %
    static final int DOTS_CX = 68;                             // 7.1 %
    static final int DIV_L_X = 107, DIV_R_X = 852;             // 11.2 %, 88.7 %
    static final int DIV_TOP = 168;                            // 31 %
    static final int FIRST_CX = 164, PITCH = 90, ICON = 61;    // 17.1 %, 9.38 %, 6.36 %
    static final float FOCUS_SCALE = 1.22f;                    // 95 px / 78 px
    static final int LABEL_CY = 292;                           // 54 %
    static final int CHEV_CX = 891, CHEV = 44;                 // 92.8 %
    static final int HLINE_Y = 339;                            // 62.8 %
    static final int CW_X = 26, CW_CY = 371;                   // 2.7 %, 68.7 %
    static final int POSTER_Y = 408, POSTER_W = 171, POSTER_H = 96, POSTER_GAP = 19, POSTER_RIGHT = 928; // 75.6 %, 17.8 %, 96.7 %
    static final int AVATAR = 25, AVATAR_X = 897, AVATAR_Y = 24;

    private Host host; private Context c;
    private FrameLayout root;
    private LinearLayout appRow, posterRow;
    private HorizontalScrollView appScroll;
    private TextView label;
    private View dots, chev, avatar;
    private final List<View> appViews = new ArrayList<>(), posterViews = new ArrayList<>();
    private View lastApp, lastPoster;

    @Override public String id() { return "play"; }

    @Override public View build(Host h) {
        host = h; c = h.ctx();
        root = new FrameLayout(c);
        // 1. cinematic full-bleed backdrop (user image wins: files/bg_play.jpg)
        Bitmap bg = Ui.userImage(c, "bg_play.jpg", 1280);
        if (bg == null) bg = Ui.resImage(c, dk.anttube.one.R.drawable.bg_play); // original AI-generated still
        ImageView bgv = Ui.image(c, bg, ImageView.ScaleType.CENTER_CROP);
        root.addView(bgv, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new Shade(c), new FrameLayout.LayoutParams(-1, -1)); // left darkening + lower translucent panel

        // 2. PLAY heading, top-left
        TextView play = Ui.text(c, "PLAY", 58, 0xFFE9ECEE, Ui.LIGHT);
        play.setLetterSpacing(.02f);
        root.addView(play, Ui.at(-2, -2, dp(PLAY_X), dp(PLAY_Y)));

        // 3. device name + avatar tile, top-right (ANTTUBE branding). Avatar = Control Center.
        TextView dev = Ui.text(c, "ANTTUBE ONE", 9.5f, 0x99D5DCE0, android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.ITALIC));
        dev.setGravity(Gravity.END);
        root.addView(dev, Ui.at(dp(140), -2, dp(AVATAR_X - 148), dp(AVATAR_Y + 7)));
        TextView av = Ui.text(c, "A", 12, 0xFF1C2630, Ui.BOLD);
        av.setGravity(Gravity.CENTER);
        final android.graphics.drawable.Drawable avOff = Ui.round(0xCCE6EBEE, 2, 0, 0), avOn = Ui.round(0xFFFFFFFF, 2, 0xFFFFFFFF, 1.5f);
        av.setBackground(avOff);
        Ui.focusable(av, 1.25f, (v, has) -> v.setBackground(has ? avOn : avOff));
        Ui.click(av, () -> host.openControlCenter("sources"));
        root.addView(av, Ui.at(dp(AVATAR), dp(AVATAR), dp(AVATAR_X), dp(AVATAR_Y)));
        avatar = av;

        // 4. three-dot menu (left of the divider) → theme picker
        dots = new Dots(c);
        Ui.focusable(dots, 1.15f, null);
        Ui.click(dots, () -> host.openThemePicker());
        root.addView(dots, Ui.at(dp(44), dp(52), dp(DOTS_CX - 22), dp(ROW_CY - 26)));

        // 5. circular application row between the two thin vertical dividers
        root.addView(vline(), Ui.at(dp(1), dp(HLINE_Y - DIV_TOP), dp(DIV_L_X), dp(DIV_TOP)));
        root.addView(vline(), Ui.at(dp(1), dp(HLINE_Y - DIV_TOP - 10), dp(DIV_R_X), dp(DIV_TOP + 10)));
        appScroll = new HorizontalScrollView(c);
        appScroll.setHorizontalScrollBarEnabled(false);
        appScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        appScroll.setClipChildren(false); appScroll.setClipToPadding(false);
        appRow = new LinearLayout(c);
        appRow.setClipChildren(false);
        appScroll.addView(appRow);
        int rowX = FIRST_CX - PITCH / 2, rowW = DIV_R_X - 4 - rowX;
        root.addView(appScroll, Ui.at(dp(rowW), dp(110), dp(rowX), dp(ROW_CY - 55)));
        for (final AppEntry e : host.apps().favourites(host.recents(), 40)) addApp(e);
        for (AppEntry e : host.apps().all) if (!containsApp(e)) addApp(e);

        label = Ui.text(c, "", 11.5f, 0xFFE4E8EA, Ui.REG);
        label.setGravity(Gravity.CENTER);
        root.addView(label, Ui.at(dp(160), -2, 0, dp(LABEL_CY - 8)));

        // 6. ▷ more button at the right edge of the row
        chev = new Chevron(c);
        Ui.focusable(chev, 1.15f, null);
        Ui.click(chev, this::pageApps);
        root.addView(chev, Ui.at(dp(CHEV), dp(CHEV), dp(CHEV_CX - CHEV / 2), dp(ROW_CY - CHEV / 2 + 3)));

        // 7. Continue Watching + cinematic poster row
        TextView cw = Ui.text(c, "Continue Watching", 13.5f, 0xFFE3E8EB, Ui.REG);
        root.addView(cw, Ui.at(-2, -2, dp(CW_X), dp(CW_CY - 9)));
        HorizontalScrollView ps = new HorizontalScrollView(c);
        ps.setHorizontalScrollBarEnabled(false); ps.setOverScrollMode(View.OVER_SCROLL_NEVER);
        ps.setClipToPadding(false); ps.setClipChildren(false);
        posterRow = new LinearLayout(c); posterRow.setClipChildren(false);
        ps.addView(posterRow);
        root.addView(ps, Ui.at(dp(POSTER_RIGHT - CW_X), dp(POSTER_H + 16), dp(CW_X), dp(POSTER_Y - 8)));
        posterRow.setPadding(0, dp(8), 0, dp(8));
        for (AppEntry e : host.apps().recents(host.recents(), 10, true)) addPoster(e);
        if (posterViews.isEmpty()) {
            TextView none = Ui.text(c, "Apps you open from ANTTUBE ONE appear here", 11, 0x88E3E8EB, Ui.REG);
            posterRow.addView(none, Ui.lin(-2, -2, 0, dp(38), 0, 0));
        }
        return root;
    }

    private boolean containsApp(AppEntry e) { for (View v : appViews) if (v.getTag() == e) return true; return false; }

    private View vline() { View v = new View(c); v.setBackgroundColor(0x40FFFFFF); return v; }

    private void addApp(final AppEntry e) {
        final FrameLayout cell = new FrameLayout(c);
        cell.setClipChildren(false);
        final Ui.CircleIcon ic = new Ui.CircleIcon(c);
        cell.addView(ic, new FrameLayout.LayoutParams(dp(ICON + 6), dp(ICON + 6), Gravity.CENTER));
        cell.setTag(e);
        cell.setFocusable(true);
        cell.setOnFocusChangeListener((v, has) -> {
            ic.animate().cancel();
            ic.animate().scaleX(has ? FOCUS_SCALE : 1f).scaleY(has ? FOCUS_SCALE : 1f).setDuration(has ? 150 : 110).start();
            ic.ring(has);
            if (has) { lastApp = v; showLabel(v, e.label); }
        });
        cell.setOnClickListener(v -> host.launch(e));
        appRow.addView(cell, new LinearLayout.LayoutParams(dp(PITCH), dp(110)));
        appViews.add(cell);
        int px = dp(ICON);
        host.icons().load(e, IconCache.ICON, px, px, ic::set);
    }

    private void showLabel(final View cell, String text) {
        label.setText(text);
        cell.post(() -> {
            int[] a = new int[2], r = new int[2];
            cell.getLocationInWindow(a); root.getLocationInWindow(r);
            label.setTranslationX(a[0] - r[0] + cell.getWidth() / 2f - dp(80));
        });
    }

    private void addPoster(final AppEntry e) {
        final FrameLayout card = new FrameLayout(c);
        card.setTag(e);
        final ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackgroundColor(0xFF15212B);
        card.addView(img, new FrameLayout.LayoutParams(-1, -1));
        final int w = dp(POSTER_W), h = dp(POSTER_H);
        // fallback composition when the app publishes no TV banner
        final LinearLayout fb = new LinearLayout(c);
        fb.setGravity(Gravity.CENTER_VERTICAL); fb.setPadding(dp(12), 0, dp(10), 0);
        final ImageView small = new ImageView(c);
        fb.addView(small, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView t = Ui.text(c, e.label, 12, 0xFFE8ECEF, Ui.MED); t.setSingleLine(false); t.setMaxLines(2);
        fb.addView(t, Ui.lin(-1, -2, dp(10), 0, 0, 0));
        card.addView(fb, new FrameLayout.LayoutParams(-1, -1));
        host.icons().bannerOrIcon(e, w, h, dp(34), dp(34), (b, banner) -> {
            if (banner) { img.setImageBitmap(b); fb.setVisibility(View.GONE); } else small.setImageBitmap(b);
        });
        final View frame = new View(c);
        frame.setBackground(Ui.round(Color.TRANSPARENT, 1, 0xF2FFFFFF, 2));
        frame.setVisibility(View.INVISIBLE);
        card.addView(frame, new FrameLayout.LayoutParams(-1, -1));
        final View playBtn = new PlayGlyph(c);
        playBtn.setVisibility(View.INVISIBLE);
        card.addView(playBtn, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
        card.setFocusable(true);
        card.setOnFocusChangeListener((v, has) -> {
            v.animate().cancel();
            v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(has ? 150 : 110).start();
            frame.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
            playBtn.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
            v.setElevation(has ? dp(8) : 0);
            if (has) lastPoster = v;
        });
        card.setOnClickListener(v -> host.launch(e));
        posterRow.addView(card, Ui.lin(w, h, 0, 0, dp(POSTER_GAP), 0));
        posterViews.add(card);
    }

    private void pageApps() {
        int idx = lastApp == null ? 0 : appViews.indexOf(lastApp);
        int next = Math.min(appViews.size() - 1, idx + 7);
        if (next >= 0) appViews.get(next).requestFocus();
    }

    @Override public void focusDefault() {
        if (!appViews.isEmpty()) appViews.get(0).requestFocus(); else dots.requestFocus();
    }

    private boolean inApps(View f) { return f != null && f.getParent() == appRow; }
    private boolean inPosters(View f) { return f != null && f.getParent() == posterRow; }

    @Override public boolean onKey(int code, KeyEvent e) {
        View f = root.findFocus();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (inApps(f) || f == dots || f == chev) {
                    View t = lastPoster != null ? lastPoster : posterViews.isEmpty() ? null : posterViews.get(0);
                    if (t != null) { t.requestFocus(); return true; }
                    return true;
                }
                if (f == avatar) { (lastApp != null ? lastApp : appViews.isEmpty() ? dots : appViews.get(0)).requestFocus(); return true; }
                return inPosters(f); // no focus escape below the poster row
            case KeyEvent.KEYCODE_DPAD_UP:
                if (inPosters(f)) { (lastApp != null ? lastApp : dots).requestFocus(); return true; }
                if (inApps(f) || f == dots || f == chev) { avatar.requestFocus(); return true; }
                return f == avatar;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (inApps(f) && appViews.indexOf(f) == appViews.size() - 1) { chev.requestFocus(); return true; }
                if (f == chev || f == avatar) return true;
                if (inPosters(f) && posterViews.indexOf(f) == posterViews.size() - 1) return true;
                return false;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (inApps(f) && appViews.indexOf(f) == 0) { dots.requestFocus(); return true; }
                if (f == chev) { (lastApp != null ? lastApp : dots).requestFocus(); return true; }
                if (f == dots) return true;
                if (inPosters(f) && posterViews.indexOf(f) == 0) return true;
                return false;
            case KeyEvent.KEYCODE_BACK:
                if (inPosters(f) || f == avatar || f == chev || f == dots) { (lastApp != null ? lastApp : dots).requestFocus(); return true; }
                if (inApps(f) && appViews.indexOf(f) > 0) { appScroll.smoothScrollTo(0, 0); appViews.get(0).requestFocus(); return true; }
                return false;
        }
        return false;
    }

    @Override public void tick() {}
    @Override public void release() { appViews.clear(); posterViews.clear(); }

    // ---------- drawn pieces (no bitmaps) ----------
    /** Left vignette + the translucent lower panel separated by a hairline, as in the reference. */
    static final class Shade extends View {
        final Paint p = new Paint(); final Paint line = new Paint();
        Shade(Context c) { super(c); line.setColor(0x59D8E0E6); line.setStrokeWidth(Math.max(1, dp(.8f))); }
        Shader top, bottom;
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float ly = dp(HLINE_Y);
            top = new LinearGradient(0, 0, 0, ly, 0x33000000, 0x66050C12, Shader.TileMode.CLAMP);
            bottom = new LinearGradient(0, ly, 0, h, 0xD9101C26, 0xF20A131B, Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight(); float ly = dp(HLINE_Y);
            if (top == null) return;
            p.setShader(top); cv.drawRect(0, 0, w, ly, p);
            p.setShader(bottom); cv.drawRect(0, ly, w, h, p);
            p.setShader(null);
            cv.drawLine(0, ly, w * .953f, ly, line);
            line.setColor(0x26D8E0E6);
            cv.drawLine(dp(POSTER_RIGHT + 2), dp(POSTER_Y - 16), dp(POSTER_RIGHT + 2), h - dp(26), line);
            line.setColor(0x59D8E0E6);
        }
    }

    static final class Dots extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Dots(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = dp(5.5f);
            p.setColor(isFocused() ? 0xFFFFFFFF : 0xB3C9D0D5);
            cv.drawCircle(cx - dp(7), cy, r, p);
            cv.drawCircle(cx + dp(6), cy - dp(11), r, p);
            cv.drawCircle(cx + dp(6), cy + dp(11), r, p);
        }
        @Override protected void onFocusChanged(boolean f, int d, android.graphics.Rect r) { super.onFocusChanged(f, d, r); invalidate(); }
    }

    static final class Chevron extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final android.graphics.Path tri = new android.graphics.Path();
        Chevron(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - dp(2);
            p.setStyle(Paint.Style.FILL); p.setColor(isFocused() ? 0xE6FFFFFF : 0x8C8E969C);
            cv.drawCircle(cx, cy, r, p);
            p.setColor(isFocused() ? 0xFF1A2630 : 0xFF2B3238); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.6f));
            tri.reset(); tri.moveTo(cx - dp(4), cy - dp(6)); tri.lineTo(cx + dp(6), cy); tri.lineTo(cx - dp(4), cy + dp(6)); tri.close();
            cv.drawPath(tri, p);
        }
        @Override protected void onFocusChanged(boolean f, int d, android.graphics.Rect r) { super.onFocusChanged(f, d, r); invalidate(); }
    }

    static final class PlayGlyph extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final android.graphics.Path tri = new android.graphics.Path();
        PlayGlyph(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
            p.setColor(0xB3E9ECEE); cv.drawCircle(cx, cy, r, p);
            p.setColor(0xFF1B232B);
            tri.reset(); tri.moveTo(cx - r * .28f, cy - r * .4f); tri.lineTo(cx + r * .45f, cy); tri.lineTo(cx - r * .28f, cy + r * .4f); tri.close();
            cv.drawPath(tri, p);
        }
    }
}
