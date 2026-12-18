package app.pinguard;
import android.app.admin.DevicePolicyManager;
import android.content.*;
/** Recovery, callable only from adb. */
public class Reset extends BroadcastReceiver {
    public void onReceive(Context c, Intent i) {
        c.getSharedPreferences("p", 0).edit().remove("hash").remove("fmt").remove("start").remove("tries").remove("level").putBoolean("guard", false).apply();
        c.getSystemService(DevicePolicyManager.class).removeActiveAdmin(new ComponentName(c, Admin.class));
    }
}
