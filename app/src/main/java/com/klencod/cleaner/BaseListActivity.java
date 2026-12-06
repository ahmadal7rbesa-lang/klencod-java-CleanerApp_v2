package com.klencod.cleaner;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseListActivity extends AppCompatActivity {

    public static class RowItem {
        public final String title;
        public final String subtitle;
        public final String path;
        public final long size;
        public final Drawable icon;
        public final Object tag;
        public boolean checked;

        public RowItem(String title, String subtitle, String path, long size, Drawable icon, Object tag) {
            this.title = title;
            this.subtitle = subtitle;
            this.path = path;
            this.size = size;
            this.icon = icon;
            this.tag = tag;
        }
    }

    protected final List<RowItem> items = new ArrayList<>();
    protected ListView listView;
    protected TextView statusText;
    protected RowAdapter adapter;

    protected int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Utils.applyTheme(this);
        super.onCreate(savedInstanceState);
        setTitle(getScreenTitle());

        boolean dark = Utils.isDarkMode(this);
        int bg = dark ? 0xFF0F172A : 0xFFF1F5F9;
        int card = dark ? 0xFF1E293B : 0xFFFFFFFF;
        int fg = dark ? 0xFFF8FAFC : 0xFF0F172A;
        int subFg = dark ? 0xFF94A3B8 : 0xFF475569;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(bg);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        Button back = new Button(this);
        back.setText("رجوع");
        back.setOnClickListener(v -> finish());
        top.addView(back);

        TextView header = new TextView(this);
        header.setText(getScreenTitle());
        header.setTextSize(19);
        header.setTextColor(fg);
        header.setPadding(dp(12), 0, dp(12), 0);
        header.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(header);

        Button selectAll = new Button(this);
        selectAll.setText("تحديد الكل");
        selectAll.setOnClickListener(v -> toggleSelectAll());
        top.addView(selectAll);

        root.addView(top);

        statusText = new TextView(this);
        statusText.setText("جاري الفحص...");
        statusText.setTextColor(subFg);
        statusText.setTextSize(13);
        statusText.setPadding(dp(4), dp(8), dp(4), dp(8));
        root.addView(statusText);

        listView = new ListView(this);
        listView.setDividerHeight(dp(6));
        listView.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new RowAdapter(card, fg, subFg);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((p, v, pos, id) -> onRowClick(pos, items.get(pos)));
        root.addView(listView);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(0, dp(8), 0, 0);

        Button protectBtn = new Button(this);
        protectBtn.setText("حماية / فك حماية");
        protectBtn.setBackgroundColor(0xFF0284C7);
        protectBtn.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pLp.rightMargin = dp(4);
        protectBtn.setLayoutParams(pLp);
        protectBtn.setOnClickListener(v -> protectSelected());
        bottom.addView(protectBtn);

        Button actionBtn = new Button(this);
        actionBtn.setText(getActionLabel());
        actionBtn.setBackgroundColor(0xFFDC2626);
        actionBtn.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        aLp.leftMargin = dp(4);
        actionBtn.setLayoutParams(aLp);
        actionBtn.setOnClickListener(v -> confirmAction());
        bottom.addView(actionBtn);

        root.addView(bottom);
        setContentView(root);
        loadData();
    }

    protected void onRowClick(int position, RowItem item) {
        if (item.path != null && Utils.isProtected(this, item.path)) {
            Toast.makeText(this, "عنصر محمي من الحذف. اضغط (حماية / فك حماية) أولاً.", Toast.LENGTH_SHORT).show();
            return;
        }
        item.checked = !item.checked;
        adapter.notifyDataSetChanged();
        refreshStatus();
    }

    private void toggleSelectAll() {
        boolean anyUnchecked = false;
        for (RowItem r : items) {
            if (r.path != null && Utils.isProtected(this, r.path)) continue;
            if (!r.checked) {
                anyUnchecked = true;
                break;
            }
        }
        for (RowItem r : items) {
            if (r.path != null && Utils.isProtected(this, r.path)) continue;
            r.checked = anyUnchecked;
        }
        adapter.notifyDataSetChanged();
        refreshStatus();
    }

    private void protectSelected() {
        int changed = 0;
        for (RowItem r : items) {
            if (r.checked && r.path != null) {
                Utils.toggleProtect(this, r.path);
                r.checked = false;
                changed++;
            }
        }
        adapter.notifyDataSetChanged();
        refreshStatus();
        Toast.makeText(this, changed > 0 ? "تم تحديث الحماية لـ " + changed + " عنصر" : "حدد عنصراً أولاً", Toast.LENGTH_SHORT).show();
    }

    private void confirmAction() {
        List<RowItem> chosen = new ArrayList<>();
        long bytes = 0;
        for (RowItem r : items) {
            if (r.checked && (r.path == null || !Utils.isProtected(this, r.path))) {
                chosen.add(r);
                bytes += r.size;
            }
        }
        if (chosen.isEmpty()) {
            Toast.makeText(this, "لم يتم تحديد أي عنصر قابل للتنفيذ", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("تأكيد التنفيذ")
                .setMessage("عدد العناصر المحددة: " + chosen.size() + "\nالحجم الإجمالي: " + Utils.fmt(bytes) + "\nهل تريد المتابعة؟")
                .setPositiveButton("نعم، نفّذ", (d, w) -> executeAction(chosen))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    protected void refreshStatus() {
        long total = 0, selBytes = 0;
        int selCount = 0;
        for (RowItem r : items) {
            total += r.size;
            if (r.checked) {
                selCount++;
                selBytes += r.size;
            }
        }
        statusText.setText("الكل: " + items.size() + " (" + Utils.fmt(total) + ") | المحدد: " + selCount + " (" + Utils.fmt(selBytes) + ")");
    }

    protected abstract String getScreenTitle();
    protected abstract String getActionLabel();
    protected abstract void loadData();
    protected abstract void executeAction(List<RowItem> selected);

    private class RowAdapter extends BaseAdapter {
        private final int cardColor, fg, subFg;

        RowAdapter(int cardColor, int fg, int subFg) {
            this.cardColor = cardColor;
            this.fg = fg;
            this.subFg = subFg;
        }

        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            RowItem item = items.get(position);
            boolean isProt = item.path != null && Utils.isProtected(BaseListActivity.this, item.path);

            LinearLayout row = new LinearLayout(BaseListActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(cardColor);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));

            CheckBox cb = new CheckBox(BaseListActivity.this);
            cb.setChecked(item.checked && !isProt);
            cb.setEnabled(!isProt);
            cb.setClickable(false);
            row.addView(cb);

            ImageView iv = new ImageView(BaseListActivity.this);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(44), dp(44));
            ivLp.setMargins(dp(8), 0, dp(8), 0);
            iv.setLayoutParams(ivLp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (item.icon != null) iv.setImageDrawable(item.icon);
            else iv.setImageResource(android.R.drawable.ic_menu_gallery);
            row.addView(iv);

            LinearLayout col = new LinearLayout(BaseListActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView t1 = new TextView(BaseListActivity.this);
            t1.setText(item.title + (isProt ? " [محمي]" : ""));
            t1.setTextColor(isProt ? 0xFF38BDF8 : fg);
            t1.setTextSize(15);
            col.addView(t1);

            TextView t2 = new TextView(BaseListActivity.this);
            t2.setText(item.subtitle + " • " + Utils.fmt(item.size));
            t2.setTextColor(subFg);
            t2.setTextSize(12);
            col.addView(t2);

            row.addView(col);
            return row;
        }
    }
}
