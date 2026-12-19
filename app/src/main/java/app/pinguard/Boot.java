package app.pinguard;
import android.content.*;
public class Boot extends BroadcastReceiver {
    public void onReceive(Context c, Intent i) {
        if (c.getSharedPreferences("p", 0).getBoolean("svc", false)) c.startForegroundService(new Intent(c, Guard.class));
    }
}
