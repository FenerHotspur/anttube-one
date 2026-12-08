package dk.anttube.one;

import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.view.Display;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything the Control Center shows. Each Item is tagged with what it REALLY does:
 *  DIRECT    – performed by ANTTUBE ONE itself through a public Android API
 *  TV_APP    – handed to the TV's own input/Live TV app through a public intent
 *  SETTINGS  – opens the matching Android Settings screen (no direct API exists)
 *  INFO      – read-only information
 *  NONE      – not exposed by Android to normal apps on this TV (shown, never faked)
 */
public final class TvSystem {
    public enum Kind { DIRECT, TV_APP, SETTINGS, INFO, NONE }

    public static final class Item {
        public final String title, value; public final Kind kind; public final Runnable action;
        Item(String t, String v, Kind k, Runnable a) { title = t; value = v; kind = k; action = a; }
    }

    /** Info-only row for other screens (e.g. Performance). */
    public static final class ItemPublic { final String t, v; public ItemPublic(String t, String v) { this.t = t; this.v = v; } public Item item() { return new Item(t, v, Kind.INFO, null); } }

    private final Context c;
    private final PackageManager pm;
    public TvSystem(Context c) { this.c = c.getApplicationContext(); pm = c.getPackageManager(); }

    // ---------- helpers ----------
    public boolean start(Intent i) {
        try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); return true; }
        catch (ActivityNotFoundException | SecurityException e) { return false; }
    }
    private boolean resolvable(Intent i) { return i.resolveActivity(pm) != null; }
    private Item settings(String title, String value, String... actions) {
        for (String a : actions) {
            final Intent i = new Intent(a);
            if (resolvable(i)) return new Item(title, value, Kind.SETTINGS, () -> start(i));
        }
        return new Item(title, value + " · settings screen not found on this TV", Kind.NONE, null);
    }

    // ---------- SOURCES ----------
    public List<TvInputInfo> inputs() {
        List<TvInputInfo> out = new ArrayList<>();
        try {
            TvInputManager tim = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
            if (tim != null) out.addAll(tim.getTvInputList());
        } catch (Throwable ignored) {}
        return out;
    }

    public String inputLabel(TvInputInfo in) {
        CharSequence l = null;
        try { l = in.loadCustomLabel(c); } catch (Throwable ignored) {}
        if (l == null || l.length() == 0) try { l = in.loadLabel(c); } catch (Throwable ignored) {}
        return l == null ? in.getId() : l.toString();
    }

    public static String typeName(int t) {
        switch (t) {
            case TvInputInfo.TYPE_HDMI: return "HDMI";
            case TvInputInfo.TYPE_TUNER: return "Tuner";
            case TvInputInfo.TYPE_COMPOSITE: return "Composite";
            case TvInputInfo.TYPE_COMPONENT: return "Component";
            case TvInputInfo.TYPE_VGA: return "VGA";
            case TvInputInfo.TYPE_SCART: return "SCART";
            case TvInputInfo.TYPE_DISPLAY_PORT: return "DisplayPort";
            default: return "Input";
        }
    }

    /** Public, documented way to switch to a passthrough input (HDMI): the TV's input app handles it. */
    public boolean switchToInput(TvInputInfo in) {
        Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(in.getId()));
        return start(i);
    }

    public List<Item> sources(AppRepo apps) {
        List<Item> out = new ArrayList<>();
        int hdmi = 0;
        for (final TvInputInfo in : inputs()) {
            boolean pass = in.isPassthroughInput();
            if (in.getType() == TvInputInfo.TYPE_HDMI) hdmi++;
            String v = typeName(in.getType()) + (pass ? " · passthrough" : " · channels") ;
            if (pass) out.add(new Item(inputLabel(in), v, Kind.TV_APP, () -> switchToInput(in)));
            else out.add(new Item(inputLabel(in), v, Kind.INFO, null));
        }
        if (hdmi == 0) {
            for (int n = 1; n <= 3; n++)
                out.add(new Item("HDMI " + n, "This TV does not publish HDMI inputs to apps (TvInputManager empty)", Kind.NONE, null));
        }
        final AppEntry live = apps.byRole.get("livetv");
        if (live != null) out.add(new Item("Live TV", live.label, Kind.TV_APP, () -> start(live.launchIntent())));
        else {
            final Intent i = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI);
            if (resolvable(i)) out.add(new Item("Live TV", "TV app", Kind.TV_APP, () -> start(i)));
            else out.add(new Item("Live TV", "No Live TV app found", Kind.NONE, null));
        }
        out.add(settings("Input settings", "Android TV inputs screen", "android.settings.TV_INPUT_SETTINGS",
                "com.android.tv.settings.inputs", Settings.ACTION_SETTINGS));
        return out;
    }

    // ---------- AUDIO ----------
    public List<Item> audio() {
        final AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        List<Item> out = new ArrayList<>();
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC), max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        out.add(new Item("Volume +", "Now " + v + " / " + max, Kind.DIRECT,
                () -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)));
        out.add(new Item("Volume −", "Shows the TV volume bar", Kind.DIRECT,
                () -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)));
        out.add(new Item("Mute / unmute", am.isStreamMute(AudioManager.STREAM_MUSIC) ? "Muted" : "Sound on", Kind.DIRECT,
                () -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)));
        StringBuilder outs = new StringBuilder(); boolean arc = false, earc = false;
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_HDMI_ARC) arc = true;
            if (Build.VERSION.SDK_INT >= 31 && t == AudioDeviceInfo.TYPE_HDMI_EARC) earc = true;
            String n = audioType(t);
            if (outs.indexOf(n) < 0) { if (outs.length() > 0) outs.append(", "); outs.append(n); }
        }
        out.add(new Item("Available outputs", outs.length() == 0 ? "None reported" : outs.toString(), Kind.INFO, null));
        out.add(new Item("HDMI ARC / eARC", earc ? "eARC device connected" : arc ? "ARC device connected" : "No ARC/eARC device reported right now", Kind.INFO, null));
        out.add(settings("Audio output selection", "Android does not let apps pick the TV speaker/ARC route", Settings.ACTION_SOUND_SETTINGS));
        out.add(settings("Sound settings", "Android sound screen", Settings.ACTION_SOUND_SETTINGS));
        return out;
    }

    private static String audioType(int t) {
        switch (t) {
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER: return "TV speakers";
            case AudioDeviceInfo.TYPE_HDMI: return "HDMI";
            case AudioDeviceInfo.TYPE_HDMI_ARC: return "HDMI ARC";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: return "Bluetooth";
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: case AudioDeviceInfo.TYPE_WIRED_HEADSET: return "Headphones";
            case AudioDeviceInfo.TYPE_LINE_DIGITAL: return "Optical/SPDIF";
            case AudioDeviceInfo.TYPE_USB_DEVICE: case AudioDeviceInfo.TYPE_USB_HEADSET: return "USB audio";
            default: return t == 29 ? "HDMI eARC" : "Other(" + t + ")";
        }
    }

    // ---------- DISPLAY ----------
    @SuppressWarnings("deprecation")
    public List<Item> display() {
        List<Item> out = new ArrayList<>();
        Display d = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
        Display.Mode m = d.getMode();
        int maxW = 0, maxH = 0;
        for (Display.Mode s : d.getSupportedModes()) if (s.getPhysicalWidth() * s.getPhysicalHeight() > maxW * maxH) { maxW = s.getPhysicalWidth(); maxH = s.getPhysicalHeight(); }
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        out.add(new Item("Output mode", m.getPhysicalWidth() + "×" + m.getPhysicalHeight() + " @ " + Math.round(m.getRefreshRate()) + " Hz", Kind.INFO, null));
        out.add(new Item("Panel maximum", maxW + "×" + maxH + " (" + d.getSupportedModes().length + " modes)", Kind.INFO, null));
        out.add(new Item("Interface", dm.widthPixels + "×" + dm.heightPixels + " · " + dm.densityDpi + " dpi", Kind.INFO, null));
        String hdr = "Not reported";
        try {
            Display.HdrCapabilities hc = d.getHdrCapabilities();
            if (hc != null && hc.getSupportedHdrTypes().length > 0) {
                StringBuilder sb = new StringBuilder();
                for (int t : hc.getSupportedHdrTypes()) { if (sb.length() > 0) sb.append(", ");
                    sb.append(t == 1 ? "Dolby Vision" : t == 2 ? "HDR10" : t == 3 ? "HLG" : t == 4 ? "HDR10+" : "type " + t); }
                hdr = sb.toString();
            }
        } catch (Throwable ignored) {}
        out.add(new Item("HDR", hdr, Kind.INFO, null));
        out.add(settings("Display settings", "Resolution / screen", Settings.ACTION_DISPLAY_SETTINGS));
        out.add(settings("Picture settings", "Manufacturer screen if published, else Display", "android.settings.PICTURE_SETTINGS",
                "com.android.tv.action.VIEW_PICTURE_SETTINGS", Settings.ACTION_DISPLAY_SETTINGS));
        return out;
    }

    // ---------- NETWORK ----------
    @SuppressWarnings("deprecation")
    public List<Item> network() {
        List<Item> out = new ArrayList<>();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm.getActiveNetwork();
        NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
        boolean wifi = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean eth = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
        boolean internet = nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        out.add(new Item("Connection", n == null ? "Offline" : (eth ? "Ethernet" : wifi ? "Wi-Fi" : "Other") + (internet ? " · internet OK" : " · no internet"), Kind.INFO, null));
        String sig = "—";
        if (wifi) try {
            WifiManager wm = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            int lvl = WifiManager.calculateSignalLevel(wm.getConnectionInfo().getRssi(), 5);
            sig = wm.getConnectionInfo().getRssi() + " dBm · " + "▮▮▮▮▮".substring(0, Math.max(1, lvl)) + " · " + wm.getConnectionInfo().getLinkSpeed() + " Mbps";
        } catch (Throwable ignored) {}
        out.add(new Item("Wi-Fi", wifi ? sig : "Not in use", Kind.INFO, null));
        out.add(new Item("Ethernet", eth ? "Connected" : "Not connected", Kind.INFO, null));
        String ip = "—";
        LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
        if (lp != null) for (LinkAddress la : lp.getLinkAddresses())
            if (la.getAddress() instanceof java.net.Inet4Address) ip = la.getAddress().getHostAddress();
        out.add(new Item("IP address", ip, Kind.INFO, null));
        out.add(settings("Network settings", "Wi-Fi / Ethernet screen", Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS));
        return out;
    }

    // ---------- SYSTEM ----------
    public List<Item> system() {
        List<Item> out = new ArrayList<>();
        out.add(new Item("Device", Build.MANUFACTURER + " " + Build.MODEL, Kind.INFO, null));
        out.add(new Item("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ") · " + Build.SUPPORTED_ABIS[0], Kind.INFO, null));
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo(); am.getMemoryInfo(mi);
        out.add(new Item("Memory", gb(mi.availMem) + " free of " + gb(mi.totalMem) + (mi.lowMemory ? " · LOW" : ""), Kind.INFO, null));
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        out.add(new Item("Storage", gb(fs.getAvailableBytes()) + " free of " + gb(fs.getTotalBytes()), Kind.INFO, null));
        out.add(settings("Android settings", "Main settings", Settings.ACTION_SETTINGS));
        out.add(settings("Installed applications", "App list", Settings.ACTION_APPLICATION_SETTINGS, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        out.add(settings("Storage settings", "Storage screen", Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        out.add(settings("About this TV", "Device info / updates", Settings.ACTION_DEVICE_INFO_SETTINGS));
        out.add(new Item("Restart TV", "Requires a system permission apps cannot hold — use the remote's power menu", Kind.NONE, null));
        return out;
    }

    public String statusLine() {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities nc = cm.getActiveNetwork() == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
        String net = nc == null ? "OFFLINE" : nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "ETHERNET" : nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "WI-FI" : "ONLINE";
        return net;
    }

    public String memShort() {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo(); am.getMemoryInfo(mi);
        return gb(mi.availMem) + " / " + gb(mi.totalMem);
    }

    public static String gb(long b) { return String.format(Locale.US, b >= 1L << 30 ? "%.1f GB" : "%.0f MB", b >= 1L << 30 ? b / 1073741824f : b / 1048576f); }
}
