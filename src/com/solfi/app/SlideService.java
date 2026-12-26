package com.solfi.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.io.File;
import java.util.*;

/** Entrega as fotos, uma a uma, para o AdapterViewFlipper do widget. */
public class SlideService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) {
        final int w = i.getIntExtra("w", 110), h = i.getIntExtra("h", 110);
        return new RemoteViewsFactory() {
            private final List<File> files = new ArrayList<File>();
            public void onCreate() { onDataSetChanged(); }
            public void onDataSetChanged() {
                files.clear();
                for (int n = 0; n < 8; n++) {
                    File f = new File(WidgetStore.dir(SlideService.this), "s_" + n + ".jpg");
                    if (f.exists()) files.add(f);
                }
            }
            public void onDestroy() { files.clear(); }
            public int getCount() { return files.size(); }
            public RemoteViews getViewAt(int n) {
                RemoteViews v = new RemoteViews(getPackageName(), R.layout.widget_slide);
                if (n < files.size()) {
                    Bitmap b = WidgetStore.decodeScaled(files.get(n), 400);
                    if (b != null) v.setImageViewBitmap(R.id.w_slide, SolWidget.background(b, w, h));
                }
                return v;
            }
            public RemoteViews getLoadingView() { return null; }
            public int getViewTypeCount() { return 1; }
            public long getItemId(int n) { return n; }
            public boolean hasStableIds() { return false; }
        };
    }
}
