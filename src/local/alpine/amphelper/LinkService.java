package local.alpine.amphelper;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.util.Log;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Holds a Bluetooth LE link to the amp open, using the address kind the amp advertises.
 * It sends no commands to the amp. Android shares one link between apps, so ALPINE_OPTIM can join it.
 */
public class LinkService extends Service {
    static final String ARM = "arm", NOW = "now", AGAIN = "again", STOP = "stop", CH = "link";
    static final int DELAY_S = 6, MAX_TRIES = 3;
    static volatile String lastStatus = "";
    static volatile boolean linked;
    /** What the screen shows. Main thread only. */
    static final int IDLE = 0, WAITING = 1, CONNECTING = 2, CONNECTED = 3, PROBLEM = 4;
    static int phase = IDLE;
    static long connectAt;

    final Handler h = new Handler(Looper.getMainLooper());
    BluetoothDevice amp;
    BluetoothGatt gatt;
    boolean connected;
    int left, tries;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CH, "Amp connection", NotificationManager.IMPORTANCE_DEFAULT));
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? STOP : i.getAction();
        if (ARM.equals(a)) {
            amp = i.getParcelableExtra("device", BluetoothDevice.class);
            startForeground(1, note("Waiting"), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        }
        if (STOP.equals(a) || amp == null) { show("Stopped."); stopSelf(); return START_NOT_STICKY; }
        if (NOW.equals(a)) { if (!connected) { drop(); tries = 0; connect(); } }
        else { drop(); left = DELAY_S; tries = 0; phase = WAITING; connectAt = SystemClock.elapsedRealtime() + left * 1000L; log(this, "Armed, connecting in " + left + " s"); tick(); }
        return START_NOT_STICKY;
    }

    void tick() {
        if (left <= 0) { connect(); return; }
        String s = "Scan in ALPINE_OPTIM now. Connecting in " + left + " s.";
        lastStatus = s;
        getSystemService(NotificationManager.class).notify(1, note(s));
        left -= 1;
        h.postDelayed(this::tick, 1000);
    }

    void connect() {
        h.removeCallbacksAndMessages(null);
        tries++;
        phase = CONNECTING;
        show("Connecting to the amp, try " + tries + "...");
        gatt = amp.connectGatt(this, false, cb, BluetoothDevice.TRANSPORT_LE);
    }

    void drop() {
        h.removeCallbacksAndMessages(null);
        connected = linked = false;
        endCheck();
        if (gatt != null) { gatt.disconnect(); gatt.close(); gatt = null; }
    }

    final BluetoothGattCallback cb = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int st, int ns) { h.post(() -> state(g, st, ns)); }
    };

    void state(BluetoothGatt g, int st, int ns) {
        if (g != gatt) return;
        log(this, "State " + ns + " status " + st);
        if (ns == BluetoothProfile.STATE_CONNECTED) { connected = linked = true; phase = CONNECTED; show("Connected. Now tap the amp in ALPINE_OPTIM."); checkVisible(); return; }
        boolean was = connected;
        drop();
        if (!was && tries < MAX_TRIES) { h.postDelayed(this::connect, 1000); return; }
        phase = PROBLEM;
        show(was ? "The amp disconnected. Tap Start over to try again." : "Could not connect. Tap Start over to try again.");
    }

    // Measures whether the amp can still be found by a scan while linked. If it can, no countdown is needed at all.
    android.bluetooth.le.BluetoothLeScanner scanner;
    int seen;
    final android.bluetooth.le.ScanCallback seenCb = new android.bluetooth.le.ScanCallback() {
        @Override public void onScanResult(int t, android.bluetooth.le.ScanResult r) { if (amp != null && r.getDevice().getAddress().equals(amp.getAddress())) seen++; }
    };

    void checkVisible() {
        scanner = getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
        if (scanner == null) return;
        seen = 0;
        scanner.startScan(null, new android.bluetooth.le.ScanSettings.Builder().setScanMode(android.bluetooth.le.ScanSettings.SCAN_MODE_LOW_LATENCY).build(), seenCb);
        h.postDelayed(() -> { log(this, "Scan results from the amp in 8 s while linked: " + seen); endCheck(); }, 8000);
    }

    void endCheck() {
        if (scanner == null) return;
        try { scanner.stopScan(seenCb); } catch (Exception e) { log(this, "stopScan " + e); }
        scanner = null;
    }

    void show(String s) { lastStatus = s; log(this, s); if (amp != null) getSystemService(NotificationManager.class).notify(1, note(s)); }

    Notification.Action act(String label, String action, int code) {
        PendingIntent p = PendingIntent.getService(this, code, new Intent(this, LinkService.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(null, label, p).build();
    }

    Notification note(String s) {
        Notification.Builder b = new Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_note).setColor(0xFF3DDBB4)
                .setContentTitle("Amp Helper").setContentText(s).setOngoing(true).setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(PendingIntent.getActivity(this, 9, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        if (!connected) b.addAction(act("Connect now", NOW, 1));
        return b.addAction(act("Start over", AGAIN, 2)).addAction(act("Stop", STOP, 3)).build();
    }

    static void log(Context c, String s) {
        Log.i("AMPHELPER", s);
        try (FileOutputStream o = c.openFileOutput("amphelper.log", MODE_APPEND)) {
            o.write((new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()) + " " + s + "\n").getBytes("UTF-8"));
        } catch (Exception e) { Log.w("AMPHELPER", "log file", e); }
    }

    @Override public void onDestroy() { drop(); phase = IDLE; lastStatus = ""; getSystemService(NotificationManager.class).cancel(1); super.onDestroy(); }
}
