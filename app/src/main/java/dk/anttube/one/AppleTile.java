package dk.anttube.one;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import static dk.anttube.one.Ui.dp;

/**
 * One uniform tvOS-inspired app tile used by Glass and the App Switcher: the app's OWN icon
 * (never redrawn; brand logos stay the brands'), clipped to a rounded square, centred on a plate
 * tinted from the icon's colour, with a soft top sheen and a hairline rim. Every app gets the same
 * shape, proportions and finish, so the screen reads as one family.
 * Cost: one icon decode (shared cache), three drawables, no bitmaps of its own, no shadows.
 */
public final class AppleTile {
    private AppleTile() {}

    public interface Tint { void on(int plateColor); }

    /** @param w @param h tile size in px. tint may be null. */
    public static FrameLayout make(Context c, IconCache icons, AppEntry e, int w, int h, Tint tint) {
        final FrameLayout f = new FrameLayout(c);
        final float r = Math.max(dp(8), h * .16f);
        final GradientDrawable plate = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF3B404C, 0xFF20242C});
        plate.setCornerRadius(r);
        f.setBackground(plate);
        f.setClipToOutline(true);

        final int is = Math.round(Math.min(h * .56f, w * .5f));
        final ImageView ic = new ImageView(c);
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        GradientDrawable squircle = new GradientDrawable(); squircle.setColor(Color.TRANSPARENT); squircle.setCornerRadius(is * .23f);
        ic.setBackground(squircle); ic.setClipToOutline(true);   // every icon gets the same rounded-square silhouette
        f.addView(ic, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));

        View sheen = new View(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x2EFFFFFF, 0x00FFFFFF});
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheen.setBackground(g);
        f.addView(sheen, new FrameLayout.LayoutParams(-1, h / 2, Gravity.TOP));

        View rim = new View(c);
        GradientDrawable rd = new GradientDrawable(); rd.setColor(Color.TRANSPARENT); rd.setCornerRadius(r); rd.setStroke(Math.max(1, dp(1)), 0x2EFFFFFF);
        rim.setBackground(rd);
        f.addView(rim, new FrameLayout.LayoutParams(-1, -1));

        icons.load(e, IconCache.ICON, is, is, b -> {
            ic.setImageBitmap(b);
            int col = plateColor(b);
            plate.setColors(new int[]{shade(col, .10f), shade(col, -.16f)});
            if (tint != null) tint.on(col);
        });
        return f;
    }

    /** Focus look shared by every tile: brighter rim (the caller does the scale). */
    public static void focus(View tile, boolean has) {
        if (!(tile instanceof FrameLayout) || ((FrameLayout) tile).getChildCount() < 3) return;
        View rim = ((FrameLayout) tile).getChildAt(2);
        if (rim.getBackground() instanceof GradientDrawable)
            ((GradientDrawable) rim.getBackground()).setStroke(has ? dp(2) : Math.max(1, dp(1)), has ? 0xF2FFFFFF : 0x2EFFFFFF);
    }

    /** Icon's average colour, kept calm: saturation ≤ 0.6, brightness 0.30–0.78. */
    public static int plateColor(Bitmap b) {
        int avg = 0xFF3B404C;
        try {
            Bitmap s = Bitmap.createScaledBitmap(b, 12, 12, true);
            long rr = 0, gg = 0, bb = 0; int n = 0;
            for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) {
                int p = s.getPixel(x, y); if (Color.alpha(p) < 80) continue;
                rr += Color.red(p); gg += Color.green(p); bb += Color.blue(p); n++;
            }
            if (s != b) s.recycle();
            if (n > 0) avg = Color.rgb((int) (rr / n), (int) (gg / n), (int) (bb / n));
        } catch (Throwable ignored) {}
        float[] hsv = new float[3]; Color.colorToHSV(avg, hsv);
        hsv[1] = Math.min(hsv[1], .6f);
        hsv[2] = Math.max(.30f, Math.min(.78f, hsv[2]));
        return Color.HSVToColor(hsv);
    }

    static int shade(int col, float dv) {
        float[] hsv = new float[3]; Color.colorToHSV(col, hsv);
        hsv[2] = Math.max(0f, Math.min(1f, hsv[2] + dv));
        return Color.HSVToColor(hsv);
    }
}
