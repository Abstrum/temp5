package app.pinguard;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.*;
import android.content.pm.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private boolean ok, asking, external;
    private View menu;
    protected void onResume() {
        super.onResume();
        external = false;
        if (!ok && !asking) { asking = true; startActivityForResult(new Intent(this, LockActivity.class), 1); }
    }
    protected void onStop() { super.onStop(); if (!external) ok = false; }
    public void startActivity(Intent i, Bundle b) { external = true; super.startActivity(i, b); }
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
        EditText pw = field(v, "New password, 4+ characters (blank = no change)", "", 129);
        CheckBox timeMode = new CheckBox(this); timeMode.setText("Use time code instead"); timeMode.setTextColor(Ui.AMBER);
        timeMode.setChecked(!sp.contains("hash")); Ui.add(v, timeMode);
        String[] names = {"FONT: CRT", "FONT: PIXEL", "FONT: TYPEWRITER"};
        Ui.button(v, names[sp.getInt("font", 0)], () -> { sp.edit().putInt("font", (sp.getInt("font", 0) + 1) % 3).apply(); menu = null; settings(sp); });
        EditText fmt = field(v, "Code format: dd day, hh 12h, HH 24h, mm minute, digits are your secret", sp.getString("fmt", "ddhhmm"), 1);
        EditText delay = field(v, "Relock after (seconds)", "" + sp.getInt("delay", 30), 2);
        EditText tries = field(v, "Wrong tries before cooldown (1-50)", "" + sp.getInt("tryMax", 10), 2);
        EditText max = field(v, "Longest cooldown (minutes, 1-60)", "" + sp.getInt("max", 10), 2);
        CheckBox fp = new CheckBox(this); fp.setText("Allow fingerprint"); fp.setTextColor(Ui.AMBER);
        fp.setChecked(sp.getBoolean("useFp", true)); Ui.add(v, fp);
        CheckBox guard = new CheckBox(this); guard.setText("Protect SecureCore (also locks phone Settings and uninstall screens)");
        guard.setTextColor(Ui.AMBER); guard.setChecked(sp.getBoolean("guard", false)); Ui.add(v, guard);
        Ui.button(v, "SAVE", () -> {
            try {
                String f = fmt.getText().toString();
                int d = Integer.parseInt(delay.getText().toString());
                int n = Integer.parseInt(tries.getText().toString());
                int c = Integer.parseInt(max.getText().toString());
                if (!f.matches("(dd|hh|HH|mm|[0-9])+") || f.length() < 4 || f.length() > 16 || d < 0 || d > 86400 || n < 1 || n > 50 || c < 1 || c > 60)
                    throw new IllegalArgumentException();
                String np = pw.getText().toString();
                if (!timeMode.isChecked()) {
                    if (np.length() >= 4) {
                        String salt = UUID.randomUUID().toString();
                        sp.edit().putString("salt", salt).putString("hash", Ui.hash(np, salt)).apply();
                    } else if (!np.isEmpty() || !sp.contains("hash")) throw new IllegalArgumentException();
                } else sp.edit().remove("hash").apply();
                sp.edit().putString("fmt", f).putInt("delay", d).putInt("tryMax", n)
                  .putInt("max", c).putBoolean("useFp", fp.isChecked()).putBoolean("guard", guard.isChecked()).apply();
                Toast.makeText(this, timeMode.isChecked() ? "Saved. Code now: " + new java.text.SimpleDateFormat(f, Locale.US).format(new Date()) : "Password saved", 1).show();
                menu = null; show();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid value, nothing saved", 1).show();
            }
        });
        Ui.button(v, "BACK", this::show);
        Ui.button(v, "UNINSTALL SECURECORE", () -> new android.app.AlertDialog.Builder(this).setMessage("Remove SecureCore and all its locks?")
            .setNegativeButton("Cancel", null).setPositiveButton("Uninstall", (x, w) -> {
                Guard.bypass = android.os.SystemClock.elapsedRealtime() + 30000;
                getSystemService(DevicePolicyManager.class).removeActiveAdmin(new ComponentName(this, Admin.class));
                new android.os.Handler(getMainLooper()).postDelayed(() -> startActivity(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + getPackageName()))), 1500);
            }).show());
    }

    private boolean lockedTab;
    private void paint(TextView b, String label, boolean on) {
        b.setText(label + (on ? ": ON" : ": OFF"));
        b.setTextColor(on ? Ui.BG : Ui.AMBER); if (on) b.setShadowLayer(0, 0, 0, 0);
        b.setBackground(Ui.box(this, on ? Ui.AMBER : Ui.PANEL, Ui.DIM));
    }
    private LinearLayout row(LinearLayout v) {
        LinearLayout r = new LinearLayout(this); v.addView(r); return r;
    }
    private TextView cell(LinearLayout r, String s, Runnable run) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(1); c.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        return Ui.button(c, s, run);
    }
    private void toggle(SharedPreferences sp, String key, String p) {
        Set<String> s = new HashSet<>(sp.getStringSet(key, new HashSet<>()));
        if (!s.remove(p)) s.add(p);
        sp.edit().putStringSet(key, s).apply();
    }

    private void guide(String msg, Intent go, Intent fallback) {
        new android.app.AlertDialog.Builder(this).setMessage(msg).setNegativeButton("Cancel", null)
            .setPositiveButton("Open settings", (x, w) -> {
                try { startActivity(go); }
                catch (Exception e) { if (fallback != null) startActivity(fallback); }
            }).show();
    }

    private boolean hasUsage() {
        return getSystemService(android.app.AppOpsManager.class).unsafeCheckOpNoThrow("android:get_usage_stats",
                android.os.Process.myUid(), getPackageName()) == android.app.AppOpsManager.MODE_ALLOWED;
    }

    private boolean sys(ResolveInfo a) {
        int f = a.activityInfo.applicationInfo.flags;
        return (f & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 && (f & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
    }

    private void show() {
        inSettings = false; Ui.glow = true;
        if (menu != null) { setContentView(menu); return; }
        LinearLayout v = Ui.screen(this, "SECURECORE");
        SharedPreferences sp = getSharedPreferences("p", 0);
        DevicePolicyManager dpm = getSystemService(DevicePolicyManager.class);
        ComponentName admin = new ComponentName(this, Admin.class);
        boolean isAdmin = dpm.isAdminActive(admin);
        TextView ab = Ui.button(v, "", () -> {});
        paint(ab, "1. DEVICE ADMIN", isAdmin);
        ab.setOnClickListener(x -> {
            if (dpm.isAdminActive(admin)) { dpm.removeActiveAdmin(admin); paint(ab, "1. DEVICE ADMIN", false); }
            else startActivity(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin));
        });
        Ui.button(v, "2. USAGE ACCESS", () -> guide("Find SecureCore in the list and turn on Allow usage access.",
            new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())), new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        Ui.button(v, "3. DISPLAY OVER APPS", () -> guide("Find SecureCore and turn on Allow display over other apps.",
            new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName())), new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)));
        TextView svc = Ui.button(v, "", () -> {});
        paint(svc, "4. LOCK SERVICE", Guard.instance != null);
        svc.setOnClickListener(x -> {
            if (Guard.instance != null) {
                stopService(new Intent(this, Guard.class)); sp.edit().putBoolean("svc", false).apply(); paint(svc, "4. LOCK SERVICE", false);
            } else if (!hasUsage() || !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Do steps 2 and 3 first", 1).show();
            } else {
                if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
                sp.edit().putBoolean("svc", true).apply(); startForegroundService(new Intent(this, Guard.class)); paint(svc, "4. LOCK SERVICE", true);
            }
        });
        Ui.button(v, "5. NOTIFICATION HIDING (OPTIONAL)", () -> guide("Turn on SecureCore in the list.\n\nIf it is greyed out: App info > 3 dots > Allow restricted settings, then come back.",
            new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null));
        Ui.button(v, "SETTINGS", () -> settings(sp));
        EditText search = field(v, "Search", "", 1);
        LinearLayout tabs = row(v), list = new LinearLayout(this);
        list.setOrientation(1);
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort(Comparator.comparing(a -> (sys(a) ? "1" : "0") + a.loadLabel(pm).toString().toLowerCase()));
        Map<String, View> items = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        Map<String, TextView> locks = new HashMap<>();
        TextView[] head = new TextView[1];
        Set<String> sysSet = new HashSet<>();
        Runnable filter = () -> {
            String q = search.getText().toString().toLowerCase();
            Set<String> l = sp.getStringSet("locked", new HashSet<>());
            for (String p : items.keySet())
                items.get(p).setVisibility(names.get(p).toLowerCase().contains(q) && (!lockedTab || l.contains(p)) ? View.VISIBLE : View.GONE);
            if (head[0] != null) {
                boolean any = false;
                for (String p : sysSet) if (items.get(p).getVisibility() == View.VISIBLE) any = true;
                head[0].setVisibility(any ? View.VISIBLE : View.GONE);
            }
        };
        cell(tabs, "ALL APPS", () -> { lockedTab = false; filter.run(); });
        cell(tabs, "LOCKED APPS", () -> { lockedTab = true; filter.run(); });
        Ui.button(v, "SELECT ALL / NONE", () -> {
            Set<String> normal = new HashSet<>(items.keySet()); normal.removeAll(sysSet);
            Set<String> l = new HashSet<>(sp.getStringSet("locked", new HashSet<>()));
            boolean all = !l.containsAll(normal);
            if (all) l.addAll(normal); else l.removeAll(normal);
            sp.edit().putStringSet("locked", l).apply();
            for (String p : normal) paint(locks.get(p), "LOCK", all);
            filter.run();
        });
        v.addView(list);
        List<Object[]> pending = new ArrayList<>();
        Ui.glow = false;
        for (ResolveInfo a : apps) {
            String p = a.activityInfo.packageName, name = a.loadLabel(pm).toString();
            if (p.equals(getPackageName()) || items.containsKey(p)) continue;
            if (sys(a) && head[0] == null) { head[0] = Ui.text(this, "* SYSTEM APPS *", 16, Ui.DIM); Ui.add(list, head[0]); }
            if (sys(a)) sysSet.add(p);
            LinearLayout item = new LinearLayout(this); item.setOrientation(1);
            TextView title = Ui.text(this, name, 18, Ui.AMBER); title.setGravity(16);
            title.setCompoundDrawablePadding(Ui.dp(this, 12)); pending.add(new Object[]{title, a});
            Ui.add(item, title);
            LinearLayout r = row(item);
            TextView lb = cell(r, "", () -> {}), nb = cell(r, "", () -> {});
            paint(lb, "LOCK", sp.getStringSet("locked", new HashSet<>()).contains(p));
            paint(nb, "HIDE NOTIF", sp.getStringSet("hidden", new HashSet<>()).contains(p));
            lb.setOnClickListener(x -> { toggle(sp, "locked", p); paint(lb, "LOCK", sp.getStringSet("locked", null).contains(p)); filter.run(); });
            nb.setOnClickListener(x -> { toggle(sp, "hidden", p); paint(nb, "HIDE NOTIF", sp.getStringSet("hidden", null).contains(p)); });
            list.addView(item); items.put(p, item); names.put(p, name); locks.put(p, lb);
        }
        Ui.glow = true;
        int sz = Ui.dp(this, 32);
        new Thread(() -> {
            for (Object[] o : pending) {
                android.graphics.drawable.Drawable ic = ((ResolveInfo) o[1]).loadIcon(pm);
                ic.setBounds(0, 0, sz, sz);
                runOnUiThread(() -> ((TextView) o[0]).setCompoundDrawables(ic, null, null, null));
            }
        }).start();
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter.run(); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        filter.run();
        menu = ((android.view.ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
    }
}
