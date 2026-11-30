package vn.cardroid.spike.mediacard;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser.MediaItem;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Spike: shows fake alert numbers in Android Auto's media card.
 * It never requests audio focus and plays no sound, so other music can keep playing.
 */
public final class CardService extends MediaBrowserService {
    static volatile int intervalMs = 1000;
    private static final String TAG = "CardroidSpike";
    private static final int W = 960;
    private static final int H = 540;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private MediaSession session;
    private boolean running;
    private int tick;

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            publish();
            tick++;
            handler.postDelayed(this, intervalMs);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        session = new MediaSession(this, TAG);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { start(); }
            @Override public void onPlayFromMediaId(String id, Bundle extras) { start(); }
            @Override public void onPlayFromSearch(String query, Bundle extras) { start(); }
            @Override public void onPause() { halt(); }
            @Override public void onStop() { halt(); }
            @Override public void onSkipToNext() { Log.i(TAG, "next pressed"); }
            @Override public void onSkipToPrevious() { Log.i(TAG, "previous pressed"); }
        });
        setSessionToken(session.getSessionToken());
        setState(PlaybackState.STATE_PAUSED);
        publish();
        session.setActive(true);
    }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        session.release();
        super.onDestroy();
    }

    @Override
    public BrowserRoot onGetRoot(String client, int uid, Bundle hints) {
        Log.i(TAG, "browser connected: " + client);
        return new BrowserRoot("root", null);
    }

    @Override
    public void onLoadChildren(String parent, Result<List<MediaItem>> result) {
        List<MediaItem> items = new ArrayList<>();
        items.add(new MediaItem(new MediaDescription.Builder()
                .setMediaId("alert").setTitle("Bảng cảnh báo (số giả)").build(),
                MediaItem.FLAG_PLAYABLE));
        result.sendResult(items);
    }

    private void start() {
        Log.i(TAG, "start, interval " + intervalMs);
        running = true;
        session.setActive(true);
        setState(PlaybackState.STATE_PLAYING);
        handler.removeCallbacks(step);
        handler.post(step);
    }

    private void halt() {
        Log.i(TAG, "halt");
        running = false;
        handler.removeCallbacks(step);
        setState(PlaybackState.STATE_PAUSED);
    }

    private void setState(int state) {
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID
                        | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build());
    }

    private void publish() {
        int speed = 45 + tick % 25;
        int sign = 200 - (tick * 10) % 200;
        int camera = 400 - (tick * 10) % 400;
        Bitmap art = drawPanel(60, speed, 80, sign, camera);
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, "60  |  " + speed + " km/h")
                .putString(MediaMetadata.METADATA_KEY_ARTIST,
                        "Biển 80: " + sign + " m  ·  Camera: " + camera + " m")
                .putBitmap(MediaMetadata.METADATA_KEY_ART, art)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
                .build());
        if (tick % 10 == 0) Log.i(TAG, "tick " + tick + " speed " + speed + " camera " + camera);
    }

    static Bitmap drawPanel(int limit, int speed, int next, int signM, int cameraM) {
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bitmap);
        c.drawColor(0xFF26323F);
        roadSign(c, limit, W / 4f, 140, 115);
        text(c, String.valueOf(speed), W * 0.75f, 175, 170, 0xFFFFFFFF);
        text(c, "km/h", W * 0.75f, 245, 52, 0xFFFFFFFF);
        paint.setColor(0xFF0B141D);
        c.drawRect(0, 276, W, 282, paint);
        roadSign(c, next, W / 4f, 370, 68);
        text(c, signM + " m", W / 4f, 515, 72, 0xFFFFFFFF);
        paint.setColor(0xFFF5A623);
        c.drawCircle(W * 0.75f, 370, 68, paint);
        paint.setColor(0xFF14202E);
        c.drawRoundRect(W * 0.75f - 38, 348, W * 0.75f + 16, 392, 8, 8, paint);
        c.drawRect(W * 0.75f + 22, 358, W * 0.75f + 40, 382, paint);
        text(c, cameraM + " m", W * 0.75f, 515, 72, 0xFFFFFFFF);
        return bitmap;
    }

    private static void roadSign(Canvas c, int value, float x, float y, float r) {
        paint.setColor(0xFFD8232A);
        c.drawCircle(x, y, r, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, r * 0.78f, paint);
        text(c, String.valueOf(value), x, y + r * 0.32f, r * 0.9f, 0xFF111111);
    }

    private static void text(Canvas c, String value, float x, float baseline, float size, int color) {
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(value, x, baseline, paint);
    }
}
