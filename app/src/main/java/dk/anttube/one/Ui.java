package dk.anttube.one;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

/** Small, allocation-light UI toolkit shared by all five themes. */
public final class Ui {
    private Ui() {}
    public static float D = 2f; // px per dp, set in MainActivity (1080p TV ≈ 2.0)

    public static int dp(float v) { return Math.round(v * D); }

    public static TextView text(Context c, String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    public static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    public static final Typeface THIN = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    public static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    public static final Typeface COND = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
    public static final Typeface COND_B = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    public static final Typeface MONO = Typeface.create("monospace", Typeface.NORMAL);
    public static final Typeface SERIF = Typeface.create("serif", Typeface.NORMAL);

    public static FrameLayout.LayoutParams at(int w, int h, int x, int y) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = x; lp.topMargin = y; lp.gravity = Gravity.TOP | Gravity.START;
        return lp;
    }

    public static LinearLayout.LayoutParams lin(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    public static GradientDrawable round(int color, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    /** Make a view remote-focusable with a cheap scale animation (GPU transform only, no relayout). */
    public static void focusable(View v, float scale, final OnFocus cb) {
        v.setFocusable(true);
        v.setFocusableInTouchMode(false);
        v.setOnFocusChangeListener((view, has) -> {
            view.animate().cancel();
            view.animate().scaleX(has ? scale : 1f).scaleY(has ? scale : 1f).setDuration(has ? 140 : 110).start();
            view.setTranslationZ(has ? dp(6) : 0);
            if (cb != null) cb.on(view, has);
        });
    }
    public interface OnFocus { void on(View v, boolean has); }

    public static void click(View v, Runnable r) { v.setOnClickListener(x -> r.run()); }

    /** Optional user-supplied artwork: adb push file.jpg /sdcard/Android/data/dk.anttube.one/files/<name> */
    public static Bitmap userImage(Context c, String name, int maxW) {
        File dir = c.getExternalFilesDir(null);
        if (dir == null) return null;
        File f = new File(dir, name);
        if (!f.isFile()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int s = 1; while (o.outWidth / (s * 2) >= maxW) s *= 2;
        o = new BitmapFactory.Options(); o.inSampleSize = s; o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    /** Bundled artwork (res/drawable-nodpi), decoded once as RGB_565 (~1.8 MB at 1280×720) and kept. */
    private static final android.util.SparseArray<Bitmap> RES = new android.util.SparseArray<>();
    public static Bitmap resImage(Context c, int id) {
        Bitmap b = RES.get(id);
        if (b != null && !b.isRecycled()) return b;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565; o.inScaled = false;
        b = BitmapFactory.decodeResource(c.getResources(), id, o);
        RES.put(id, b);
        return b;
    }
    public static void dropResImages() { RES.clear(); }

    /**
     * Procedural cinematic backdrop rendered ONCE at quarter resolution (RGB_565, ~130 KB),
     * scaled by the GPU. Used when the user has not pushed their own background image.
     */
    public static Bitmap cinematicBackdrop(int base, int glow, int haze, long seed) {
        int w = 480, h = 270;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, base, darker(base, .45f), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        java.util.Random r = new java.util.Random(seed);
        p.setShader(null);
        for (int i = 0; i < 46; i++) {           // soft vertical "trees / columns" for depth
            float x = r.nextFloat() * w, bw = 2 + r.nextFloat() * 9;
            p.setColor(Color.argb(18 + r.nextInt(40), Color.red(haze), Color.green(haze), Color.blue(haze)));
            c.drawRect(x, 0, x + bw, h, p);
        }
        p.setShader(new RadialGradient(w * .72f, h * .42f, w * .42f, glow, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(0, 0, w * .55f, 0, Color.argb(150, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        return b;
    }

    public static int darker(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }

    public static ImageView image(Context c, Bitmap b, ImageView.ScaleType st) {
        ImageView v = new ImageView(c);
        v.setScaleType(st);
        if (b != null) v.setImageBitmap(b);
        return v;
    }

    /** Circle-clipped app icon with optional focus ring (BitmapShader: no offscreen layers). */
    public static final class CircleIcon extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
                bg = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap bmp; private final Matrix m = new Matrix(); private boolean focusedRing;
        public CircleIcon(Context c) {
            super(c);
            bg.setColor(0xFF1B2229);
            ring.setStyle(Paint.Style.STROKE); ring.setColor(0xF2FFFFFF); ring.setStrokeWidth(dp(2.5f));
            glow.setColor(0x55000000);
        }
        public void set(Bitmap b) { bmp = b; fill.setShader(b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); invalidate(); }
        public void ring(boolean on) { focusedRing = on; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f - dp(3), cx = w / 2f, cy = h / 2f;
            if (focusedRing) c.drawCircle(cx, cy + dp(3), r + dp(2), glow);
            c.drawCircle(cx, cy, r, bg);
            if (bmp != null) {
                float s = (2 * r) / Math.min(bmp.getWidth(), bmp.getHeight());
                m.setScale(s, s); m.postTranslate(cx - bmp.getWidth() * s / 2f, cy - bmp.getHeight() * s / 2f);
                fill.getShader().setLocalMatrix(m);
                c.drawCircle(cx, cy, r, fill);
            }
            if (focusedRing) c.drawCircle(cx, cy, r + dp(1), ring);
        }
    }

    /** Rotated label for Blade tabs (drawn, not laid out rotated → no measure bugs). */
    public static final class VText extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private String s; private final boolean down;
        public VText(Context c, String s, float sp, int color, Typeface tf, boolean readDown) {
            super(c); this.s = s; this.down = readDown;
            p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, c.getResources().getDisplayMetrics()));
            p.setColor(color); p.setTypeface(tf);
        }
        public void color(int c) { p.setColor(c); invalidate(); }
        public void setText(String t) { s = t; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            c.save();
            if (down) { c.rotate(90); c.drawText(s, dp(18), -getWidth() / 2f + p.getTextSize() / 3f, p); }
            else { c.rotate(-90); c.drawText(s, -getHeight() + dp(18), getWidth() / 2f + p.getTextSize() / 3f, p); }
            c.restore();
        }
    }

    /** Chamfered (cut-corner) panel for the Signal theme. */
    public static final class Chamfer extends Drawable {
        private final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(); private final float cut;
        public Chamfer(int fill, int stroke, float cutDp, float strokeDp) {
            f.setColor(fill); s.setColor(stroke); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(dp(strokeDp)); cut = dp(cutDp);
        }
        public void stroke(int c, float w) { s.setColor(c); s.setStrokeWidth(dp(w)); invalidateSelf(); }
        @Override protected void onBoundsChange(android.graphics.Rect b) {
            path.reset(); RectF r = new RectF(b); r.inset(dp(1), dp(1));
            path.moveTo(r.left + cut, r.top); path.lineTo(r.right, r.top); path.lineTo(r.right, r.bottom - cut);
            path.lineTo(r.right - cut, r.bottom); path.lineTo(r.left, r.bottom); path.lineTo(r.left, r.top + cut); path.close();
        }
        @Override public void draw(Canvas c) { c.drawPath(path, f); if (s.getStrokeWidth() > 0) c.drawPath(path, s); }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    public static void removeSelf(View v) { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }
}
