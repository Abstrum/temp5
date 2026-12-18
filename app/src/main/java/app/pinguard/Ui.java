package app.pinguard;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Amber terminal look shared by all screens. */
class Ui {
    static final int BG = 0xFF000000, AMBER = 0xFFFF9A3C, DIM = 0xFF8A5528, PANEL = 0xFF0A0602, RED = 0xFFC8321E;

    static int dp(Context c, int v) { return (int) (v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable box(Context c, int fill, int line) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setStroke(dp(c, 1), line); g.setCornerRadius(dp(c, 4));
        return g;
    }
    static final String[] FONTS = {"crt", "pixel", "type"};
    static Typeface font(Context c) {
        try { return Typeface.createFromAsset(c.getAssets(), FONTS[c.getSharedPreferences("p", 0).getInt("font", 0)] + ".ttf"); }
        catch (Exception e) { return Typeface.MONOSPACE; }
    }
    static String hash(String pw, String salt) {
        try {
            javax.crypto.spec.PBEKeySpec k = new javax.crypto.spec.PBEKeySpec(pw.toCharArray(), salt.getBytes(), 100000, 256);
            return android.util.Base64.encodeToString(javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(k).getEncoded(), 2);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    /** CRT scanlines with a slow sweeping beam. */
    static class Scan extends View {
        private final Paint p = new Paint();
        Scan(Context c) { super(c); }
        protected void onDraw(Canvas c) {
            p.setColor(0x30000000);
            for (int y = 0; y < getHeight(); y += 6) c.drawRect(0, y, getWidth(), y + 2, p);
            p.setColor(0x10FF9A3C);
            float y = (android.os.SystemClock.uptimeMillis() % 5000) / 5000f * getHeight();
            c.drawRect(0, y, getWidth(), y + 60, p);
            postInvalidateDelayed(40);
        }
    }
    static TextView text(Context c, String s, int size, int color) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(font(c)); if (color != BG) t.setShadowLayer(14, 0, 0, color); t.setGravity(Gravity.CENTER);
        return t;
    }
    static void add(LinearLayout p, View v) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = dp(p.getContext(), 14);
        p.addView(v, l);
    }
    static TextView button(LinearLayout p, String s, Runnable run) {
        Context c = p.getContext();
        TextView b = text(c, s, 15, AMBER);
        b.setMinHeight(dp(c, 52)); b.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(DIM), box(c, PANEL, AMBER), null));
        b.setOnClickListener(x -> run.run());
        add(p, b);
        return b;
    }
    /** Double-framed, scrolling screen with a title bar. Returns the content column. */
    static LinearLayout screen(android.app.Activity a, String title) {
        a.getWindow().getDecorView().setBackgroundColor(BG);
        FrameLayout root = new FrameLayout(a); root.setFitsSystemWindows(true);
        ScrollView s = new ScrollView(a); s.setFillViewport(true);
        s.setBackground(box(a, BG, AMBER)); s.setPadding(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 4));
        LinearLayout v = new LinearLayout(a); v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 20));
        TextView t = text(a, "* " + title + " *", 18, BG);
        t.setBackground(box(a, AMBER, AMBER)); t.setPadding(0, dp(a, 10), 0, dp(a, 10));
        add(v, t);
        s.addView(v);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-1, -1);
        l.setMargins(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 10));
        root.addView(s, l);
        root.addView(new Scan(a), new FrameLayout.LayoutParams(-1, -1));
        v.setAlpha(0); v.animate().alpha(1).setDuration(450);
        a.setContentView(root);
        return v;
    }
}
