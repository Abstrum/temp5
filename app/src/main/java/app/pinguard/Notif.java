package app.pinguard;
import android.app.*;
import android.service.notification.*;
import java.util.*;
public class Notif extends NotificationListenerService {
    public void onNotificationPosted(StatusBarNotification n) {
        String p = n.getPackageName();
        if (n.isOngoing() || !getSharedPreferences("p", 0).getStringSet("hidden", new HashSet<>()).contains(p)) return;
        cancelNotification(n.getKey());
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("h", "Hidden", NotificationManager.IMPORTANCE_LOW));
        String name = p;
        try { name = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0)).toString(); } catch (Exception ignored) {}
        Notification.Builder b = new Notification.Builder(this, "h").setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle(name).setContentText("Content hidden").setAutoCancel(true);
        android.content.Intent open = getPackageManager().getLaunchIntentForPackage(p);
        if (open != null) b.setContentIntent(PendingIntent.getActivity(this, p.hashCode(), open, PendingIntent.FLAG_IMMUTABLE));
        nm.notify(p.hashCode(), b.build());
    }
}
