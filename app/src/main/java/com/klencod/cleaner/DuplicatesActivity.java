package com.klencod.cleaner;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DuplicatesActivity extends BaseListActivity {

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected String getScreenTitle() { return "الملفات المكررة والمعاينة"; }
    @Override protected String getActionLabel() { return "حذف المكرر المحدد"; }

    @Override
    protected void loadData() {
        items.clear();
        adapter.notifyDataSetChanged();
        statusText.setText("جاري فحص الملفات المكررة...");

        pool.execute(() -> {
            Map<String, List<File>> map = new HashMap<>();
            scan(Environment.getExternalStorageDirectory(), map);
            List<RowItem> dups = new ArrayList<>();

            for (List<File> grp : map.values()) {
                if (grp.size() > 1) {
                    for (int i = 1; i < grp.size(); i++) {
                        File f = grp.get(i);
                        dups.add(new RowItem(f.getName(), f.getParent(), f.getAbsolutePath(), f.length(), thumb(f), f));
                    }
                }
            }
            ui.post(() -> {
                items.addAll(dups);
                adapter.notifyDataSetChanged();
                refreshStatus();
            });
        });
    }

    private void scan(File dir, Map<String, List<File>> map) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (!n.startsWith(".") && !n.equals("android")) scan(f, map);
            } else if (f.length() > 10240) {
                String sig = Utils.fileSignature(f);
                map.computeIfAbsent(sig, k -> new ArrayList<>()).add(f);
            }
        }
    }

    private Drawable thumb(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        if (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 8;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (b != null) return new BitmapDrawable(getResources(), b);
        }
        return null;
    }

    @Override
    protected void onRowClick(int position, RowItem item) {
        File f = (File) item.tag;
        if (f != null && thumb(f) != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(BitmapFactory.decodeFile(f.getAbsolutePath()));
            iv.setAdjustViewBounds(true);

            new AlertDialog.Builder(this)
                    .setTitle("معاينة الملف المكرر")
                    .setView(iv)
                    .setMessage(f.getAbsolutePath() + "\nالحجم: " + Utils.fmt(f.length()))
                    .setPositiveButton(item.checked ? "إلغاء التحديد" : "تحديد للحذف", (d, w) -> super.onRowClick(position, item))
                    .setNegativeButton("إغلاق", null)
                    .show();
        } else {
            super.onRowClick(position, item);
        }
    }

    @Override
    protected void executeAction(List<RowItem> selected) {
        int del = 0;
        for (RowItem r : selected) {
            File f = (File) r.tag;
            if (f != null && f.exists() && !Utils.isProtected(this, f.getAbsolutePath()) && f.delete()) {
                items.remove(r);
                del++;
            }
        }
        adapter.notifyDataSetChanged();
        refreshStatus();
        Toast.makeText(this, "تم حذف " + del + " ملف مكرر", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }
}
