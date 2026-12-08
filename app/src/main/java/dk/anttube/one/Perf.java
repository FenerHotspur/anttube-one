package dk.anttube.one;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import java.util.Locale;

/**
 * Real, on-device measurements (no estimates). Frame monitoring only runs for 1.5 s
 * after a key press or theme switch, so it costs nothing while the screen is idle.
 * Read results in Control Center > Performance, or: adb logcat -s ANTTUBE_PERF
 */
public final class Perf implements Choreographer.FrameCallback {
    public static final String TAG = "ANTTUBE_PERF";
    public static final Perf I = new Perf();

    public long coldStartMs = -1, lastWarmStartMs = -1, lastThemeSwitchMs = -1, lastKeyToFrameMs = -1;
    public long keySamples, keyTotalMs, keyWorstMs;
    public long frames, jankFrames, worstFrameMs;
    public volatile long peakPssKb, lastPssKb, pssSamples, pssTotalKb; // written by the bg worker
    public String lastThemeId = "";

    private long lastFrameNs, monitorUntil, pendingKeyAt;
    private boolean running;

    public static long processStartUptime() {
        return android.os.Build.VERSION.SDK_INT >= 24 ? Process.getStartUptimeMillis() : -1;
    }

    public void onKey() {
        pendingKeyAt = SystemClock.uptimeMillis();
        monitor(1500);
    }

    public void monitor(long ms) {
        monitorUntil = SystemClock.uptimeMillis() + ms;
        if (!running) { running = true; lastFrameNs = 0; Choreographer.getInstance().postFrameCallback(this); }
    }

    @Override public void doFrame(long ns) {
        if (lastFrameNs != 0) {
            long dt = (ns - lastFrameNs) / 1_000_000L;
            frames++;
            if (dt > 34) jankFrames++;            // missed 2+ vsyncs at 60 Hz
            if (dt > worstFrameMs && dt < 1000) worstFrameMs = dt;
        }
        lastFrameNs = ns;
        if (pendingKeyAt != 0) {
            long d = SystemClock.uptimeMillis() - pendingKeyAt;
            pendingKeyAt = 0; lastKeyToFrameMs = d; keySamples++; keyTotalMs += d; if (d > keyWorstMs) keyWorstMs = d;
        }
        if (SystemClock.uptimeMillis() < monitorUntil) Choreographer.getInstance().postFrameCallback(this);
        else running = false;
    }

    /** getProcessMemoryInfo is a slow binder call (reads /proc): never on the UI thread. */
    public void sampleMemory(Context c) {
        final Context app = c.getApplicationContext();
        Bg.run(() -> {
            final Context c2 = app;
            try {
                ActivityManager am = (ActivityManager) c2.getSystemService(Context.ACTIVITY_SERVICE);
                Debug.MemoryInfo[] mi = am.getProcessMemoryInfo(new int[]{Process.myPid()});
                long pss = mi[0].getTotalPss();
                lastPssKb = pss; pssSamples++; pssTotalKb += pss; if (pss > peakPssKb) peakPssKb = pss;
            } catch (Throwable ignored) {}
        });
    }

    public void log(String what) { Log.i(TAG, what); }

    public String report() {
        Runtime rt = Runtime.getRuntime();
        return String.format(Locale.US,
                "Cold start (process → first frame): %s\nWarm start (resume → first frame): %s\n" +
                "Theme switch (last, %s): %s\nRemote key → next frame: last %s · avg %s · worst %s (%d samples)\n" +
                "Frames observed: %d · janky (>34 ms): %d (%.1f%%) · worst frame %d ms\n" +
                "Memory PSS: now %s · avg %s · peak %s\nJava heap: %d / %d MB",
                ms(coldStartMs), ms(lastWarmStartMs), lastThemeId, ms(lastThemeSwitchMs),
                ms(lastKeyToFrameMs), keySamples == 0 ? "—" : (keyTotalMs / keySamples) + " ms", ms(keyWorstMs == 0 ? -1 : keyWorstMs), keySamples,
                frames, jankFrames, frames == 0 ? 0f : 100f * jankFrames / frames, worstFrameMs,
                mb(lastPssKb), pssSamples == 0 ? "—" : mb(pssTotalKb / pssSamples), mb(peakPssKb),
                (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20);
    }
    private static String ms(long v) { return v < 0 ? "not measured yet" : v + " ms"; }
    private static String mb(long kb) { return kb <= 0 ? "—" : String.format(Locale.US, "%.1f MB", kb / 1024f); }
}
