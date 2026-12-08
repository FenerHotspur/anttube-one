package dk.anttube.one;

import android.view.KeyEvent;
import android.view.View;

public interface HomeTheme {
    String id();
    View build(Host host);
    /** Where focus lands after build / theme switch. */
    void focusDefault();
    /** Return true if consumed (used for blade switching, row jumps, back handling). */
    boolean onKey(int keyCode, KeyEvent e);
    /** Called each minute and on resume: refresh clock / status cheaply. */
    void tick();
    void release();
}
