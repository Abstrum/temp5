package app.pinguard;
import android.app.Activity;
import android.content.*;
import android.hardware.biometrics.BiometricPrompt;
import android.os.*;
import android.security.keystore.*;
import android.text.*;
import android.widget.*;
import java.security.KeyStore;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.crypto.*;

public class LockActivity extends Activity {
    private SharedPreferences sp;
    private TextView status;
    private final CancellationSignal cancel = new CancellationSignal();

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("p", 0);
        getWindow().setWindowAnimations(0);
        if (waiting()) return;
        LinearLayout v = Ui.screen(this, "SECURECORE");
        Ui.add(v, Ui.text(this, "Enter the current code", 13, Ui.DIM));
        status = Ui.text(this, "", 16, Ui.RED);
        if (sp.contains("hash")) {
            EditText in = new EditText(this); in.setTextColor(Ui.AMBER); in.setGravity(17);
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            Ui.add(v, in); Ui.add(v, status);
            Ui.button(v, "UNLOCK", () -> {
                if (Ui.hash(in.getText().toString(), sp.getString("salt", "")).equals(sp.getString("hash", ""))) {
                    if (sp.getBoolean("fpOff", false)) newKey();
                    success();
                } else { in.setText(""); fail(); }
            });
        } else pad(v);
        if (sp.getBoolean("useFp", true)) Ui.button(v, "USE FINGERPRINT", this::finger);
        finger();
    }

    private void pad(LinearLayout v) {
        int len = new SimpleDateFormat(sp.getString("fmt", "ddhhmm"), Locale.US).format(new Date()).length();
        TextView shown = Ui.text(this, "", 30, Ui.AMBER);
        StringBuilder typed = new StringBuilder();
        Runnable draw = () -> {
            StringBuilder x = new StringBuilder();
            for (int i = 0; i < len; i++) x.append(i < typed.length() ? "*" : "_");
            shown.setText(x);
        };
        draw.run();
        Ui.add(v, shown); Ui.add(v, status);
        for (String[] keys : new String[][]{{"1","2","3"},{"4","5","6"},{"7","8","9"},{"DEL","0","OK"}}) {
            LinearLayout row = new LinearLayout(this);
            for (String k : keys) {
                LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL);
                cell.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
                Ui.button(cell, k, () -> {
                    status.setText("");
                    if (k.equals("DEL")) { if (typed.length() > 0) typed.setLength(typed.length() - 1); }
                    else if (!k.equals("OK")) { if (typed.length() < len) typed.append(k); }
                    else {
                        String code = new SimpleDateFormat(sp.getString("fmt", "ddhhmm"), Locale.US).format(new Date());
                        if (typed.toString().equals(code)) {
                            if (sp.getBoolean("fpOff", false)) newKey();
                            success();
                        } else { typed.setLength(0); fail(); }
                    }
                    draw.run();
                });
                row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            }
            v.addView(row);
        }
    }

    private boolean waiting() {
        long now = SystemClock.elapsedRealtime();
        long start = sp.getLong("start", -1);
        if (start < 0) return false;
        if (now < start) { start = now; sp.edit().putLong("start", now).apply(); } // rebooted
        long left = start + sp.getInt("level", 0) * 60000L - now;
        if (left <= 0) return false;
        Toast.makeText(this, "Wait " + (left / 1000 + 1) + " s", 1).show();
        home();
        return true;
    }

    private void fail() {
        int n = sp.getInt("tries", 0) + 1;
        int max = sp.getInt("tryMax", 10);
        if (n < max) {
            sp.edit().putInt("tries", n).apply();
            status.setText("ACCESS DENIED: " + (max - n) + " tries left");
            return;
        }
        int level = Math.min(sp.getInt("level", 0) + 1, sp.getInt("max", 10));
        sp.edit().putInt("tries", 0).putInt("level", level)
          .putLong("start", SystemClock.elapsedRealtime()).apply();
        home();
    }

    private void success() {
        sp.edit().remove("tries").remove("level").remove("start").apply();
        String p = getIntent().getStringExtra("pkg");
        if (p != null) Guard.unlocked = p;
        setResult(RESULT_OK);
        finish();
        overridePendingTransition(0, 0);
    }

    // Key dies when a new fingerprint is added
    private void newKey() {
        try {
            KeyGenerator g = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder("fp", KeyProperties.PURPOSE_ENCRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding")
                    .setUserAuthenticationRequired(true)
                    .setInvalidatedByBiometricEnrollment(true).build());
            g.generateKey();
            sp.edit().putBoolean("fpOff", false).apply();
        } catch (Exception ignored) {}
    }

    private void finger() {
        if (sp.getBoolean("fpOff", false) || !sp.getBoolean("useFp", true)) return;
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
            if (!ks.containsAlias("fp")) newKey();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, ks.getKey("fp", null));
            new BiometricPrompt.Builder(this).setTitle("Unlock")
                .setNegativeButton("Use code", getMainExecutor(), (d, w) -> {}).build()
                .authenticate(new BiometricPrompt.CryptoObject(c), cancel, getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                            success();
                        }
                    });
        } catch (KeyPermanentlyInvalidatedException e) {
            sp.edit().putBoolean("fpOff", true).apply();
            Toast.makeText(this, "Fingerprints changed. Enter code.", 1).show();
        } catch (Exception ignored) {}
    }

    private void home() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
        overridePendingTransition(0, 0);
    }
    public void onBackPressed() { home(); }
    protected void onStop() { super.onStop(); cancel.cancel(); finish(); }
}
