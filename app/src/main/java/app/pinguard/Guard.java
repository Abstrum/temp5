package app.pinguard;
import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.content.pm.*;
import android.view.accessibility.*;
import android.view.inputmethod.*;
import java.util.*;

public class Guard extends AccessibilityService {
    static String unlocked = "";
    static Guard instance;
    static long bypass;
    static final Map<String, Long> left = new HashMap<>();
    private final BroadcastReceiver off = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { unlocked = ""; left.clear(); return; }
            // Phone just unlocked: lock whatever app is already on screen
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root == null || root.getPackageName() == null) return;
                String p = root.getPackageName().toString();
                if (!p.equals(unlocked) && getSharedPreferences("p", 0).getStringSet("locked", new HashSet<>()).contains(p))
                    lock(p);
            }, 300);
        }
    };
    protected void onServiceConnected() {
        instance = this;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(off, f);
    }
    private void lock(String p) {
        long t = android.os.SystemClock.elapsedRealtime();
        if (t - lastLock < 1500) return; // one lock screen at a time
        lastLock = t;
        startActivity(new Intent(this, LockActivity.class).putExtra("pkg", p)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
    public void onDestroy() { instance = null; try { unregisterReceiver(off); } catch (Exception ignored) {} super.onDestroy(); }
    public void onInterrupt() {}

    private Set<String> imes;
    private boolean isIme(String p) {
        if (imes == null) {
            imes = new HashSet<>();
            for (InputMethodInfo m : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) imes.add(m.getPackageName());
        }
        return imes.contains(p);
    }
    private long lastLock;
    private final Map<String, Boolean> rel = new HashMap<>();
    private boolean relevant(String p) {
        if (p.contains("settings") || p.contains("packageinstaller")) return true;
        Boolean r = rel.get(p);
        if (r == null) {
            PackageManager pm = getPackageManager();
            ResolveInfo home = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            r = pm.getLaunchIntentForPackage(p) != null || (home != null && home.activityInfo.packageName.equals(p));
            rel.put(p, r);
        }
        return r;
    }

    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(getPackageName()) || p.equals("com.android.systemui")) return;
        if (isIme(p)) return;
        CharSequence cn = e.getClassName();
        if (cn != null && cn.toString().startsWith("android.widget.")) return; // popups, toasts, menus
        if (!relevant(p)) return; // overlays and background services are not apps you left
        boolean state = e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if (state && !p.equals(unlocked)) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (!unlocked.isEmpty()) left.put(unlocked, now);
            unlocked = "";
            Long t = left.get(p);
            if (t != null && now - t < getSharedPreferences("p", 0).getInt("delay", 30) * 1000L) unlocked = p;
            left.remove(p);
        }
        if (p.equals(unlocked)) return;

        Set<String> locked = getSharedPreferences("p", 0).getStringSet("locked", new HashSet<>());
        boolean lock = state && locked.contains(p);
        // Settings and installer screens that mention PinGuard (uninstall, admin off, accessibility off)
        if (!lock && getSharedPreferences("p", 0).getBoolean("guard", false) && android.os.SystemClock.elapsedRealtime() > bypass && (p.contains("settings") || p.contains("packageinstaller"))) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                AccessibilityNodeInfo r = getRootInActiveWindow();
                if (r != null && !p.equals(unlocked) && !r.findAccessibilityNodeInfosByText("SecureCore").isEmpty()) lock(p);
            }, 400);
        }
        if (lock) lock(p);
    }
}
