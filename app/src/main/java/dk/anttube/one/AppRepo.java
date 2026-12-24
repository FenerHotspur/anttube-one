package dk.anttube.one;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Discovers launchable apps via the public PackageManager API only (no private APIs).
 * TV-native (LEANBACK_LAUNCHER) entries win over phone LAUNCHER entries of the same package.
 */
public final class AppRepo {
    public final List<AppEntry> all = new ArrayList<>();
    public final Map<String, AppEntry> byRole = new HashMap<>();

    /** Integration targets the user cares about, matched by package or visible label. */
    public static final String[][] ROLES = {
            {"plex", "Plex", "com.plexapp.android"},
            {"anttube", "Holte Station", "anttube"},
            {"karinca", "KarıncaTube", "karinca"},
            {"karli", "Karlı Ekran", "karli"},
            {"vhs", "VHS Store", "vhs"},
    };
    public static final String[] LIVE_TV_PKGS = {
            "com.mediatek.wwtv.tvcenter", "com.google.android.tv", "com.android.tv", "com.tcl.tvinput", "com.mediatek.tv.oneworld.tvcenter"};

    public static AppRepo load(Context ctx) {
        AppRepo r = new AppRepo();
        PackageManager pm = ctx.getPackageManager();
        Map<String, AppEntry> map = new HashMap<>();
        // install times for all visible packages in ONE binder call (before: one call per app)
        Map<String, long[]> installed = new HashMap<>(); // {first install, last update}
        try { for (android.content.pm.PackageInfo pi : pm.getInstalledPackages(0)) installed.put(pi.packageName, new long[]{pi.firstInstallTime, pi.lastUpdateTime}); }
        catch (Throwable t) { installed = null; } // fall back to per-package lookups below
        collect(ctx, pm, Intent.CATEGORY_LEANBACK_LAUNCHER, true, map, installed);
        collect(ctx, pm, Intent.CATEGORY_LAUNCHER, false, map, installed);
        r.all.addAll(map.values());
        final Collator col = Collator.getInstance(Locale.getDefault());
        Collections.sort(r.all, (a, b) -> col.compare(a.label, b.label));
        for (AppEntry e : r.all) {
            String p = e.pkg.toLowerCase(Locale.ROOT);
            String l = norm(e.label);
            for (String[] role : ROLES) {
                if (r.byRole.containsKey(role[0])) continue;
                if (p.contains(role[2]) || l.contains(role[2])) { e.role = role[0]; r.byRole.put(role[0], e); break; }
            }
            for (String lt : LIVE_TV_PKGS) if (p.equals(lt) && !r.byRole.containsKey("livetv")) { e.role = "livetv"; r.byRole.put("livetv", e); }
        }
        return r;
    }

    private static void collect(Context ctx, PackageManager pm, String cat, boolean tv, Map<String, AppEntry> out, Map<String, long[]> installed) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
        List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
        for (ResolveInfo ri : list) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(ctx.getPackageName()) || out.containsKey(pkg)) continue;
            long[] times = installed == null ? null : installed.get(pkg);
            if (times == null) {
                times = new long[2];
                try { android.content.pm.PackageInfo pi = pm.getPackageInfo(pkg, 0); times[0] = pi.firstInstallTime; times[1] = pi.lastUpdateTime; } catch (Exception ignored) {}
            }
            CharSequence lbl = ri.loadLabel(pm);
            out.put(pkg, new AppEntry(pkg, lbl == null ? pkg : lbl.toString(),
                    new android.content.ComponentName(pkg, ri.activityInfo.name), tv, times[0], times[1]));
        }
    }

    /** True when both lists would draw the same home screen (same apps, names and versions). */
    public boolean sameAs(AppRepo o) {
        if (o == null || o.all.size() != all.size()) return false;
        for (int i = 0; i < all.size(); i++) {
            AppEntry a = all.get(i), b = o.all.get(i);
            if (!a.component.equals(b.component) || !a.label.equals(b.label) || a.tvNative != b.tvNative || a.updatedAt != b.updatedAt) return false;
        }
        return true;
    }

    /** Turkish/Danish-safe lowercase without diacritics: "Karıncatube" -> "karincatube". */
    static String norm(String s) {
        String t = s.toLowerCase(Locale.ROOT).replace('ı', 'i').replace(" ", "");
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** VHS Store has no app of its own on this TV: it is a section inside DanishAntTube (no deep link). */
    public boolean vhsIsInsideAntTube() { return !byRole.containsKey("vhs") && byRole.containsKey("anttube"); }

    public AppEntry find(String key) {
        for (AppEntry e : all) if (e.key().equals(key) || e.pkg.equals(key)) return e;
        return null;
    }

    /** Pinned (integration roles in fixed order) + recents, de-duplicated. */
    public List<AppEntry> favourites(List<String> recents, int max) {
        List<AppEntry> out = new ArrayList<>();
        for (String[] role : ROLES) { AppEntry e = byRole.get(role[0]); if (e != null) out.add(e); }
        for (String k : recents) { AppEntry e = find(k); if (e != null && !out.contains(e)) out.add(e); }
        for (AppEntry e : all) { if (out.size() >= max) break; if (e.tvNative && !out.contains(e)) out.add(e); }
        return out.size() > max ? out.subList(0, max) : out;
    }

    public List<AppEntry> recents(List<String> recents, int max, boolean fill) {
        List<AppEntry> out = new ArrayList<>();
        for (String k : recents) { AppEntry e = find(k); if (e != null) out.add(e); if (out.size() >= max) return out; }
        if (fill) for (AppEntry e : favourites(recents, max * 2)) { if (out.size() >= max) break; if (!out.contains(e)) out.add(e); }
        return out;
    }

    public List<AppEntry> recentlyInstalled(int max) {
        List<AppEntry> c = new ArrayList<>(all);
        Collections.sort(c, (a, b) -> Long.compare(b.installedAt, a.installedAt));
        return c.size() > max ? new ArrayList<>(c.subList(0, max)) : c;
    }
}
