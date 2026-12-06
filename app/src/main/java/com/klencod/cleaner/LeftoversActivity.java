package com.klencod.cleaner;

import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LeftoversActivity extends BaseListActivity {

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected String getScreenTitle() { return "بقايا التطبيقات والملفات المؤقتة"; }
    @Override protected String getActionLabel() { return "تنظيف المحدد"; }

    @Override
    protected void loadData() {
        items.clear();
        adapter.notifyDataSetChanged();
        statusText.setText("جاري فحص البقايا والملفات المؤقتة...");

        pool.execute(() -> {
            List<RowItem> found = new ArrayList<>();
            scan(Environment.getExternalStorageDirectory(), found, 0);
            ui.post(() -> {
                items.addAll(found);
                adapter.notifyDataSetChanged();
                refreshStatus();
            });
        });
    }

    private void scan(File dir, List<RowItem> out, int depth) {
        if (dir == null || !dir.exists() || depth > 5) return;
        File[] list = dir.listFiles();
        if (list == null) return;

        for (File f : list) {
            String path = f.getAbsolutePath();
            if (Utils.isProtected(this, path)) continue;
            String n = f.getName().toLowerCase(Locale.ROOT);
            boolean target = n.equals("cache") || n.equals("temp") || n.equals("tmp")
                    || n.endsWith(".tmp") || n.endsWith(".temp") || n.endsWith(".log") || n.endsWith(".apk");
            if (target) {
                long sz = f.isDirectory() ? Utils.dirSize(f) : f.length();
                if (sz > 0) out.add(new RowItem(f.getName(), f.getParent(), path, sz, null, f));
            } else if (f.isDirectory()) {
                scan(f, out, depth + 1);
            }
        }
    }

    @Override
    protected void executeAction(List<RowItem> selected) {
        int cleaned = 0;
        for (RowItem r : selected) {
            File f = (File) r.tag;
            if (f != null && f.exists() && deleteAll(f)) {
                items.remove(r);
                cleaned++;
            }
        }
        adapter.notifyDataSetChanged();
        refreshStatus();
        Toast.makeText(this, "تم تنظيف " + cleaned + " عنصر", Toast.LENGTH_SHORT).show();
    }

    private boolean deleteAll(File f) {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteAll(k);
        }
        return f.delete();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }
}
