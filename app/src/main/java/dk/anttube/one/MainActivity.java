package dk.anttube.one;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements Host {
    private FrameLayout root, stage;
    private View picker;
    private HomeTheme theme;
    private AppRepo apps = new AppRepo();
    private IconCache icons;
    private Prefs prefs;
    private TvSystem sys;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean firstFrameDone; private long resumeAt; private long backAt;
    private int pkgSeq = -1; // PackageManager change counter at the last look (API 26+)
    private final java.util.concurrent.ExecutorService loader = Executors.newSingleThreadExecutor();

    private final Runnable minute = new Runnable() { @Override public void run() {
        if (theme != null) theme.tick();
        ui.postDelayed(this, 60_000 - (System.currentTimeMillis() % 60_000) + 50);
    }};

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            // one update sends REMOVED + ADDED + CHANGED: wait for the last one, then look once
            ui.removeCallbacks(pkgChanged); ui.postDelayed(pkgChanged, 600);
        }
    };

    private final Runnable pkgChanged = () -> reloadApps(false);

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.D = getResources().getDisplayMetrics().density;
        // Lay out on a fixed 960×540 dp canvas regardless of the TV's density setting
        float sx = getResources().getDisplayMetrics().widthPixels / 960f;
        if (sx > 0) Ui.D = sx;
        prefs = new Prefs(this); icons = new IconCache(this); sys = new TvSystem(this);
        takeThemeExtra(getIntent());
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        stage = new FrameLayout(this);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        // root paints opaque black under every theme, so the window's own black background is a
        // second full-screen fill on every frame. Drop it (the starting window still uses it).
        getWindow().setBackgroundDrawable(null);
        root.getViewTreeObserver().addOnDrawListener(drawListener);
        reloadApps(true);
    }

    private final ViewTreeObserver.OnDrawListener drawListener = () -> {
        if (theme == null) return;
        if (!firstFrameDone) {
            firstFrameDone = true;
            long ps = Perf.processStartUptime();
            if (ps > 0) { Perf.I.coldStartMs = SystemClock.uptimeMillis() - ps; Perf.I.log("cold start " + Perf.I.coldStartMs + " ms"); }
            reportFullyDrawn();
            ui.postDelayed(() -> Perf.I.sampleMemory(this), 1500);
        } else if (resumeAt != 0) {
            Perf.I.lastWarmStartMs = SystemClock.uptimeMillis() - resumeAt; resumeAt = 0;
            Perf.I.log("warm start " + Perf.I.lastWarmStartMs + " ms");
        }
    };

    private void reloadApps(final boolean first) {
        loader.execute(() -> {
            final int seq = first ? changeSequence() : pkgSeq;
            final AppRepo r = AppRepo.load(getApplicationContext());
            ui.post(() -> {
                if (isDestroyed()) return;
                if (first) pkgSeq = seq;
                else if (r.sameAs(apps)) return; // e.g. a system component was toggled: keep the screen and the focus
                else icons.packagesChanged();
                apps = r; applyTheme(prefs.theme(), first);
            });
        });
    }

    /** Current package change counter, or -1 when Android has none (below 8.0). */
    private int changeSequence() {
        if (android.os.Build.VERSION.SDK_INT < 26) return -1;
        try {
            android.content.pm.ChangedPackages p = getPackageManager().getChangedPackages(0);
            return p == null ? 0 : p.getSequenceNumber();
        } catch (RuntimeException e) { return -1; }
    }

    /**
     * Apps installed or removed while another app was in front (Play Store): the receiver only listens while
     * this screen is visible, so ask Android what changed since the last look. One cheap call, no polling.
     */
    private void checkPackages() {
        if (theme == null) return; // first load still running
        if (pkgSeq < 0) { reloadApps(false); return; }
        loader.execute(() -> {
            final int now = changeSequence();
            ui.post(() -> { if (!isDestroyed() && now != pkgSeq) { pkgSeq = now; reloadApps(false); } });
        });
    }

    private void applyTheme(String id, boolean first) {
        long t0 = SystemClock.uptimeMillis();
        if (theme != null) theme.release();
        icons.newGeneration();
        stage.removeAllViews();
        Ui.dropResImages(); // free the previous theme's photo (the new theme decodes only what it shows)
        theme = Themes.create(id);
        View v = theme.build(this);
        stage.addView(v, new FrameLayout.LayoutParams(-1, -1));
        stage.post(() -> {
            if (picker == null) theme.focusDefault(); // the open theme picker keeps the focus
            if (!first) {
                Perf.I.lastThemeSwitchMs = SystemClock.uptimeMillis() - t0; Perf.I.lastThemeId = id;
                Perf.I.log("theme switch → " + id + " " + Perf.I.lastThemeSwitchMs + " ms");
            }
            Perf.I.monitor(1200);
        });
    }

    /** Test hook: adb shell am start -n dk.anttube.one/.MainActivity --es theme play */
    private boolean takeThemeExtra(Intent i) {
        String t = i == null ? null : i.getStringExtra("theme");
        if (t == null || Themes.index(t) != Themes.index(t.toLowerCase()) || !java.util.Arrays.asList(Themes.IDS).contains(t)) return false;
        prefs.theme(t); return true;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i != null && "cc".equals(i.getStringExtra("open"))) { openControlCenter(i.getStringExtra("section") == null ? "sources" : i.getStringExtra("section")); return; }
        // Test hook, same effect as choosing an app with the remote: adb shell am start -n dk.anttube.one/.MainActivity --es open_app <package>
        String op = i == null ? null : i.getStringExtra("open_app");
        if (op != null) { for (AppEntry x : apps.all) if (x.pkg.equals(op)) { launch(x); break; } return; }
        if (takeThemeExtra(i) && theme != null && !theme.id().equals(prefs.theme())) applyTheme(prefs.theme(), false);
    }

    // ---------------- Host ----------------
    @Override public Context ctx() { return this; }
    @Override public AppRepo apps() { return apps; }
    @Override public IconCache icons() { return icons; }
    @Override public List<String> recents() { return prefs.recents(); }
    @Override public TvSystem sys() { return sys; }

    @Override public void launch(AppEntry e) {
        if (e == null) return;
        prefs.pushRecent(e.key());
        prefs.undismiss(e.pkg); // opened again: it belongs in the App Switcher again
        if (!sys.start(e.launchIntent())) Toast.makeText(this, e.label + " could not be opened", Toast.LENGTH_SHORT).show();
    }

    @Override public void openControlCenter(String section) {
        Intent i = new Intent(this, ControlCenterActivity.class);
        i.putExtra("section", section);
        i.putExtra("accent", Themes.ACCENTS[Themes.index(prefs.theme())]);
        startActivity(i);
        overridePendingTransition(0, 0);
    }

    @Override public void openThemePicker() {
        if (picker != null) return;
        final View prevFocus = getCurrentFocus();
        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0xCC050505);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView h = Ui.text(this, "CHOOSE THEME", 13, 0xFFBDBDBD, Ui.MED);
        h.setLetterSpacing(.3f);
        box.addView(h, Ui.lin(-2, -2, 0, 0, 0, Ui.dp(22)));
        LinearLayout row = new LinearLayout(this);
        String cur = prefs.theme(); View focusMe = null;
        for (int i = 0; i < Themes.IDS.length; i++) {
            final String id = Themes.IDS[i]; final int acc = Themes.ACCENTS[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(12), Ui.dp(16), Ui.dp(10), Ui.dp(16));
            final android.graphics.drawable.Drawable off = Ui.round(0xFF16171A, 10, id.equals(cur) ? acc : 0xFF2A2B30, 1.5f),
                    on = Ui.round(0xFF24262B, 10, acc, 2.5f); // built once, not on every focus change
            card.setBackground(off);
            View sw = new View(this); sw.setBackground(Ui.round(acc, 3, 0, 0));
            card.addView(sw, Ui.lin(Ui.dp(28), Ui.dp(6), 0, 0, 0, Ui.dp(14)));
            card.addView(Ui.text(this, Themes.NAMES[i], 12.5f, Color.WHITE, Ui.MED));
            card.addView(Ui.text(this, id.equals(cur) ? "Active" : "Theme " + (i + 1), 10, 0xFF8C8C92, Ui.REG), Ui.lin(-2, -2, 0, Ui.dp(6), 0, 0));
            Ui.focusable(card, 1.08f, (vv, has) -> vv.setBackground(has ? on : off));
            Ui.click(card, () -> { closePicker(null); if (!id.equals(prefs.theme())) { prefs.theme(id); applyTheme(id, false); } });
            row.addView(card, Ui.lin(Ui.dp(128), Ui.dp(96), Ui.dp(6), 0, Ui.dp(6), 0)); // 6 themes fit the 960 dp canvas
            if (id.equals(cur)) focusMe = card;
        }
        box.addView(row, new LinearLayout.LayoutParams(-2, -2));
        TextView hint = Ui.text(this, "OK select · BACK close · MENU opens this · hold MENU: App Switcher", 11, 0xFF77777C, Ui.REG);
        box.addView(hint, Ui.lin(-2, -2, 0, Ui.dp(22), 0, 0));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        scrim.addView(box, lp);
        scrim.setAlpha(0f); scrim.animate().alpha(1f).setDuration(140).start();
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        picker = scrim; picker.setTag(prevFocus);
        if (focusMe != null) focusMe.requestFocus();
    }

    private void closePicker(View restore) {
        if (picker == null) return;
        View prev = (View) picker.getTag();
        root.removeView(picker); picker = null;
        if (restore != null) restore.requestFocus(); else if (prev != null && prev.isAttachedToWindow()) prev.requestFocus();
        else if (theme != null) theme.focusDefault(); // the home screen was rebuilt behind the picker
    }

    // ---------------- keys ----------------
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) Perf.I.onKey();
        return super.dispatchKeyEvent(e);
    }

    /** App Switcher: hold MENU (always), plus an optional extra key chosen inside the switcher. */
    public void openAppSwitcher() {
        if (picker != null) closePicker(null);
        startActivity(new Intent(this, AppSwitcherActivity.class));
        overridePendingTransition(0, 0);
    }
    private boolean menuLong; private int switcherKey;

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (switcherKey != 0 && code == switcherKey) { if (e.getRepeatCount() == 0) openAppSwitcher(); return true; }
        if (code == KeyEvent.KEYCODE_MENU) { if (e.getRepeatCount() == 0) { menuLong = false; e.startTracking(); } return true; }
        if (code == KeyEvent.KEYCODE_SETTINGS && picker == null) { openControlCenter("sources"); return true; }
        if (picker == null && theme != null && theme.onKey(code, e)) return true;
        return super.onKeyDown(code, e);
    }

    @Override public boolean onKeyLongPress(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) { menuLong = true; openAppSwitcher(); return true; }
        return super.onKeyLongPress(code, e);
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) {
            // short press = theme picker (now on release, so a hold can become the App Switcher)
            if (menuLong || e.isCanceled()) { menuLong = false; return true; }
            if (picker != null) closePicker(null); else openThemePicker();
            return true;
        }
        return super.onKeyUp(code, e);
    }

    @Override public void onBackPressed() {
        if (picker != null) { closePicker(null); return; }
        if (theme != null && theme.onKey(KeyEvent.KEYCODE_BACK, null)) return;
        // Normal app (not HOME): second BACK within 2 s exits; the TV's own launcher stays untouched.
        long now = SystemClock.uptimeMillis();
        if (now - backAt < 2000) { super.onBackPressed(); return; }
        backAt = now;
        if (theme != null) theme.focusDefault();
        Toast.makeText(this, "Press BACK again to exit ANTTUBE ONE", Toast.LENGTH_SHORT).show();
    }

    // ---------------- lifecycle ----------------
    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
        checkPackages();
    }
    @Override protected void onResume() {
        super.onResume();
        if (firstFrameDone) resumeAt = SystemClock.uptimeMillis();
        switcherKey = AppSwitcherActivity.keyCodeFor(prefs.get("switcher_key", "none"));
        // tick once now, then exactly at each minute boundary (before: tick ran twice on every resume)
        ui.removeCallbacks(minute);
        ui.postDelayed(minute, 60_000 - (System.currentTimeMillis() % 60_000) + 50);
        if (theme != null) { theme.tick(); root.invalidate(); }
        Perf.I.sampleMemory(this);
    }
    @Override protected void onPause() { super.onPause(); ui.removeCallbacks(minute); }
    @Override protected void onStop() { super.onStop(); try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) {} }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN) icons.trim();
        if (level >= TRIM_MEMORY_MODERATE) Ui.dropResImages();
    }
    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (theme != null) theme.release();
        loader.shutdownNow(); icons.shutdown(); // before: two threads were left behind each time the launcher was closed
        super.onDestroy();
    }
}
