package app.pinguard;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.util.*;

/** Foreground service that watches which app is open (usage access) and shows the lock screen. No accessibility needed. */
public class Guard extends Service {
    static String unlocked = "";
    static Guard instance;
    static long bypass;
    static final Map<String, Long> left = new HashMap<>();

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Map<String, Boolean> rel = new HashMap<>();
    private String fg = "";
    private long lastTs, lastLock;
    private boolean polling;
    private View dot;

    private final Runnable pollR = this::poll;
    private final BroadcastReceiver rx = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) { unlocked = ""; left.clear(); polling = false; h.removeCallbacks(pollR); return; }
            if (Intent.ACTION_USER_PRESENT.equals(a)) evaluate(fg); // phone just unlocked: lock the app already on screen
            startPolling();
        }
    };

    public IBinder onBind(Intent i) { return null; }

    public void onCreate() {
        super.onCreate();
        instance = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("svc", "Lock service", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "svc").setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("SecureCore is active").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        // Tiny invisible window: lets the service open the lock screen from the background on new Android versions
        try {
            if (Build.VERSION.SDK_INT >= 35 && Settings.canDrawOverlays(this)) { // only Android 15+ needs a visible window
                dot = new View(this);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.START;
                getSystemService(WindowManager.class).addView(dot, lp);
            }
        } catch (Exception ignored) {}
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(rx, f);
        if (getSystemService(PowerManager.class).isInteractive()) startPolling();
    }

    public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }

    public void onDestroy() {
        instance = null; polling = false;
        h.removeCallbacks(pollR);
        try { unregisterReceiver(rx); } catch (Exception ignored) {}
        try { if (dot != null) getSystemService(WindowManager.class).removeView(dot); } catch (Exception ignored) {}
        super.onDestroy();
    }

    private void startPolling() { h.removeCallbacks(pollR); polling = true; h.post(pollR); }

    @SuppressWarnings("deprecation")
    private void poll() {
        if (!polling) return;
        try {
            long now = System.currentTimeMillis();
            UsageEvents ev = getSystemService(UsageStatsManager.class).queryEvents(lastTs == 0 ? now - 10000 : lastTs - 300, now);
            UsageEvents.Event e = new UsageEvents.Event();
            String last = null;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.getPackageName();
            }
            lastTs = now;
            if (last != null && !last.equals(fg)) { fg = last; evaluate(fg); }
        } catch (Exception ignored) {}
        h.postDelayed(pollR, 250);
    }

    private void evaluate(String p) {
        if (p == null || p.isEmpty() || p.equals(getPackageName()) || !relevant(p)) return;
        SharedPreferences sp = getSharedPreferences("p", 0);
        long now = SystemClock.elapsedRealtime();
        if (!p.equals(unlocked)) {
            if (!unlocked.isEmpty()) left.put(unlocked, now);
            unlocked = "";
            Long t = left.get(p);
            if (t != null && now - t < sp.getInt("delay", 30) * 1000L) unlocked = p;
            left.remove(p);
        }
        if (p.equals(unlocked)) return;
        boolean guardOn = sp.getBoolean("guard", false) && now > bypass && (p.contains("settings") || p.contains("packageinstaller"));
        if (guardOn || sp.getStringSet("locked", new HashSet<>()).contains(p)) lock(p);
    }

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

    private void lock(String p) {
        long t = SystemClock.elapsedRealtime();
        if (t - lastLock < 500) return; // one lock screen at a time
        lastLock = t;
        startActivity(new Intent(this, LockActivity.class).putExtra("pkg", p)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
}
