package com.klencod.cleaner;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Environment;
import android.view.Window;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class Utils {

    private static final String PREFS = "cleaner_prefs";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_PROTECTED = "protected_paths";
    private static final ConcurrentHashMap<String, Drawable> ICON_CACHE = new ConcurrentHashMap<>();

    public static boolean hasStorageAccess(Context context) {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static String fmt(long bytes) {
        if (bytes <= 0) return "0 B";
        final String[] units = {"B", "KB", "MB", "GB", "TB"};
        int idx = (int) (Math.log10(bytes) / Math.log10(1024));
        idx = Math.min(idx, units.length - 1);
        double val = bytes / Math.pow(1024, idx);
        return String.format(Locale.US, "%.2f %s", val, units[idx]);
    }

    public static boolean isDarkMode(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DARK, true);
    }

    public static void setDarkMode(Context context, boolean dark) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, dark).apply();
        AppCompatDelegate.setDefaultNightMode(dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    public static void applyTheme(Activity activity) {
        boolean dark = isDarkMode(activity);
        AppCompatDelegate.setDefaultNightMode(dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Window w = activity.getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(dark ? 0xFF0F172A : 0xFFF1F5F9);
            w.setNavigationBarColor(dark ? 0xFF0F172A : 0xFFF1F5F9);
        }
    }

    public static boolean isProtected(Context context, String path) {
        if (path == null) return false;
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> protectedSet = sp.getStringSet(KEY_PROTECTED, new HashSet<String>());
        if (protectedSet.contains(path)) return true;

        String lower = path.toLowerCase(Locale.ROOT);
        return lower.contains("/whatsapp/databases")
                || (lower.contains("/dcim/camera") && lower.endsWith(".nomedia"))
                || lower.contains("/android/data");
    }

    public static void toggleProtect(Context context, String path) {
        if (path == null) return;
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(sp.getStringSet(KEY_PROTECTED, new HashSet<String>()));
        if (set.contains(path)) set.remove(path);
        else set.add(path);
        sp.edit().putStringSet(KEY_PROTECTED, set).apply();
    }

    public static Drawable getAppIcon(Context context, String pkg) {
        if (pkg == null) return null;
        Drawable cached = ICON_CACHE.get(pkg);
        if (cached != null) return cached;
        try {
            Drawable icon = context.getPackageManager().getApplicationIcon(pkg);
            ICON_CACHE.put(pkg, icon);
            return icon;
        } catch (Exception e) {
            return null;
        }
    }

    public static long getAppSize(ApplicationInfo info) {
        long total = 0;
        if (info == null) return 0;
        if (info.sourceDir != null) {
            File f = new File(info.sourceDir);
            if (f.exists()) total += f.length();
        }
        if (info.splitSourceDirs != null) {
            for (String s : info.splitSourceDirs) {
                File f = new File(s);
                if (f.exists()) total += f.length();
            }
        }
        return total;
    }

    public static long dirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long total = 0;
        File[] list = dir.listFiles();
        if (list != null) {
            for (File f : list) total += dirSize(f);
        }
        return total;
    }

    public static boolean isUserApp(PackageManager pm, ApplicationInfo info) {
        if ((info.flags & ApplicationInfo.FLAG_SYSTEM) == 0) return true;
        try {
            PackageInfo pi = pm.getPackageInfo(info.packageName, 0);
            return pi != null && (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static String fileSignature(File f) {
        long len = f.length();
        try (FileInputStream fis = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(String.valueOf(len).getBytes("UTF-8"));
            byte[] buf = new byte[8192];
            int n = fis.read(buf);
            if (n > 0) md.update(buf, 0, n);
            if (len > 16384) {
                fis.getChannel().position(len - 8192);
                n = fis.read(buf);
                if (n > 0) md.update(buf, 0, n);
            }
            byte[] dig = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return len + "_" + f.getName();
        }
    }
}
