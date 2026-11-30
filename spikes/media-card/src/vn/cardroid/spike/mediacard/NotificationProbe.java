package vn.cardroid.spike.mediacard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.Log;

/** Spike: shows fake alerts in the weather slot of Android Auto's dashboard. */
public final class NotificationProbe extends BroadcastReceiver {
    private static final String TAG = "CardroidSpike";
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static int tick;

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.i(TAG, "action " + intent.getAction());
    }

    /**
     * mode bits: 1 fixed message timestamp; 2 low-importance channel; 4 speed as name and limit
     * sign as avatar; 8 panel image attached; 16 two text lines; 32 styled text; 64 emoji;
     * 128 group conversation title; 256 no reply action; 512 no mark-as-read action; 1024 gauge avatar.
     */
    static void run(Context context, int updates, int mode) {
        Context app = context.getApplicationContext();
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("probe", "Thử cảnh báo",
                NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel("probe_low", "Thử cảnh báo (im lặng)",
                NotificationManager.IMPORTANCE_LOW));
        long start = System.currentTimeMillis();
        nm.cancelAll();
        HANDLER.removeCallbacksAndMessages(null);
        tick = 0;
        HANDLER.post(new Runnable() {
            @Override
            public void run() {
                long when = (mode & 1) != 0 ? start : System.currentTimeMillis();
                nm.notify(1, build(app, when, (mode & 2) != 0 ? "probe_low" : "probe", mode));
                Log.i(TAG, "notification " + tick);
                if (++tick < updates) HANDLER.postDelayed(this, 1000);
            }
        });
    }

    private static String emoji(int... points) {
        return new String(points, 0, points.length);
    }

    private static Notification build(Context app, long when, String channel, int mode) {
        int limit = (tick / 10) % 2 == 0 ? 60 : 50;
        int speed = 45 + tick % 25;
        int sign = 200 - tick * 10 % 200;
        int camera = 400 - tick * 10 % 400;
        CharSequence name = "Cardroid";
        CharSequence body = limit + " | " + speed + " km/h. Camera " + camera + " m";
        Person.Builder person = new Person.Builder().setKey("cardroid");
        if ((mode & 4) != 0) {
            name = speed + " km/h";
            body = "Biển 80: " + sign + " m · Camera: " + camera + " m";
            person.setIcon(Icon.createWithBitmap(
                    (mode & 1024) != 0 ? gauge(limit, speed) : sign(limit)));
        }
        if ((mode & 16) != 0) {
            body = "Biển 80: " + sign + " m" + System.lineSeparator() + "Camera: " + camera + " m";
        }
        if ((mode & 32) != 0) {
            SpannableString styledName = new SpannableString(name);
            styledName.setSpan(new ForegroundColorSpan(0xFFFFB020), 0, name.length(), 0);
            styledName.setSpan(new RelativeSizeSpan(1.6f), 0, name.length(), 0);
            name = styledName;
            SpannableString styledBody = new SpannableString(body);
            styledBody.setSpan(new ForegroundColorSpan(0xFFFF4040), 0, 8, 0);
            styledBody.setSpan(new RelativeSizeSpan(1.5f), 0, body.length(), 0);
            body = styledBody;
        }
        if ((mode & 64) != 0) {
            name = emoji(0x1F697) + " " + speed + " km/h   " + emoji(0x1F4F7) + " " + camera + " m";
            body = emoji(0x2B55) + " 80: " + sign + " m   " + emoji(0x26A0, 0xFE0F)
                    + emoji(0x1F6B8, 0x1F6A7) + "  " + emoji(0x1F7E9, 0x1F7E9, 0x1F7E8, 0x2B1C, 0x2B1C);
        }
        Person cardroid = person.setName(name).build();
        Notification.MessagingStyle.Message message =
                new Notification.MessagingStyle.Message(body, when, cardroid);
        if ((mode & 8) != 0) message.setData("image/png", ImageProvider.PANEL);
        Notification.MessagingStyle style = new Notification.MessagingStyle(
                new Person.Builder().setName("Tôi").build()).addMessage(message);
        if ((mode & 128) != 0) {
            style.setConversationTitle("Giới hạn " + limit + " km/h").setGroupConversation(true);
        }
        Notification.Builder builder = new Notification.Builder(app, channel);
        if ((mode & 8) != 0) {
            builder.setLargeIcon(CardService.drawPanel(limit, speed, 80, sign, camera));
        }
        builder.setSmallIcon(R.drawable.icon)
                .setStyle(style)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setOnlyAlertOnce(true);
        if ((mode & 256) == 0) {
            builder.addAction(action(app, "reply", Notification.Action.SEMANTIC_ACTION_REPLY, true));
        }
        if ((mode & 512) == 0) {
            builder.addAction(action(app, "read", Notification.Action.SEMANTIC_ACTION_MARK_AS_READ, false));
        }
        return builder.build();
    }

    /** A gauge: speed in the middle, ring = speed against the limit. */
    private static Bitmap gauge(int limit, int speed) {
        Bitmap bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int color = speed > limit ? 0xFFE5262E : speed > limit - 6 ? 0xFFF5A623 : 0xFF2EA566;
        p.setColor(speed > limit ? 0xFF6E0F14 : 0xFF14202E);
        c.drawCircle(128, 128, 128, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(28);
        p.setColor(0xFF45566A);
        c.drawArc(20, 20, 236, 236, 130, 280, false, p);
        p.setColor(color);
        c.drawArc(20, 20, 236, 236, 130, Math.min(280f, 280f * speed / (limit * 1.2f)), false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(116);
        c.drawText(String.valueOf(speed), 128, 168, p);
        return bitmap;
    }

    private static Bitmap sign(int limit) {
        Bitmap bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFD8232A);
        c.drawCircle(96, 96, 96, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(96, 96, 74, p);
        p.setColor(0xFF111111);
        p.setTextSize(92);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(String.valueOf(limit), 96, 128, p);
        return bitmap;
    }

    private static Notification.Action action(Context app, String name, int semantic, boolean input) {
        Intent intent = new Intent(name).setClass(app, NotificationProbe.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (input ? PendingIntent.FLAG_MUTABLE : PendingIntent.FLAG_IMMUTABLE);
        Bundle extras = new Bundle();
        extras.putBoolean("android.support.action.showsUserInterface", false);
        Notification.Action.Builder builder = new Notification.Action.Builder(null, name,
                PendingIntent.getBroadcast(app, semantic, intent, flags))
                .setSemanticAction(semantic).addExtras(extras);
        if (input) builder.addRemoteInput(new RemoteInput.Builder("text").setLabel("text").build());
        return builder.build();
    }
}
