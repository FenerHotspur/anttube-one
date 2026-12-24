package dk.anttube.one;

import android.content.ComponentName;
import android.content.Intent;

/** One launchable app. Immutable after discovery. */
public final class AppEntry {
    public final String pkg;
    public final String label;
    public final ComponentName component;
    public final boolean tvNative;     // has a LEANBACK_LAUNCHER entry
    public final long installedAt, updatedAt;
    public String role;                // "plex", "anttube", "karinca", "karli", "vhs", "livetv" or null

    AppEntry(String pkg, String label, ComponentName c, boolean tvNative, long installedAt, long updatedAt) {
        this.pkg = pkg; this.label = label; this.component = c; this.tvNative = tvNative; this.installedAt = installedAt; this.updatedAt = updatedAt;
    }

    public Intent launchIntent() {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(tvNative ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER);
        i.setComponent(component);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return i;
    }

    public String key() { return component.flattenToShortString(); }
}
