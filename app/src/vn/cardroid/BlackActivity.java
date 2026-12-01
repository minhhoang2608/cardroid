package vn.cardroid;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Dim, nearly black backdrop under the translucent Vietmap bubble. Its exact colour also tells the reader
 * that nothing private is on screen. Everything visible stays below the area the reader captures.
 */
public final class BlackActivity extends Activity {
    static final int BACKDROP = 0xFF050A0F;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView headline;
    private TextView detail;
    private TextView hint;
    private HoldButton hold;
    private LinearLayout actions;
    private boolean started;

    /** "Hold to unlock" button that fills while it is held. */
    private static final class HoldButton extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        HoldButton(android.content.Context c) {
            super(c);
            setContentDescription("Giữ 2 giây để mở khoá");
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = Ui.dp(getContext(), 10);
            float line = Ui.dp(getContext(), 2);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF1C3A57);
            c.drawRoundRect(0, 0, getWidth() * Lock.progress(), getHeight(), r, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(0xFF9FB2C4);
            c.drawRoundRect(line, line, getWidth() - line, getHeight() - line, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(Ui.dp(getContext(), 17));
            paint.setTypeface(Ui.semi(getContext()));
            c.drawText("Giữ 2 giây để mở khoá", getWidth() / 2f, getHeight() / 2f + Ui.dp(getContext(), 6), paint);
            if (Lock.progress() > 0) postInvalidateOnAnimation();
        }
    }

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            boolean want = Hub.wanted(BlackActivity.this) || AlertService.running;
            if (want) started = true;
            if (started && !want) {
                finish();
                return;
            }
            if (Hub.on(BlackActivity.this, Hub.AWAKE)) {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            boolean live = AlertService.running && AlertService.showingLive;
            headline.setText(live ? AlertService.title : "Đang chuẩn bị");
            detail.setText(!Hub.readerAlive() ? "Bộ đọc chưa chạy"
                    : Hub.car(BlackActivity.this) == 2 ? "Đang hiện trên xe" : "Chưa nối Android Auto");
            Lock.expire();
            lockChanged();
            handler.postDelayed(this, 500);
        }
    };

    private void lockChanged() {
        boolean locked = Lock.locked(this);
        hold.setVisibility(locked ? View.VISIBLE : View.GONE);
        actions.setVisibility(locked ? View.GONE : View.VISIBLE);
        hint.setText(locked ? "Màn hình đang khoá chạm. Bấm nút nguồn thì điện thoại tự quay lại đây."
                : "Đã mở khoá. Không chạm 15 giây thì khoá lại.");
        int[] at = new int[2];
        hold.getLocationOnScreen(at);
        if (locked) Lock.button.set(at[0], at[1], at[0] + hold.getWidth(), at[1] + hold.getHeight());
        hold.invalidate();
        if (AlertService.instance != null) AlertService.instance.guard();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        WindowManager.LayoutParams params = getWindow().getAttributes();
        // The lowest the phone allows; the reader captures pixels, not light.
        params.screenBrightness = 0f;
        getWindow().setAttributes(params);
        getWindow().setNavigationBarColor(BACKDROP);
        getWindow().setStatusBarColor(BACKDROP);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BACKDROP);
        LinearLayout words = Ui.column(this);
        headline = Ui.text(this, "", 22, 0xFFDCE6EF);
        headline.setTypeface(Ui.head(this));
        detail = Ui.text(this, "", 15, 0xFF9FB2C4);
        words.addView(headline);
        Ui.add(words, detail, 4);
        hint = Ui.text(this, "", 14, 0xFF7F93A6);
        Ui.add(words, hint, 12);
        hold = new HoldButton(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.FILL, Ui.dp(this, 60));
        p.topMargin = Ui.dp(this, 16);
        words.addView(hold, p);
        actions = Ui.column(this);
        Ui.add(actions, Ui.button(this, "Về trang chủ", 0xFF1C3A57, 0xFFDCE6EF, 56, () ->
                startActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                        .addCategory(android.content.Intent.CATEGORY_HOME)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))), 0);
        Ui.add(actions, Ui.button(this, "Tắt cảnh báo", 0, 0xFF9FB2C4, 56, () -> {
            Hub.manual = false;
            Hub.paused = true;
            stopService(new android.content.Intent(this, AlertService.class));
            finish();
        }), 12);
        Ui.add(words, actions, 16);
        root.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            words.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), bottom + Ui.dp(this, 20));
            return insets;
        });
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, this::back);
        }
    }

    /** Also without the guard window (no overlay permission) nothing reacts while locked. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (Lock.locked(this)) return Lock.touch(e);
        Lock.touched();
        return super.dispatchTouchEvent(e);
    }

    private void back() {
        if (!Lock.locked(this)) moveTaskToBack(true);
    }

    /** Before Android 13. */
    @Override
    public void onBackPressed() {
        back();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Lock.close();
        Hub.blackShown = true;
        Lock.listener(this::lockChanged);
        handler.post(refresh);
    }

    @Override
    protected void onStop() {
        Hub.blackShown = false;
        Lock.listener(() -> { });
        handler.removeCallbacks(refresh);
        if (AlertService.instance != null) AlertService.instance.guard();
        super.onStop();
    }
}
