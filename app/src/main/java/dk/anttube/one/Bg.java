package dk.anttube.one;

import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One shared low-priority worker for small off-main-thread jobs (app discovery,
 * memory sampling, Signal readouts). Icons keep their own thread in IconCache.
 * Nothing here polls: every job runs once when asked.
 */
public final class Bg {
    private Bg() {}
    private static final ExecutorService W = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "anttube-bg");
        t.setPriority(Thread.MIN_PRIORITY + 1);
        t.setDaemon(true);
        return t;
    });
    public static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void run(Runnable r) { W.execute(r); }
}
