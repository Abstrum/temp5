package app.pinguard;
import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.view.accessibility.*;
import android.view.inputmethod.*;
import java.util.*;

public class Guard extends AccessibilityService {
    static String unlocked = "";
    static final Map<String, Long> left = new HashMap<>();
    private final BroadcastReceiver off = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { unlocked = ""; left.clear(); }
    };
    protected void onServiceConnected() { registerReceiver(off, new IntentFilter(Intent.ACTION_SCREEN_OFF)); }
    public void onDestroy() { try { unregisterReceiver(off); } catch (Exception ignored) {} super.onDestroy(); }
    public void onInterrupt() {}

    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(getPackageName()) || p.equals("com.android.systemui")) return;
        for (InputMethodInfo m : getSystemService(InputMethodManager.class).getEnabledInputMethodList())
            if (m.getPackageName().equals(p)) return;
        boolean state = e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if (state && !p.equals(unlocked)) {
            long now = android.os.SystemClock.elapsedRealtime();
            if (!unlocked.isEmpty()) left.put(unlocked, now);
            unlocked = "";
            Long t = left.get(p);
            if (t != null && now - t < getSharedPreferences("p", 0).getInt("delay", 0) * 1000L) unlocked = p;
            left.remove(p);
        }
        if (p.equals(unlocked)) return;

        Set<String> locked = getSharedPreferences("p", 0).getStringSet("locked", new HashSet<>());
        boolean lock = state && locked.contains(p);
        // Settings and installer screens that mention PinGuard (uninstall, admin off, accessibility off)
        if (!lock && getSharedPreferences("p", 0).getBoolean("guard", false) && (p.contains("settings") || p.contains("packageinstaller"))) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            lock = root != null && !root.findAccessibilityNodeInfosByText("PinGuard").isEmpty();
        }
        if (lock) startActivity(new Intent(this, LockActivity.class).putExtra("pkg", p)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
}
