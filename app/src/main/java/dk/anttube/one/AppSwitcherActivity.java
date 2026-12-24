package dk.anttube.one;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dk.anttube.one.Ui.dp;

/**
 * APP SWITCHER — an original ANTTUBE take on the Apple TV-style multitasking screen.
 *
 * What it really does (no fake states):
 *  - Order: Android's UsageStatsManager (last time each app came to the front), when the
 *    "Usage access" special permission is granted. Without it: apps opened from ANTTUBE ONE.
 *  - OK: brings the selected app back (its existing task is resumed by Android if still alive).
 *  - UP: removes the card from THIS list. It does not close the app: since Android 14 a launcher
 *    cannot terminate another app's process (killBackgroundProcesses only affects the caller).
 *    The card returns automatically the next time the app is used.
 *  - Hold OK: opens Android's App info page, where Force stop really terminates the app.
 *  - Nothing runs in the background: one query when the screen opens, no polling, no service.
 */
public class AppSwitcherActivity extends Activity {
    static final int CARD_W = 420, CARD_H = 236, PITCH = 300, TOP = 104, MAX_ITEMS = 15;
    static final float SIDE_SCALE = .74f;
    /** Optional extra remote key (Hold MENU always works inside ANTTUBE ONE). */
    static final String[] KEY_IDS = {"none", "info", "red", "guide"};
    static final String[] KEY_NAMES = {"Off", "INFO", "RED", "GUIDE"};
    static final int[] KEY_CODES = {0, KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_GUIDE};
    static final int INK = 0xFFF4F6F8, MUTED = 0xB3D9DEE5, DIM = 0x80D9DEE5;
    static final Interpolator DECEL = new DecelerateInterpolator(1.8f), ACCEL = new AccelerateInterpolator(1.5f);

    static int keyCodeFor(String id) { for (int i = 0; i < KEY_IDS.length; i++) if (KEY_IDS[i].equals(id)) return KEY_CODES[i]; return 0; }

    static final class Item {
        final AppEntry app; final long lastUsed; LinearLayout unit; View card;
        Item(AppEntry a, long t) { app = a; lastUsed = t; }
    }

    private FrameLayout root, stage;
    private TextView status, empty, closeAll, shortcutChip, accessChip, nameLine, ageLine;
    private final List<Item> items = new ArrayList<>();
    private final List<TextView> buttons = new ArrayList<>();
    private int sel = 0, row = 0, btn = 0;
    private boolean busy = true, usageAccess, okLong, destroyed;
    /** The key was pressed down in THIS window. Holding MENU opens the switcher, and the release then lands here. */
    private boolean okDown, closeDown;
    private IconCache icons; private Prefs prefs; private TvSystem sys;
    private long openedAt;
    private final Runnable clearStatus = () -> { if (status != null) status.setText(""); };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        openedAt = SystemClock.uptimeMillis();
        float sx = getResources().getDisplayMetrics().widthPixels / 960f;
        Ui.D = sx > 0 ? sx : getResources().getDisplayMetrics().density;
        prefs = new Prefs(this); icons = new IconCache(this); sys = new TvSystem(this);

        root = new FrameLayout(this);
        root.addView(new Backdrop(this), new FrameLayout.LayoutParams(-1, -1));
        TextView title = Ui.text(this, "APP SWITCHER", 11, MUTED, Ui.MED); title.setLetterSpacing(.35f);
        root.addView(title, Ui.at(-2, -2, dp(56), dp(34)));
        status = Ui.text(this, "", 11.5f, INK, Ui.REG); status.setGravity(Gravity.END);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(dp(620), -2, Gravity.TOP | Gravity.END);
        slp.topMargin = dp(34); slp.rightMargin = dp(56);
        root.addView(status, slp);

