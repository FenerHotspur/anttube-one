package dk.anttube.one;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lazy icon/banner loader. One background thread (cheap on a 32-bit quad-core),
 * bitmaps rendered once at their on-screen size, strict LRU byte budget.
 */
public final class IconCache {
    public static final int ICON = 0, BANNER = 1;
    private static final int BUDGET_BYTES = 10 * 1024 * 1024; // 10 MB hard cap for all artwork
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(BUDGET_BYTES) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "anttube-icons"); t.setPriority(Thread.MIN_PRIORITY + 1); return t; });
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PackageManager pm;
    private volatile int generation = 0;
    /** Packages known to publish no TV banner: skip the PackageManager lookup next time. */
    private final java.util.Set<String> noBanner = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    public IconCache(Context c) { pm = c.getPackageManager(); }

    public interface Sink { void onBitmap(Bitmap b); }

    /** Cancel pending work for views that belonged to the previous theme. */
    public void newGeneration() { generation++; }

    /** Stop the worker thread (screens that own a short-lived cache, e.g. the App Switcher). */
    public void shutdown() { generation++; io.shutdownNow(); }

    public void trim() { cache.trimToSize(BUDGET_BYTES / 3); }

    /** An app was installed/updated/removed: its banner or icon may have changed. */
    public void packagesChanged() { noBanner.clear(); cache.evictAll(); }

    public void load(final AppEntry e, final int kind, final int w, final int h, final Sink sink) {
        final String k = e.pkg + '|' + kind + '|' + w + 'x' + h;
        Bitmap hit = cache.get(k);
        if (hit != null) { sink.onBitmap(hit); return; }
        if (kind == BANNER && noBanner.contains(e.pkg)) return; // known: no banner
        final int gen = generation;
        if (io.isShutdown()) return;
        io.execute(() -> {
            if (gen != generation) return;
            Bitmap b = render(e, kind, w, h);
            if (b == null) return;
            cache.put(k, b);
            main.post(() -> { if (gen == generation) sink.onBitmap(b); });
        });
    }

    /** Result of {@link #bannerOrIcon}: isBanner=false means the app has no TV banner and b is its icon. */
    public interface PickSink { void on(Bitmap b, boolean isBanner); }

    /**
     * One job instead of two: try the TV banner first and render the icon ONLY when there is no
     * banner. Before, every tile rendered its icon and then its banner (double decode at startup).
     */
    public void bannerOrIcon(final AppEntry e, final int bw, final int bh, final int iw, final int ih, final PickSink sink) {
        final String bk = e.pkg + '|' + BANNER + '|' + bw + 'x' + bh, ik = e.pkg + '|' + ICON + '|' + iw + 'x' + ih;
        Bitmap hit = noBanner.contains(e.pkg) ? null : cache.get(bk);
        if (hit != null) { sink.on(hit, true); return; }
        if (noBanner.contains(e.pkg)) { Bitmap ih2 = cache.get(ik); if (ih2 != null) { sink.on(ih2, false); return; } }
        final int gen = generation;
        if (io.isShutdown()) return;
        io.execute(() -> {
            if (gen != generation) return;
            Bitmap b = noBanner.contains(e.pkg) ? null : render(e, BANNER, bw, bh);
            boolean banner = b != null;
            if (banner) cache.put(bk, b);
            else {
                b = cache.get(ik);
                if (b == null) { b = render(e, ICON, iw, ih); if (b != null) cache.put(ik, b); }
            }
            if (b == null) return;
            final Bitmap out = b;
            main.post(() -> { if (gen == generation) sink.on(out, banner); });
        });
    }

    public void into(ImageView v, AppEntry e, int kind, int w, int h) {
        v.setTag(e.pkg);
        load(e, kind, w, h, b -> { if (e.pkg.equals(v.getTag())) v.setImageBitmap(b); });
    }

    private Bitmap render(AppEntry e, int kind, int w, int h) {
        try {
            Drawable d = null;
            if (kind == BANNER) {
                try { d = pm.getActivityBanner(e.component); } catch (Exception ignored) {}
                if (d == null) d = pm.getApplicationBanner(e.pkg);
                if (d == null) { noBanner.add(e.pkg); return null; } // caller falls back to icon composition
            } else {
                try { d = pm.getActivityIcon(e.component); } catch (Exception ignored) {}
                if (d == null) d = pm.getApplicationIcon(e.pkg);
            }
            if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null
                    && ((BitmapDrawable) d).getBitmap().getWidth() == w) return ((BitmapDrawable) d).getBitmap();
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, w, h);
            d.draw(c);
            return b;
        } catch (Throwable t) { return null; }
    }
}
