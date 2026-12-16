package app.pinguard;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private boolean ok, asking;
    protected void onResume() {
        super.onResume();
        if (!ok && !asking) { asking = true; startActivityForResult(new Intent(this, LockActivity.class), 1); }
    }
    protected void onStop() { super.onStop(); if (ok) finish(); }
    protected void onActivityResult(int q, int r, Intent d) {
        asking = false;
        if (r == RESULT_OK) { ok = true; show(); } else finish();
    }
    private void button(LinearLayout v, String text, Runnable run) {
        Button b = new Button(this); b.setText(text); b.setOnClickListener(x -> run.run()); v.addView(b);
    }
    private EditText field(LinearLayout v, String label, String value, boolean number) {
        TextView t = new TextView(this); t.setText(label); v.addView(t);
        EditText e = new EditText(this); e.setText(value); e.setSingleLine();
        if (number) e.setInputType(2);
        v.addView(e); return e;
    }
    private void settings(SharedPreferences sp) {
        LinearLayout v = new LinearLayout(this); v.setOrientation(1); v.setPadding(40, 20, 40, 20);
        EditText fmt = field(v, "Code format: dd=day, hh=12h, HH=24h, mm=minute. Extra digits are your secret, e.g. 77ddhhmm",
                sp.getString("fmt", "ddhhmm"), false);
        EditText delay = field(v, "Relock after (seconds, 0 = immediately)", "" + sp.getInt("delay", 0), true);
        EditText tries = field(v, "Wrong tries before cooldown (1-50)", "" + sp.getInt("tryMax", 10), true);
        EditText max = field(v, "Longest cooldown (minutes, 1-60)", "" + sp.getInt("max", 10), true);
        CheckBox fp = new CheckBox(this); fp.setText("Allow fingerprint");
        fp.setChecked(sp.getBoolean("useFp", true)); v.addView(fp);
        ScrollView s = new ScrollView(this); s.addView(v);
        new android.app.AlertDialog.Builder(this).setTitle("Settings").setView(s)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (dlg, w) -> {
                try {
                    String f = fmt.getText().toString();
                    int d = Integer.parseInt(delay.getText().toString());
                    int n = Integer.parseInt(tries.getText().toString());
                    int c = Integer.parseInt(max.getText().toString());
                    if (!f.matches("(dd|hh|HH|mm|[0-9]){4,16}") || d < 0 || d > 86400 || n < 1 || n > 50 || c < 1 || c > 60)
                        throw new IllegalArgumentException();
                    sp.edit().putString("fmt", f).putInt("delay", d).putInt("tryMax", n)
                      .putInt("max", c).putBoolean("useFp", fp.isChecked()).apply();
                    String now = new java.text.SimpleDateFormat(f, Locale.US).format(new Date());
                    new android.app.AlertDialog.Builder(this).setMessage("Saved. Code right now: " + now)
                        .setPositiveButton("OK", null).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Invalid value, nothing saved", 1).show();
                }
            }).show();
    }
    private void show() {
        LinearLayout v = new LinearLayout(this); v.setOrientation(1); v.setPadding(30, 80, 30, 80);
        ComponentName admin = new ComponentName(this, Admin.class);
        button(v, "1. Enable device admin", () -> startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)));
        button(v, "2. Enable accessibility", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button(v, "Remove admin (to uninstall)", () -> getSystemService(DevicePolicyManager.class).removeActiveAdmin(admin));
        SharedPreferences sp = getSharedPreferences("p", 0);
        button(v, "Settings", () -> settings(sp));
        Set<String> locked = new HashSet<>(sp.getStringSet("locked", new HashSet<>()));
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort(Comparator.comparing(a -> a.loadLabel(pm).toString().toLowerCase()));
        for (ResolveInfo a : apps) {
            String p = a.activityInfo.packageName;
            if (p.equals(getPackageName())) continue;
            CheckBox c = new CheckBox(this); c.setText(a.loadLabel(pm)); c.setChecked(locked.contains(p));
            c.setOnCheckedChangeListener((x, on) -> {
                if (on) locked.add(p); else locked.remove(p);
                sp.edit().putStringSet("locked", new HashSet<>(locked)).apply();
            });
            v.addView(c);
        }
        ScrollView s = new ScrollView(this); s.addView(v); setContentView(s);
    }
}
