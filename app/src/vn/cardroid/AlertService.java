package vn.cardroid;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;

/**
 * Keeps alerts running and holds the notification card, the fallback for the drawn slot.
 *
 * Android Auto accepts the card only after one high-importance alert (a short popup). After that,
 * low-importance updates keep the card without any popup.
 */
public final class AlertService extends Service {
    static final String TAG = "CardroidSlot";
    static final String STOP = "stop";
    static final String INTRO = "intro";
    static final String LIVE = "live";
    static volatile boolean running;
    static volatile int sent;
    static volatile int touches;
    static volatile int car = -1;
    static volatile long lastSent;
    static volatile AlertService instance;
    static volatile boolean showingLive;
    static volatile boolean lost;
    static volatile boolean over;
    static volatile String limit = "?";
    static volatile String title = "";
    static volatile String body = "";

    private static final int CARD = 1;
    private static final int KEEP_ALIVE = 2;
    private static final int NOTE = 3;
    private boolean noteShown;
    private static final long INTRO_MS = 12_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private NotificationManager notifications;
    private android.media.AudioManager audio;
    private long introUntil;
    private int introPosts;
    private long messageTime;
    private int tick;
    private boolean readerWasAlive;

    private final BroadcastReceiver carReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            checkCar();
        }
    };

    private Messenger watch;

    private final ServiceConnection watchConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            watch = new Messenger(binder);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            watch = null;
        }
    };

    private void beat(int what) {
        if (watch == null) return;
        try {
            watch.send(Message.obtain(null, what));
        } catch (RemoteException e) {
            watch = null;
        }
    }

    /** Follows the lock at once; re-added when the bubble came back, because the newest window is on top. */
    void guard() {
        boolean again = bubbleAnew && "ok".equals(Hub.readerState);
        boolean dark = ScreenOff.guardWanted(Hub.screenOff(this), live, Hub.panelDark,
                SystemClock.elapsedRealtime() - Hub.panelDarkSeen);
        lift();
        if (dark) guard.set(Guard.DARK, again);
        else guard.set(live && Hub.blackShown && Lock.locked(this) ? Guard.LOCK : Guard.OFF, again);
    }

    /** Arms the pick-up sensor only while the panel is dark in screen-off mode (#77). */
    void lift() {
        if (pickUp == null) return;
        boolean darkFresh = Hub.panelDark && SystemClock.elapsedRealtime() - Hub.panelDarkSeen <= ScreenOff.GUARD_FRESH_MS;
        boolean want = Lift.wanted(Hub.screenOff(this) && live, darkFresh, Hub.lift(this), true);
        try {
            if (want && !liftArmed) {
                liftArmed = sensors.requestTriggerSensor(liftListener, pickUp);
                Log.i("Cardroid", "lift sensor armed=" + liftArmed);
            } else if (!want && liftArmed) {
                sensors.cancelTriggerSensor(liftListener, pickUp);
                liftArmed = false;
            }
        } catch (Throwable e) {
            liftArmed = false;
        }
    }

    private final android.hardware.TriggerEventListener liftListener = new android.hardware.TriggerEventListener() {
        @Override
        public void onTrigger(android.hardware.TriggerEvent event) {
            Hub.liftCount = Lift.next(Hub.liftCount);
            liftArmed = false;
            Log.i("Cardroid", "lift trigger " + Hub.liftCount);
            lift();
        }
    };

    /** Called by DataProvider on the main thread. */
    Bitmap onData(android.os.Bundle data) {
        if (data.getBoolean("drawn") && !Hub.drawn) {
            Hub.drawn = true;
            Log.i(TAG, "own card on the dashboard");
        }
        if (data.containsKey("state")) read(data);
        return art(data);
    }

    /** A new picture for the slot when what it shows changed, or when the reader has none. */
    private Bitmap art(android.os.Bundle data) {
        int w = data.getInt("w");
        int h = data.getInt("h");
        if (!running || w <= 0 || h <= 0 || !Hub.on(this, Hub.ART)) return null;
        if (!live) alert.fake(tick);
        String key = w + "x" + h + alert.limit + alert.over + alert.lost + alert.title + alert.body + alert.mainKind
                + alert.mainDistance + alert.nextKind + alert.nextDistance + alert.bar + alert.board.key() + live;
        if (key.equals(artKey) && data.getBoolean("drawn")) return null;
        artKey = key;
        if (art == null) art = new SlotArt(this);
        lastSent = SystemClock.elapsedRealtime();
        sent++;
        return art.draw(alert, w, h, data.getFloat("density"));
    }

    private SlotArt art;
    private String artKey = "";
    private boolean posted;
    private long waitUntil;

    /** The notification card is only the fallback for when our own picture cannot be drawn. */
    private boolean useCard() {
        if (live && NoShizuku.cardNow(Hub.shizuku, Hub.car(this) == 2)) return true;
        if (!Hub.on(this, Hub.ART)) return true;
        if (Hub.car(this) != 2) return false;
        if (Hub.readerAlive()) return !Hub.drawn && SystemClock.elapsedRealtime() > waitUntil;
        return SystemClock.elapsedRealtime() - Hub.readerSeen > 20_000;
    }

    /** The phone call state from the audio mode (no permission needed); no call if it cannot be read. */
    private int callState() {
        try {
            return Call.fromMode(audio.getMode());
        } catch (RuntimeException e) {
            return Call.IDLE;
        }
    }

    private void read(android.os.Bundle data) {
        if (!live) return;
        alert.call(callState());
        alert.shizuku(Hub.shizuku);
        lastData = SystemClock.elapsedRealtime();
        boolean seen = "ok".equals(data.getString("state"));
        if (!seen) bubbleAnew = true;
        guard();
        if (seen) bubbleAnew = false;
        int[] box = data.getIntArray("box");
        String[] signs = data.getStringArray("extraKinds");
        patch.signs(data.getBoolean("edge") || signs != null && signs.length > 0);
        if (box != null) patch.follow(box[0], box[1], box[2], box[3]);
        if (alert.update(data, lastData)) changed(data);
    }

    private final LiveAlert alert = new LiveAlert();
    private Patch patch;
    private Guard guard;
    private android.hardware.SensorManager sensors;
    private android.hardware.Sensor pickUp;
    private boolean liftArmed;
    private boolean bubbleAnew = true;
    private boolean live;
    private long lastData;
    private long lastPost;

    private void changed(android.os.Bundle cause) {
        title = alert.title;
        body = alert.body;
        limit = alert.limit;
        over = alert.over;
        lost = alert.lost;
        if (cause != null) {
            Log.i(TAG, "live delay ms=" + (System.currentTimeMillis() - cause.getLong("seen", 0))
                    + " at=" + System.currentTimeMillis() + " " + alert.limit + (alert.over ? "!" : "")
                    + " | " + alert.title + " | " + alert.body);
        }
        if (posted && SystemClock.elapsedRealtime() >= introUntil) postLive();
    }

    private void postLive() {
        // Android Auto drops the card about two minutes after the message time, so keep it current.
        messageTime = System.currentTimeMillis();
        notifications.notify(CARD, card("card", alert.title, alert.body, sign(alert.limit, alert.over)));
        lastPost = SystemClock.elapsedRealtime();
        lastSent = lastPost;
        sent++;
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            checkCar();
            Shell.refresh();
            boolean want = NoShizuku.note(noteShown, Hub.shizuku, Hub.car(AlertService.this) == 2);
            if (want && !noteShown) notifications.notify(NOTE, shizukuNote(AlertService.this));
            if (!want && noteShown) cancelNote(AlertService.this);
            noteShown = want;
            if (live) {
                // Never leave a blank patch on screen when nothing is reading it.
                if (Hub.readerAlive() && !Hub.layersUid) patch.show();
                else patch.hide();
                boolean alive = Hub.readerAlive();
                if (!alive && (ScreenOff.restartReader(readerWasAlive, alive, true) || tick % 10 == 9)) Shell.start();
                readerWasAlive = alive;
            }
            guard();
            publish();
            beat(posted ? WatchService.BEAT : WatchService.BYE);
            tick++;
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        notifications = getSystemService(NotificationManager.class);
        audio = getSystemService(android.media.AudioManager.class);
        patch = new Patch(this);
        guard = new Guard(this);
        sensors = getSystemService(android.hardware.SensorManager.class);
        pickUp = Hub.liftSensor(this);
        notifications.createNotificationChannel(new NotificationChannel("intro",
                "Popup khi bắt đầu", NotificationManager.IMPORTANCE_HIGH));
        notifications.createNotificationChannel(new NotificationChannel("card",
                "Ô cảnh báo", NotificationManager.IMPORTANCE_LOW));
        notifications.createNotificationChannel(new NotificationChannel("service",
                "Đang chạy", NotificationManager.IMPORTANCE_MIN));
        notifications.createNotificationChannel(new NotificationChannel("shizuku",
                "Nhắc bật Shizuku", NotificationManager.IMPORTANCE_DEFAULT));
        registerReceiver(carReceiver,
                new IntentFilter("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"),
                Context.RECEIVER_EXPORTED);
        bindService(new Intent(this, WatchService.class), watchConnection,
                BIND_AUTO_CREATE | BIND_IMPORTANT);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notification keepAlive = new Notification.Builder(this, "service")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle("Cardroid đang chạy")
                .setOngoing(true)
                .build();
        // The specialUse type exists from Android 14; before that no type is needed.
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startForeground(KEEP_ALIVE, keepAlive, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(KEEP_ALIVE, keepAlive);
        }
        // Switching between real and made-up numbers starts over.
        if (running && !INTRO.equals(action) && LIVE.equals(action) != live) {
            running = false;
            patch.hide();
            guard.set(Guard.OFF, false);
        }
        if (INTRO.equals(action)) beginIntro();
        if (!running) waitUntil = SystemClock.elapsedRealtime() + 20_000;
        if (!running) {
            running = true;
            sent = 0;
            touches = 0;
            tick = 0;
            live = LIVE.equals(action);
            lastData = 0;
            alert.settings(this);
            Shell.refresh();
            alert.shizuku(Hub.shizuku);
            alert.reset();
            showingLive = live;
            posted = false;
            artKey = "";
            if (live && Hub.readerAlive() && !Hub.layersUid) patch.show();
            title = alert.title;
            body = alert.body;
            limit = "?";
            over = false;
            checkCar();
            handler.removeCallbacks(step);
            handler.post(step);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        instance = null;
        showingLive = false;
        lost = false;
        patch.hide();
        guard.set(Guard.OFF, false);
        if (liftArmed && pickUp != null) {
            try {
                sensors.cancelTriggerSensor(liftListener, pickUp);
            } catch (Throwable e) {
                // nothing to cancel
            }
            liftArmed = false;
        }
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(carReceiver);
        beat(WatchService.BYE);
        unbindService(watchConnection);
        if (posted) notifications.notify(CARD, card("card", "Cardroid đã tắt", "Không có cảnh báo", sign("?", false)));
        // The card only matters on a car screen; on the phone alone it would just be clutter.
        if (Hub.car(this) != 2) notifications.cancel(CARD);
        Log.i(TAG, "stopped");
        super.onDestroy();
    }

    private void beginIntro() {
        introUntil = SystemClock.elapsedRealtime() + INTRO_MS;
        introPosts = 0;
        messageTime = System.currentTimeMillis();
        Log.i(TAG, "intro");
    }

    /** Restarts the popup whenever a car connects, because the card only appears after it. */
    private void checkCar() {
        int state = Hub.car(this);
        if (state != car && state == 2) {
            waitUntil = SystemClock.elapsedRealtime() + 20_000;
            if (posted) beginIntro();
        }
        if (state != car) Log.i(TAG, "car state " + state);
        car = state;
    }

    private void publish() {
        if (live) {
            alert.settings(this);
            alert.call(callState());
            Shell.refresh();
            alert.shizuku(Hub.shizuku);
            long now = SystemClock.elapsedRealtime();
            if (alert.checkStale(now - lastData, now)) changed(null);
        }
        if (!useCard()) {
            if (posted) notifications.cancel(CARD);
            posted = false;
            return;
        }
        if (!posted) {
            posted = true;
            // The Shizuku card needs no "Cardroid đã bật" popup with a made-up 60.
            if (!(live && NoShizuku.cardNow(Hub.shizuku, Hub.car(this) == 2))) beginIntro();
        }
        boolean intro = SystemClock.elapsedRealtime() < introUntil;
        if (intro) {
            // Posted a few times only: continued updates would keep the popup on screen.
            if (introPosts >= 3) return;
            introPosts++;
            lastSent = SystemClock.elapsedRealtime();
            notifications.notify(CARD, card("intro", live ? "Cardroid đã bật" : "Cardroid đã bật (số giả)",
                    "Cảnh báo sẽ nằm ở ô bên dưới", sign("60", false)));
        } else if (live) {
            long now = SystemClock.elapsedRealtime();
            // Android Auto drops the card back to weather when updates are rare, so repeat every second.
            if (now - lastPost >= 900) postLive();
            return;
        } else {
            lastSent = SystemClock.elapsedRealtime();
            messageTime = System.currentTimeMillis();
            notifications.notify(CARD, scenario());
        }
        sent++;
    }

    private Notification scenario() {
        int speed = 50 + tick % 10;
        int ahead = 400 - (tick % 40) * 10;
        String bar = bar(ahead);
        switch ((tick / 10) % 6) {
            case 0:
                return card("card", RING + " 60  " + CAR + " " + speed + "  " + CAM + " " + ahead + " m",
                        RING + " 80: 200 m   " + bar, sign("60", false));
            case 1:
                return card("card", RING + " 60  " + CAR + " " + speed, "Phía trước: chưa có",
                        sign("60", false));
            case 2:
                return card("card", CAM + " " + (120 - tick % 10 * 10) + " m",
                        RING + " 60  " + CAR + " " + speed + "   " + RED + RED + RED + RED + WHITE,
                        sign("60", false));
            case 3:
                return card("card", WARN + " " + (speed + 12) + " km/h", RING + " 60   " + CAM + " 400 m",
                        sign("60", true));
            case 4:
                return card("card", RING + " 60  " + CAR + " " + speed, WARN + " " + ahead + " m",
                        sign("60", false));
            default:
                return card("card", "Mất tín hiệu", "Nhìn biển báo trên đường", sign("?", false));
        }
    }

    private static final String CAR = text(0x1F697);
    private static final String CAM = text(0x1F4F7);
    private static final String RING = text(0x2B55);
    private static final String WARN = text(0x26A0, 0xFE0F);
    private static final String GREEN = text(0x1F7E9);
    private static final String YELLOW = text(0x1F7E8);
    private static final String RED = text(0x1F7E5);
    private static final String WHITE = text(0x2B1C);

    private static String text(int... points) {
        return new String(points, 0, points.length);
    }

    static String bar(int metres) {
        int filled = Math.max(1, Math.min(5, 5 - metres / 100));
        String full = filled >= 4 ? RED : filled == 3 ? YELLOW : GREEN;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 5; i++) out.append(i < filled ? full : WHITE);
        return out.toString();
    }

    /** Plain reminder (no messaging style), so Android Auto does not put it on the car card. */
    static Notification shizukuNote(Context context) {
        Intent open = context.getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (open == null) open = new Intent(context, SetupActivity.class);
        return new Notification.Builder(context, "shizuku")
                .setSmallIcon(R.drawable.icon)
                .setContentTitle(NoShizuku.NOTE_TITLE)
                .setContentText(NoShizuku.NOTE_BODY)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .build();
    }

    static void cancelNote(Context context) {
        context.getSystemService(NotificationManager.class).cancel(NOTE);
    }

    private Notification card(String channel, String title, String body, Bitmap avatar) {
        return card(this, messageTime, channel, title, body, avatar);
    }

    /** Called from the watch process: replaces the card, because cancelling does not remove it from the car. */
    static void postLost(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("card",
                "Ô cảnh báo", NotificationManager.IMPORTANCE_LOW));
        manager.notify(CARD, card(context, System.currentTimeMillis(), "card",
                "Mất tín hiệu", "Nhìn biển báo trên đường", sign("?", false)));
    }

    private static Notification card(Context context, long time, String channel, String title,
            String body, Bitmap avatar) {
        Person person = new Person.Builder().setKey("cardroid").setName(title)
                .setIcon(Icon.createWithBitmap(avatar)).build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(
                new Person.Builder().setName("Tôi").build())
                .addMessage(new Notification.MessagingStyle.Message(body, time, person));
        return new Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.icon)
                .setStyle(style)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setOnlyAlertOnce(true)
                .addAction(action(context, "reply", Notification.Action.SEMANTIC_ACTION_REPLY, true))
                .addAction(action(context, "read", Notification.Action.SEMANTIC_ACTION_MARK_AS_READ, false))
                .build();
    }

    private static Notification.Action action(Context context, String name, int semantic, boolean input) {
        Intent intent = new Intent(name).setClass(context, ActionReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (input ? PendingIntent.FLAG_MUTABLE : PendingIntent.FLAG_IMMUTABLE);
        Bundle extras = new Bundle();
        extras.putBoolean("android.support.action.showsUserInterface", false);
        Notification.Action.Builder builder = new Notification.Action.Builder(null, name,
                PendingIntent.getBroadcast(context, semantic, intent, flags))
                .setSemanticAction(semantic).addExtras(extras);
        if (input) builder.addRemoteInput(new RemoteInput.Builder("text").setLabel("text").build());
        return builder.build();
    }

    static Bitmap sign(String value, boolean over) {
        boolean lost = "?".equals(value);
        Bitmap bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(lost ? 0xFF6B7885 : over ? 0xFFFFFFFF : 0xFFD8232A);
        c.drawCircle(96, 96, 96, p);
        p.setColor(lost ? 0xFF26323F : over ? 0xFFB3161D : 0xFFFFFFFF);
        c.drawCircle(96, 96, 78, p);
        p.setColor(lost || over ? 0xFFFFFFFF : 0xFF111111);
        p.setTextSize(value.length() > 2 ? 76 : 100);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(value, 96, value.length() > 2 ? 123 : 131, p);
        return bitmap;
    }
}
