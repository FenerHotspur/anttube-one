package dk.anttube.one;

import android.content.Context;
import java.util.List;

/** What every theme may use. Themes never touch the Activity directly. */
public interface Host {
    Context ctx();
    AppRepo apps();
    IconCache icons();
    List<String> recents();
    void launch(AppEntry e);
    void openControlCenter(String section);
    void openThemePicker();
    TvSystem sys();
}
