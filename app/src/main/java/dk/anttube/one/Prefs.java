package dk.anttube.one;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Prefs {
    private final SharedPreferences sp;
    public Prefs(Context c) { sp = c.getSharedPreferences("anttube_one", Context.MODE_PRIVATE); }

    public String theme() { return sp.getString("theme", "original"); }
    public void theme(String id) { sp.edit().putString("theme", id).apply(); }

    public String get(String k, String def) { return sp.getString(k, def); }
    public void put(String k, String v) { sp.edit().putString(k, v).apply(); }

    // ---- App Switcher: entries the user removed (package -> time). An app comes back once used again. ----
    public java.util.Map<String, Long> dismissed() {
        java.util.Map<String, Long> m = new java.util.HashMap<>();
        for (String part : sp.getString("sw_dismissed", "").split(";")) {
            int i = part.lastIndexOf('='); if (i <= 0) continue;
            try { m.put(part.substring(0, i), Long.parseLong(part.substring(i + 1))); } catch (NumberFormatException ignored) {}
        }
        return m;
    }
    private void saveDismissed(java.util.Map<String, Long> m) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, Long> e : m.entrySet()) { if (sb.length() > 0) sb.append(';'); sb.append(e.getKey()).append('=').append(e.getValue()); }
        sp.edit().putString("sw_dismissed", sb.toString()).apply();
    }
    public void dismiss(String pkg, long t) { java.util.Map<String, Long> m = dismissed(); m.put(pkg, t); saveDismissed(m); }
    public void undismiss(String pkg) { java.util.Map<String, Long> m = dismissed(); if (m.remove(pkg) != null) saveDismissed(m); }

    public List<String> recents() {
        String s = sp.getString("recents", "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split("\n")));
    }
    public void pushRecent(String key) {
        List<String> r = recents();
        r.remove(key); r.add(0, key);
        while (r.size() > 12) r.remove(r.size() - 1);
        sp.edit().putString("recents", android.text.TextUtils.join("\n", r)).apply();
    }
}