        stage = new FrameLayout(this); stage.setClipChildren(false);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));

        nameLine = Ui.text(this, "", 20, INK, Ui.LIGHT); nameLine.setGravity(Gravity.CENTER);
        root.addView(nameLine, centered(dp(600), dp(TOP + CARD_H + 52)));
        ageLine = Ui.text(this, "", 11, DIM, Ui.REG); ageLine.setGravity(Gravity.CENTER);
        root.addView(ageLine, centered(dp(600), dp(TOP + CARD_H + 82)));
        empty = Ui.text(this, "No recent apps", 22, MUTED, Ui.LIGHT); empty.setGravity(Gravity.CENTER); empty.setVisibility(View.GONE);
        root.addView(empty, centered(dp(600), dp(230)));

        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER); bar.setClipChildren(false); bar.setClipToPadding(false);
        bar.setPadding(dp(12), dp(6), dp(12), dp(6)); // room for the focused button's 1.06x scale
        closeAll = button("Close All");
        bar.addView(closeAll);
        shortcutChip = button(shortcutLabel());
        bar.addView(shortcutChip, Ui.lin(-2, -2, dp(12), 0, 0, 0));
        accessChip = button("Allow usage access");
        bar.addView(accessChip, Ui.lin(-2, -2, dp(12), 0, 0, 0));
        accessChip.setVisibility(View.GONE);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        blp.topMargin = dp(452);
        root.addView(bar, blp);
        TextView hint = Ui.text(this, "◀ ▶ choose   ·   OK open   ·   ▲ remove from list   ·   hold OK: app info / force stop   ·   ▼ Close All   ·   BACK exit", 10, DIM, Ui.REG);
        hint.setGravity(Gravity.CENTER);
        root.addView(hint, centered(-1, dp(502)));
        setContentView(root);
        getWindow().setBackgroundDrawable(null);

        final Context app = getApplicationContext();
        Bg.run(() -> {                                   // one query, off the UI thread
            final boolean[] access = new boolean[1];
            final List<Item> loaded = load(app, prefs, access);
            Bg.MAIN.post(() -> { if (!destroyed) populate(loaded, access[0]); });
        });
    }

    private static FrameLayout.LayoutParams centered(int w, int top) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = top; return lp;
    }

    private TextView button(String s) {
        TextView t = Ui.text(this, s, 12, MUTED, Ui.MED); t.setLetterSpacing(.08f);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setBackground(Ui.round(0x1FFFFFFF, 18, 0x33FFFFFF, 1));
        buttons.add(t);
        return t;
    }

    private String shortcutLabel() {
        String id = prefs.get("switcher_key", "none"); int i = 0;
        for (int k = 0; k < KEY_IDS.length; k++) if (KEY_IDS[k].equals(id)) i = k;
        return "Shortcut: Hold MENU" + (i == 0 ? "" : " + " + KEY_NAMES[i] + " key");
    }

    // ---------------- data ----------------
    static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = Build.VERSION.SDK_INT >= 29
                    ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                    : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            if (mode == AppOpsManager.MODE_DEFAULT) return c.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return false; }
    }

    static List<Item> load(Context c, Prefs prefs, boolean[] accessOut) {
        AppRepo repo = AppRepo.load(c);
        Map<String, AppEntry> byPkg = new HashMap<>();
        for (AppEntry e : repo.all) if (!byPkg.containsKey(e.pkg)) byPkg.put(e.pkg, e);
        // Only the CURRENT home screen is left out (TV Settings also declares a fallback home, but it is a real app).
        Set<String> homes = new HashSet<>();
        try {
            ResolveInfo ri = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) homes.add(ri.activityInfo.packageName);
        } catch (Throwable ignored) {}
        Map<String, Long> dismissed = prefs.dismissed();
        List<Item> out = new ArrayList<>();
        boolean access = hasUsageAccess(c);
        accessOut[0] = access;
        if (access) {
            Map<String, Long> last = new HashMap<>();
            try {
                UsageStatsManager um = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
                long now = System.currentTimeMillis();
                UsageEvents ev = um.queryEvents(now - 3L * 24 * 3600_000L, now);
                UsageEvents.Event e = new UsageEvents.Event();
                int total = 0, fronts = 0;
                while (ev != null && ev.hasNextEvent()) {
                    ev.getNextEvent(e); total++;
                    if (e.getEventType() == 1) { fronts++; last.put(e.getPackageName(), e.getTimeStamp()); } // 1 = ACTIVITY_RESUMED (came to the front)
                }
                Perf.I.log("switcher usage events: total " + total + ", to-front " + fronts + ", packages " + last.keySet());
            } catch (Throwable t) { Perf.I.log("switcher usage query failed: " + t); accessOut[0] = false; }
            List<Map.Entry<String, Long>> order = new ArrayList<>(last.entrySet());
            java.util.Collections.sort(order, (a, b) -> Long.compare(b.getValue(), a.getValue()));
            for (Map.Entry<String, Long> m : order) {
                String pkg = m.getKey();
                if (pkg.equals(c.getPackageName()) || homes.contains(pkg)) continue;
                AppEntry a = byPkg.get(pkg); if (a == null) { Perf.I.log("switcher skip (not launchable): " + pkg); continue; }
                Long d = dismissed.get(pkg); if (d != null && d >= m.getValue()) continue; // removed, not used since
                out.add(new Item(a, m.getValue()));
                if (out.size() >= MAX_ITEMS) break;
            }
        }
        // Always merge the apps opened from ANTTUBE ONE (after the usage-ordered ones). Some TV firmwares
        // (this Thomson included) record no app switches in the usage log after boot, so this is often the
        // only reliable source. A removed entry comes back when the app is opened again from ANTTUBE ONE.
        Set<String> have = new HashSet<>(); for (Item it : out) have.add(it.app.pkg);
        int fromUsage = out.size();
        for (String k : prefs.recents()) {
            if (out.size() >= MAX_ITEMS) break;
            AppEntry a = repo.find(k); if (a == null || have.contains(a.pkg) || dismissed.containsKey(a.pkg)) continue;
            have.add(a.pkg); out.add(new Item(a, -1));
        }
        if (accessOut[0] && fromUsage == 0) accessOut[0] = false; // granted, but the TV logs nothing usable
        return out;
    }

    // ---------------- UI ----------------
    private void populate(List<Item> loaded, boolean access) {
        usageAccess = access;
        items.clear(); items.addAll(loaded);
        accessChip.setVisibility(access ? View.GONE : View.VISIBLE);
        if (!access) say(hasUsageAccess(this)
                ? "This TV's usage log records no app switches: showing apps opened from ANTTUBE ONE"
                : "Usage access is off: showing apps opened from ANTTUBE ONE", 0);
        if (hasUsageAccess(this)) accessChip.setVisibility(View.GONE); // nothing more to grant
        for (Item it : items) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(CARD_W), -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.topMargin = dp(TOP);
            stage.addView(unit(it), lp);
        }
        sel = 0; row = items.isEmpty() ? 1 : 0;
        layout(false);
        // enter: cards rise in and settle (one GPU layer for the whole stage, 200 ms)
        stage.setAlpha(0f); stage.setTranslationY(dp(18));
        stage.animate().alpha(1f).translationY(0).setDuration(200).setInterpolator(DECEL).withLayer()
                .withEndAction(() -> busy = false).start();
        Perf.I.log("app switcher open " + (SystemClock.uptimeMillis() - openedAt) + " ms, " + items.size() + " apps, usage access " + access);
        refresh();
    }

    private View unit(final Item it) {
        LinearLayout u = new LinearLayout(this); u.setOrientation(LinearLayout.VERTICAL); u.setGravity(Gravity.CENTER_HORIZONTAL);
        u.setClipChildren(false);
        LinearLayout head = new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL);
        final ImageView hi = new ImageView(this);
        head.addView(hi, new LinearLayout.LayoutParams(dp(26), dp(26)));
        head.addView(Ui.text(this, it.app.label, 13, INK, Ui.MED), Ui.lin(-2, -2, dp(9), 0, 0, 0));
        u.addView(head, Ui.lin(-2, dp(30), 0, 0, 0, dp(12)));
        // the same uniform tile as the Glass theme (app's own icon on its own colour), large
        final FrameLayout card = AppleTile.make(this, icons, it.app, dp(CARD_W), dp(CARD_H), null);
        u.addView(card, new LinearLayout.LayoutParams(dp(CARD_W), dp(CARD_H)));
        icons.load(it.app, IconCache.ICON, dp(26), dp(26), hi::setImageBitmap);
        u.setPivotY(dp(30 + 12 + CARD_H / 2f));
        it.unit = u; it.card = card;
        return u;
    }

    private static int average(Bitmap b) {
        try {
            Bitmap s = Bitmap.createScaledBitmap(b, 10, 6, true);
            long r = 0, g = 0, bl = 0; int n = 0;
            for (int y = 0; y < s.getHeight(); y++) for (int x = 0; x < s.getWidth(); x++) {
                int p = s.getPixel(x, y); if (Color.alpha(p) < 60) continue;
                r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++;
            }
            if (s != b) s.recycle();
            return n == 0 ? 0xFF3A4150 : Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
        } catch (Throwable t) { return 0xFF3A4150; }
    }

    /** Places every card relative to the selected one. Only transforms change: no relayout per key. */
    private void layout(boolean animate) {
        for (int i = 0; i < items.size(); i++) {
            View u = items.get(i).unit; int d = i - sel;
            boolean near = Math.abs(d) <= 2;
            float tx = d * dp(PITCH), s = d == 0 ? 1f : SIDE_SCALE;
            if (!near) { u.setVisibility(View.GONE); u.setTranslationX(tx); u.setScaleX(s); u.setScaleY(s); continue; }
            u.setVisibility(View.VISIBLE);
            items.get(i).card.setElevation(d == 0 && row == 0 ? dp(14) : 0); // one subtle shadow: the focused card only
            if (animate) u.animate().translationX(tx).scaleX(s).scaleY(s).translationY(0).setDuration(260).setInterpolator(DECEL).start();
            else { u.setTranslationX(tx); u.setScaleX(s); u.setScaleY(s); u.setTranslationY(0); }
        }
        refresh();
    }

    private void refresh() {
        boolean none = items.isEmpty();
        empty.setVisibility(none && !busyEmptyHidden ? View.VISIBLE : View.GONE);
        if (!none && sel < items.size()) {
            Item it = items.get(sel);
            nameLine.setText(it.app.label);
            ageLine.setText(it.lastUsed > 0 ? "Last used " + DateUtils.getRelativeTimeSpanString(it.lastUsed, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                    : "Opened from ANTTUBE ONE");
        } else { nameLine.setText(""); ageLine.setText(""); }
        for (int i = 0; i < buttons.size(); i++) {
            TextView t = buttons.get(i); boolean f = row == 1 && i == btn;
            t.setTextColor(f ? 0xFF0E1117 : MUTED);
            t.setBackground(f ? Ui.round(0xF2F4F6F8, 18, 0xFFFFFFFF, 1) : Ui.round(0x1FFFFFFF, 18, 0x33FFFFFF, 1));
            t.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(120).start();
        }
        if (row == 1 && !items.isEmpty() && sel < items.size()) items.get(sel).card.setElevation(0);
    }
    private boolean busyEmptyHidden;

    private void say(String s, long ms) {
        status.setText(s);
        status.removeCallbacks(clearStatus);
        if (ms > 0) status.postDelayed(clearStatus, ms);
    }

    // ---------------- actions ----------------
    private void open(Item it) {
        prefs.pushRecent(it.app.key());
        prefs.undismiss(it.app.pkg);
        if (sys.start(it.app.launchIntent())) { finish(); overridePendingTransition(0, 0); }
        else say(it.app.label + " could not be opened", 3000);
    }

    private void appInfo(Item it) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", it.app.pkg, null));
        // a task of its own: BACK from App info comes straight back here (not into the TV's Settings menu)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY);
        if (!sys.start(i)) say("This TV has no App info screen for " + it.app.label, 3500);
    }

    /** Swipe up: the card flies off the top, the rest close the gap. List entry only (see class note). */
    private void dismiss() {
        if (items.isEmpty() || busy) return;
        busy = true;
        final Item it = items.get(sel);
        it.card.setElevation(0);
        it.unit.animate().translationY(-dp(470)).scaleX(.9f).scaleY(.9f).setDuration(300).setInterpolator(ACCEL).withLayer()
                .withEndAction(() -> {
                    if (destroyed) return;
                    stage.removeView(it.unit);
                    items.remove(it);
                    prefs.dismiss(it.app.pkg, System.currentTimeMillis());
                    if (sel >= items.size()) sel = Math.max(0, items.size() - 1);
                    if (items.isEmpty()) row = 1;
                    layout(true);
                    say("Removed " + it.app.label + " from the switcher · the app itself was not closed (hold OK on a card for Force stop)", 4500);
                    busy = false;
                }).start();
    }

    private void closeAll() {
        if (items.isEmpty() || busy) { if (items.isEmpty()) say("Nothing to close", 2000); return; }
        busy = true;
        final long now = System.currentTimeMillis();
        int k = 0;
        for (final Item it : new ArrayList<>(items)) {
            prefs.dismiss(it.app.pkg, now);
            if (it.unit.getVisibility() != View.VISIBLE) { stage.removeView(it.unit); continue; }
            it.card.setElevation(0);
            it.unit.animate().translationY(-dp(470)).setStartDelay(k++ * 55L).setDuration(280).setInterpolator(ACCEL).withLayer()
                    .withEndAction(() -> { if (!destroyed) stage.removeView(it.unit); }).start();
        }
        final int n = items.size();
        items.clear(); sel = 0; row = 1; btn = 0;
        stage.postDelayed(() -> {
            if (destroyed) return;
            refresh();
            say("Removed " + n + " apps from the switcher · apps were not closed (Android 14 does not allow it)", 0);
            busy = false;
        }, 380 + k * 55L);
    }

    private void nextShortcut() {
        String id = prefs.get("switcher_key", "none"); int i = 0;
        for (int k = 0; k < KEY_IDS.length; k++) if (KEY_IDS[k].equals(id)) i = k;
        i = (i + 1) % KEY_IDS.length;
        prefs.put("switcher_key", KEY_IDS[i]);
        shortcutChip.setText(shortcutLabel());
        say(i == 0 ? "Shortcut: hold MENU inside ANTTUBE ONE" : "Shortcut: hold MENU or press " + KEY_NAMES[i] + " inside ANTTUBE ONE", 3500);
    }

    private void openUsageAccess() {
        Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!sys.start(i)) say("This TV hides the Usage access screen. From a PC: adb shell appops set dk.anttube.one GET_USAGE_STATS allow", 0);
    }

    // ---------------- remote ----------------
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (code == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
        if (code == KeyEvent.KEYCODE_MENU || (code != 0 && code == keyCodeFor(prefs.get("switcher_key", "none")))) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) closeDown = true; }
            else if (closeDown) { finish(); overridePendingTransition(0, 0); }   // same key closes it again
            return true;
        }
        if (!ok && code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT
                && code != KeyEvent.KEYCODE_DPAD_UP && code != KeyEvent.KEYCODE_DPAD_DOWN) return super.dispatchKeyEvent(e);
        Perf.I.onKey();
        if (ok) {                                       // tap = open, hold = App info (Force stop)
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0) { okLong = false; okDown = true; }
                else if (okDown && !okLong && row == 0 && !items.isEmpty() && !busy) { okLong = true; appInfo(items.get(sel)); }
                return true;
            }
            if (e.getAction() == KeyEvent.ACTION_UP) { boolean mine = okDown; okDown = false; if (mine && !okLong && !busy) activate(); }
            return true;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN || busy) return true;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (row == 0) { if (sel > 0) { sel--; layout(true); } }
                else if (btn > 0) { btn--; refresh(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (row == 0) { if (sel < items.size() - 1) { sel++; layout(true); } }
                else if (btn < visibleButtons() - 1) { btn++; refresh(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (row == 1) { if (!items.isEmpty()) { row = 0; layout(true); } }
                else dismiss();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (row == 0) { row = 1; btn = 0; layout(true); }
                return true;
        }
        return true;
    }

    private int visibleButtons() { return accessChip.getVisibility() == View.VISIBLE ? 3 : 2; }

    private void activate() {
        if (row == 0) { if (!items.isEmpty()) open(items.get(sel)); return; }
        if (btn == 0) closeAll();
        else if (btn == 1) nextShortcut();
        else openUsageAccess();
    }

    @Override public void onBackPressed() { super.onBackPressed(); overridePendingTransition(0, 0); }

    @Override protected void onDestroy() {
        destroyed = true;
        icons.shutdown();
        super.onDestroy();
    }

    /** Dark cinematic backdrop: two gradients, drawn only when the window is first shown. */
    static final class Backdrop extends View {
        private final Paint p = new Paint(); private Shader a, b;
        Backdrop(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            a = new LinearGradient(0, 0, 0, h, new int[]{0xFF0B0E15, 0xFF05060A}, null, Shader.TileMode.CLAMP);
            b = new RadialGradient(w * .5f, h * .42f, w * .55f, 0x3D5A6E96, 0x005A6E96, Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c) {
            if (a == null) return;
            p.setShader(a); c.drawRect(0, 0, getWidth(), getHeight(), p);
            p.setShader(b); c.drawRect(0, 0, getWidth(), getHeight(), p);
        }
    }
}
