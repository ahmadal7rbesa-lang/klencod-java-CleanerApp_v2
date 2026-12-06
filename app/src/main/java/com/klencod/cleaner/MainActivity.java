package com.klencod.cleaner;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private TextView permStatus, report;
    private Button permBtn;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private Button navButton(String text, int color, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(color);
        b.setPadding(dp(12), dp(14), dp(12), dp(14));
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle saved) {
        Utils.applyTheme(this);
        super.onCreate(saved);
        setTitle("منظف الجهاز");

        boolean dark = Utils.isDarkMode(this);
        int bgColor = dark ? 0xFF0F172A : 0xFFF1F5F9;
        int cardColor = dark ? 0xFF1E293B : 0xFFFFFFFF;
        int textPrimary = dark ? 0xFFF8FAFC : 0xFF0F172A;

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bgColor);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));
        sv.addView(root);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("منظف الجهاز");
        title.setTextSize(24);
        title.setTextColor(textPrimary);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(title);

        Button themeBtn = new Button(this);
        themeBtn.setText(dark ? "الوضع الفاتح" : "الوضع الداكن");
        themeBtn.setOnClickListener(v -> {
            Utils.setDarkMode(this, !Utils.isDarkMode(this));
            recreate();
        });
        topRow.addView(themeBtn);
        root.addView(topRow);

        permStatus = new TextView(this);
        permStatus.setPadding(0, dp(12), 0, dp(4));
        permStatus.setTextColor(textPrimary);
        root.addView(permStatus);

        permBtn = new Button(this);
        permBtn.setText("منح صلاحية الوصول للملفات");
        permBtn.setOnClickListener(v -> askPermission());
        root.addView(permBtn);

        report = new TextView(this);
        report.setTextSize(14);
        report.setTextColor(textPrimary);
        report.setBackgroundColor(cardColor);
        report.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams repLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        repLp.topMargin = dp(10);
        repLp.bottomMargin = dp(6);
        report.setLayoutParams(repLp);
        root.addView(report);

        root.addView(navButton("1) الصور والملفات المكررة والمعاينة", 0xFFD97706, v ->
                startActivity(new Intent(this, DuplicatesActivity.class))));

        root.addView(navButton("2) بقايا التطبيقات المحذوفة والمؤقتة", 0xFFDC2626, v ->
                startActivity(new Intent(this, LeftoversActivity.class))));

        root.addView(navButton("3) التطبيقات المثبتة وأيقوناتها وحجمها", 0xFF2563EB, v ->
                startActivity(new Intent(this, AppsActivity.class))));

        root.addView(navButton("4) معرض الصور المصغرة", 0xFF0D9488, v -> {
            Intent i = new Intent(this, MediaGalleryActivity.class);
            i.putExtra(MediaGalleryActivity.EXTRA_TYPE, MediaGalleryActivity.TYPE_IMAGES);
            startActivity(i);
        }));

        root.addView(navButton("5) معرض الفيديوهات والتشغيل", 0xFF7C3AED, v -> {
            Intent i = new Intent(this, MediaGalleryActivity.class);
            i.putExtra(MediaGalleryActivity.EXTRA_TYPE, MediaGalleryActivity.TYPE_VIDEOS);
            startActivity(i);
        }));

        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean ok = Utils.hasStorageAccess(this);
        permStatus.setText(ok
                ? "صلاحية الملفات: مفعّلة"
                : "صلاحية الملفات: غير مفعّلة. بدونها ما يقدر التطبيق يفحص ولا يحذف.");
        permBtn.setVisibility(ok ? View.GONE : View.VISIBLE);
        report.setText(buildReport());
    }

    private void askPermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refresh();
    }

    private String buildReport() {
        final String NL = System.lineSeparator();

        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long total = fs.getTotalBytes();
        long free = fs.getAvailableBytes();
        int freePct = total == 0 ? 0 : (int) (free * 100 / total);

        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);

        BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        int battery = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;

        StringBuilder sb = new StringBuilder();
        sb.append("تقرير حالة الجهاز").append(NL).append(NL);
        sb.append("الجهاز: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append(NL);
        sb.append("أندرويد: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")").append(NL);
        sb.append("التخزين: فاضي ").append(Utils.fmt(free)).append(" من ")
                .append(Utils.fmt(total)).append(" (").append(freePct).append("%)").append(NL);
        if (freePct < 15) {
            sb.append("تنبيه: المساحة الفاضية أقل من 15% وهذا يبطّئ الجهاز.").append(NL);
        }
        sb.append("الذاكرة RAM: متاح ").append(Utils.fmt(mi.availMem)).append(" من ")
                .append(Utils.fmt(mi.totalMem)).append(NL);
        if (mi.lowMemory) {
            sb.append("تنبيه: الذاكرة منخفضة الآن.").append(NL);
        }
        sb.append("البطارية: ").append(battery >= 0 ? battery + "%" : "غير متاح");
        return sb.toString();
    }
}