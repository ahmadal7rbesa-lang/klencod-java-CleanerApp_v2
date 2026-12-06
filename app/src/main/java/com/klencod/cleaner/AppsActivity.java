package com.klencod.cleaner;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppsActivity extends BaseListActivity {

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected String getScreenTitle() { return "التطبيقات المثبتة وأيقوناتها"; }
    @Override protected String getActionLabel() { return "إلغاء تثبيت المحدد"; }

    @Override
    protected void loadData() {
        items.clear();
        adapter.notifyDataSetChanged();
        statusText.setText("جاري جلب التطبيقات وأيقوناتها وأحجامها...");

        pool.execute(() -> {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            List<RowItem> result = new ArrayList<>();

            for (ApplicationInfo app : apps) {
                if (!Utils.isUserApp(pm, app)) continue;
                String name = pm.getApplicationLabel(app).toString();
                Drawable icon = Utils.getAppIcon(this, app.packageName);
                long size = Utils.getAppSize(app);
                result.add(new RowItem(name, app.packageName, app.sourceDir, size, icon, app.packageName));
            }
            Collections.sort(result, (a, b) -> Long.compare(b.size, a.size));

            ui.post(() -> {
                items.addAll(result);
                adapter.notifyDataSetChanged();
                refreshStatus();
            });
        });
    }

    @Override
    protected void executeAction(List<RowItem> selected) {
        for (RowItem r : selected) {
            String pkg = (String) r.tag;
            if (pkg != null) {
                Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
                startActivity(i);
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (adapter != null) loadData();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }
}
