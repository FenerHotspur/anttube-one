package dk.anttube.one.themes;

import android.content.Context;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;

/** Horizontal row that remembers its last focused tile, so UP/DOWN between rows feels stable. */
class TileRow {
    final HorizontalScrollView scroll; final LinearLayout strip; final List<View> tiles = new ArrayList<>();
    View last;

    TileRow(Context c) {
        scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false); scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false); scroll.setClipChildren(false);
        strip = new LinearLayout(c); strip.setClipChildren(false);
        scroll.addView(strip);
    }

    void add(View tile, LinearLayout.LayoutParams lp) {
        final View.OnFocusChangeListener prev = tile.getOnFocusChangeListener();
        tile.setOnFocusChangeListener((v, has) -> { if (prev != null) prev.onFocusChange(v, has); if (has) last = v; });
        strip.addView(tile, lp); tiles.add(tile);
    }

    boolean owns(View f) { return f != null && f.getParent() == strip; }
    boolean focus() { View t = last != null ? last : tiles.isEmpty() ? null : tiles.get(0); return t != null && t.requestFocus(); }
    boolean isFirst(View f) { return !tiles.isEmpty() && tiles.get(0) == f; }
    boolean isLast(View f) { return !tiles.isEmpty() && tiles.get(tiles.size() - 1) == f; }
    void home() { scroll.smoothScrollTo(0, 0); if (!tiles.isEmpty()) tiles.get(0).requestFocus(); }
}
