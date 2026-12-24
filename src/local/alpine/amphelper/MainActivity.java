package local.alpine.amphelper;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Finds the amp, starts LinkService, then opens ALPINE_OPTIM. */
public class MainActivity extends Activity {
    static final String[] PERMS = {Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS};
    final Handler h = new Handler(Looper.getMainLooper()), ui = new Handler(Looper.getMainLooper());
    RingView ring;
    TextView head, sub;
    Button main, second;
    BluetoothLeScanner scanner;
    boolean scanning;
    String problem;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    TextView text(float size, int color, String font) {
        TextView t = new TextView(this);
        t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create(font, Typeface.NORMAL));
        return t;
    }

    Button button(boolean filled) {
        Button b = new Button(this);
        b.setAllCaps(false); b.setTextSize(17); b.setStateListAnimator(null);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(filled ? 0xFF06251D : 0xFFB6C2CF);
        GradientDrawable g = new GradientDrawable(), mask = new GradientDrawable();
        g.setCornerRadius(dp(28)); mask.setCornerRadius(dp(28)); mask.setColor(-1);
        g.setColor(filled ? RingView.TEAL : 0);
        if (!filled) g.setStroke(dp(1), 0xFF2F3A47);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, mask));
        return b;
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(28), dp(24), dp(28), dp(24));
        TextView title = text(15, 0xFF8B98A7, "sans-serif-medium");
        title.setText("Amp Helper");
        ring = new RingView(this);
        head = text(26, RingView.TEXT, "sans-serif-medium");
        head.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        sub = text(16, 0xFFA3B0BE, "sans-serif");
        sub.setLineSpacing(dp(3), 1);
        sub.setMinLines(3);
        main = button(true); second = button(false);
        int w = Math.min(dp(400), getResources().getDisplayMetrics().widthPixels - dp(56));
        l.addView(title, lp(w, -2, 0));
        l.addView(ring, lp(dp(236), dp(236), 28));
        l.addView(head, lp(w, -2, 28));
        l.addView(sub, lp(w, -2, 10));
        l.addView(main, lp(w, dp(56), 24));
        l.addView(second, lp(w, dp(56), 12));
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(l);
        s.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return in;
        });
        setContentView(s);
        if (b == null) opened(getIntent());
    }

    LinearLayout.LayoutParams lp(int w, int h, int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.topMargin = dp(top); return p; }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); opened(i); }
    @Override protected void onResume() { super.onResume(); tick.run(); }
    @Override protected void onPause() { super.onPause(); ui.removeCallbacksAndMessages(null); }

    final Runnable tick = new Runnable() { @Override public void run() { render(); ui.removeCallbacks(this); ui.postDelayed(this, 200); } };

    void set(String h1, String s, String m, Runnable ma, String n, Runnable na) {
        if (!h1.contentEquals(head.getText())) head.setText(h1);
        if (!s.contentEquals(sub.getText())) sub.setText(s);
        main.setVisibility(m == null ? View.INVISIBLE : View.VISIBLE);
        if (m != null) main.setText(m);
        main.setOnClickListener(v -> { if (ma != null) ma.run(); render(); });
        second.setText(n);
        second.setOnClickListener(v -> { na.run(); render(); });
    }

    void render() {
        int ph = LinkService.phase;
        if (problem != null && ph == LinkService.IDLE && !scanning) ph = LinkService.PROBLEM;
        ring.phase = ph; ring.searching = scanning; ring.invalidate();
        Runnable stop = () -> { problem = null; if (scanning) endScan(); stopService(new Intent(this, LinkService.class)); };
        Runnable bt = () -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        if (scanning) set("Looking for the amp", "This usually takes a second or two.", null, null, "Cancel", stop);
        else if (ph == LinkService.WAITING) set("Scan in ALPINE_OPTIM", "The amp needs to be listed there before the countdown ends.",
                "Connect now", () -> send(LinkService.NOW), "Stop", stop);
        else if (ph == LinkService.CONNECTING) set("Connecting", "Opening the connection to the amp.", null, null, "Stop", stop);
        else if (ph == LinkService.CONNECTED) set("Connected", "Tap the amp in ALPINE_OPTIM. Leave Amp Helper running while you use it.",
                "Open ALPINE_OPTIM", this::openAlpine, "Disconnect", stop);
        else if (ph == LinkService.PROBLEM) set("Not connected", problem != null ? problem : "The connection to the amp was lost or couldn't be opened.",
                "Try again", this::begin, "Bluetooth settings", bt);
        else set("Ready", "Connect to the amp in Bluetooth settings and close ALPINE_OPTIM, then tap Start.", "Start", this::begin, "Bluetooth settings", bt);
    }

    void send(String action) { startService(new Intent(this, LinkService.class).setAction(action)); }

    /** Opening from the app icon starts straight away. Opening from the notification does not. */
    void opened(Intent i) {
        if (!i.hasCategory(Intent.CATEGORY_LAUNCHER) || !ready()) return;
        if (LinkService.linked) openAlpine(); else begin();
    }

    void openAlpine() {
        Intent i = getPackageManager().getLaunchIntentForPackage("jp.co.alpine.pxec80");
        if (i == null) Toast.makeText(this, "ALPINE_OPTIM is not installed.", Toast.LENGTH_LONG).show(); else startActivity(i);
    }

    boolean ready() { for (String p : PERMS) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false; return true; }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (ready()) begin(); else problem = "Amp Helper needs Nearby devices, precise Location and Notifications allowed.";
    }

    void begin() {
        if (scanning) return;
        problem = null;
        if (!ready()) { requestPermissions(PERMS, 1); return; }
        BluetoothAdapter a = getSystemService(BluetoothManager.class).getAdapter();
        if (a == null || !a.isEnabled()) { problem = "Bluetooth is off. Turn it on, then try again."; return; }
        boolean wasLinked = LinkService.linked;
        stopService(new Intent(this, LinkService.class));
        LinkService.log(this, "==== START, looking for the amp");
        scanner = a.getBluetoothLeScanner();
        scanning = true;
        // Android keeps an unused link for about 4 s, and the amp may be hidden until it is gone.
        h.postDelayed(() -> { if (scanning) scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb); }, wasLinked ? 4500 : 0);
        h.postDelayed(() -> { endScan(); LinkService.log(this, "Amp not found"); problem = "Amp not found. Check that it's connected in Bluetooth settings, then try again."; }, 20000);
    }

    void endScan() {
        scanning = false; h.removeCallbacksAndMessages(null);
        try { scanner.stopScan(cb); } catch (Exception e) { LinkService.log(this, "stopScan " + e); }
    }

    final ScanCallback cb = new ScanCallback() {
        @Override public void onScanResult(int t, ScanResult r) { h.post(() -> found(r)); }
        @Override public void onScanFailed(int e) { h.post(() -> { endScan(); problem = "The Bluetooth scan failed (code " + e + "). Wait a moment, then try again."; }); }
    };

    void found(ScanResult r) {
        if (!scanning || r.getScanRecord() == null) return;
        String n = r.getScanRecord().getDeviceName();
        if (n == null || !n.toUpperCase(Locale.US).contains("DSP")) return;
        endScan();
        LinkService.log(this, "Found " + n);
        startForegroundService(new Intent(this, LinkService.class).setAction(LinkService.ARM).putExtra("device", r.getDevice()));
        openAlpine();
    }

    @Override protected void onDestroy() { if (scanning) endScan(); super.onDestroy(); }
}
