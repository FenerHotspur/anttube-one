package dk.anttube.one;

import dk.anttube.one.themes.BladeTheme;
import dk.anttube.one.themes.CinemaTheme;
import dk.anttube.one.themes.GlassTheme;
import dk.anttube.one.themes.OriginalTheme;
import dk.anttube.one.themes.PlayTheme;
import dk.anttube.one.themes.SignalTheme;

public final class Themes {
    public static final String[] IDS = {"original", "blade", "play", "cinema", "signal", "glass"};
    public static final String[] NAMES = {"ANTTUBE Original", "Blade", "PLAY", "Cinema", "Signal", "Glass"};
    public static final int[] ACCENTS = {0xFFE8B04A, 0xFF7ED957, 0xFFFFFFFF, 0xFFD9B27C, 0xFFFF6A1A, 0xFFBFD7FF};

    public static HomeTheme create(String id) {
        switch (id) {
            case "blade": return new BladeTheme();
            case "play": return new PlayTheme();
            case "cinema": return new CinemaTheme();
            case "signal": return new SignalTheme();
            case "glass": return new GlassTheme();
            default: return new OriginalTheme();
        }
    }
    public static int index(String id) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i; return 0; }
}
