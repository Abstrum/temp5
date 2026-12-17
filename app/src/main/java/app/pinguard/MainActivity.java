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
    private EditText field(LinearLayout v, String label, String value, int type) {
        TextView t = Ui.text(this, label, 13, Ui.DIM); t.setGravity(3); Ui.add(v, t);
        EditText e = new EditText(this); e.setText(value); e.setSingleLine(); e.setInputType(type);
        e.setTextColor(Ui.AMBER); e.setTypeface(android.graphics.Typeface.MONOSPACE);
        e.setBackground(Ui.box(this, Ui.PANEL, Ui.DIM));
        int p = Ui.dp(this, 12); e.setPadding(p, p, p, p);
        Ui.add(v, e); return e;
    }
    private boolean inSettings;
    public void onBackPressed() { if (inSettings) show(); else super.onBackPressed(); }

    private void settings(SharedPreferences sp) {
        inSettings = true;
        LinearLayout v = Ui.screen(this, "SETTINGS");
        EditText fmt = field(v, "Code format: dd day, hh 12h, HH 24h, mm minute, digits are your secret", sp.getString("fmt", "ddhhmm"), 1);
        EditText delay = field(v, "Relock after (seconds)", "" + sp.getInt("delay", 0), 2);
        EditText tries = field(v, "Wrong tries before cooldown (1-50)", "" + sp.getInt("tryMax", 10), 2);
        EditText max = field(v, "Longest cooldown (minutes, 1-60)", "" + sp.getInt("max", 10), 2);
        CheckBox fp = new CheckBox(this); fp.setText("Allow fingerprint"); fp.setTextColor(Ui.AMBER);
        fp.setChecked(sp.getBoolean("useFp", true)); Ui.add(v, fp);
        CheckBox guard = new CheckBox(this); guard.setText("Protect PinGuard (lock its uninstall and off switches)");
        guard.setTextColor(Ui.AMBER); guard.setChecked(sp.getBoolean("guard", false)); Ui.add(v, guard);
        Ui.button(v, "SAVE", () -> {
            try {
                String f = fmt.getText().toString();
                int d = Integer.parseInt(delay.getText().toString());
                int n = Integer.parseInt(tries.getText().toString());
                int c = Integer.parseInt(max.getText().toString());
                if (!f.matches("(dd|hh|HH|mm|[0-9])+") || f.length() < 4 || f.length() > 16 || d < 0 || d > 86400 || n < 1 || n > 50 || c < 1 || c > 60)
                    throw new IllegalArgumentException();
                sp.edit().putString("fmt", f).putInt("delay", d).putInt("tryMax", n)
                  .putInt("max", c).putBoolean("useFp", fp.isChecked()).putBoolean("guard", guard.isChecked()).apply();
                Toast.makeText(this, "Saved. Code right now: " + new java.text.SimpleDateFormat(f, Locale.US).format(new Date()), 1).show();
                show();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid value, nothing saved", 1).show();
            }
        });
        Ui.button(v, "BACK", this::show);
    }

    private void paint(TextView row, String name, boolean on) {
        row.setText((on ? "[LOCKED]  " : "[ open ]  ") + name);
        row.setTextColor(on ? Ui.BG : Ui.AMBER);
        row.setBackground(Ui.box(this, on ? Ui.AMBER : Ui.PANEL, on ? Ui.AMBER : Ui.DIM));
    }

    private void show() {
        inSettings = false;
        LinearLayout v = Ui.screen(this, "PINGUARD");
        ComponentName admin = new ComponentName(this, Admin.class);
        Ui.button(v, "1. ENABLE DEVICE ADMIN", () -> startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)));
        Ui.button(v, "2. ENABLE ACCESSIBILITY", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        SharedPreferences sp = getSharedPreferences("p", 0);
        Ui.button(v, "SETTINGS", () -> settings(sp));
        Ui.button(v, "REMOVE ADMIN (TO UNINSTALL)", () -> getSystemService(DevicePolicyManager.class).removeActiveAdmin(admin));
        Ui.add(v, Ui.text(this, "* Tap an app to lock it *", 14, Ui.AMBER));
        Set<String> locked = new HashSet<>(sp.getStringSet("locked", new HashSet<>()));
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort(Comparator.comparing(a -> a.loadLabel(pm).toString().toLowerCase()));
        for (ResolveInfo a : apps) {
            String p = a.activityInfo.packageName, name = a.loadLabel(pm).toString();
            if (p.equals(getPackageName())) continue;
            TextView row = Ui.button(v, name, () -> {});
            row.setGravity(16); row.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            paint(row, name, locked.contains(p));
            row.setOnClickListener(x -> {
                if (!locked.remove(p)) locked.add(p);
                sp.edit().putStringSet("locked", new HashSet<>(locked)).apply();
                paint(row, name, locked.contains(p));
            });
        }
    }
}
