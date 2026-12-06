package com.klencod.cleaner;

import android.app.AlertDialog;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MediaGalleryActivity extends BaseListActivity {

    public static final String EXTRA_TYPE = "type";
    public static final String TYPE_IMAGES = "images";
    public static final String TYPE_VIDEOS = "videos";

    private String type = TYPE_IMAGES;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        String passed = getIntent().getStringExtra(EXTRA_TYPE);
        if (TYPE_VIDEOS.equals(passed)) type = TYPE_VIDEOS;
        super.onCreate(savedInstanceState);
    }

    @Override protected String getScreenTitle() {
        return TYPE_VIDEOS.equals(type) ? "معرض الفيديوهات والتشغيل" : "معرض الصور المصغرة";
    }

    @Override protected String getActionLabel() { return "حذف المحدد"; }

    @Override
    protected void loadData() {
        items.clear();
        adapter.notifyDataSetChanged();
        statusText.setText("جاري تحميل المعاينات...");

        pool.execute(() -> {
            List<RowItem> loaded = TYPE_VIDEOS.equals(type) ? loadVideos() : loadImages();
            ui.post(() -> {
                items.addAll(loaded);
                adapter.notifyDataSetChanged();
                refreshStatus();
            });
        });
    }

    private List<RowItem> loadImages() {
        List<RowItem> list = new ArrayList<>();
        Uri uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATA, MediaStore.Images.Media.SIZE};
        try (Cursor c = getContentResolver().query(uri, cols, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    String path = c.getString(1);
                    long size = c.getLong(2);
                    if (path == null) continue;
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inSampleSize = 8;
                    Bitmap b = BitmapFactory.decodeFile(path, o);
                    Drawable thumb = b != null ? new BitmapDrawable(getResources(), b) : null;
                    list.add(new RowItem(name, path, path, size, thumb, path));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    private List<RowItem> loadVideos() {
        List<RowItem> list = new ArrayList<>();
        Uri uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DATA, MediaStore.Video.Media.SIZE};
        try (Cursor c = getContentResolver().query(uri, cols, null, null, MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    String path = c.getString(1);
                    long size = c.getLong(2);
                    if (path == null) continue;
                    Bitmap b = ThumbnailUtils.createVideoThumbnail(path, MediaStore.Video.Thumbnails.MINI_KIND);
                    Drawable thumb = b != null ? new BitmapDrawable(getResources(), b) : null;
                    list.add(new RowItem(name, path, path, size, thumb, path));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    @Override
    protected void onRowClick(int position, RowItem item) {
        if (TYPE_VIDEOS.equals(type)) {
            VideoView vv = new VideoView(this);
            MediaController mc = new MediaController(this);
            mc.setAnchorView(vv);
            vv.setMediaController(mc);
            vv.setVideoPath(item.path);
            vv.start();

            new AlertDialog.Builder(this)
                    .setTitle("تشغيل الفيديو")
                    .setView(vv)
                    .setMessage(item.title)
                    .setPositiveButton(item.checked ? "إلغاء التحديد" : "تحديد للحذف", (d, w) -> {
                        vv.stopPlayback();
                        super.onRowClick(position, item);
                    })
                    .setNegativeButton("إغلاق", (d, w) -> vv.stopPlayback())
                    .show();
        } else {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(BitmapFactory.decodeFile(item.path));
            iv.setAdjustViewBounds(true);

            new AlertDialog.Builder(this)
                    .setTitle("معاينة الصورة")
                    .setView(iv)
                    .setMessage(item.title + "\nالحجم: " + Utils.fmt(item.size))
                    .setPositiveButton(item.checked ? "إلغاء التحديد" : "تحديد للحذف", (d, w) -> super.onRowClick(position, item))
                    .setNegativeButton("إغلاق", null)
                    .show();
        }
    }

    @Override
    protected void executeAction(List<RowItem> selected) {
        int count = 0;
        for (RowItem r : selected) {
            if (r.path != null && !Utils.isProtected(this, r.path)) {
                File f = new File(r.path);
                if (f.exists() && f.delete()) {
                    try {
                        getContentResolver().delete(
                                TYPE_VIDEOS.equals(type) ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                MediaStore.MediaColumns.DATA + "=?",
                                new String[]{r.path}
                        );
                    } catch (Exception ignored) {}
                    items.remove(r);
                    count++;
                }
            }
        }
        adapter.notifyDataSetChanged();
        refreshStatus();
        Toast.makeText(this, "تم حذف " + count + " ملف", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }
}
