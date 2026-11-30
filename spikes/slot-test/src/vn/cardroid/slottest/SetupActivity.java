package vn.cardroid.slottest;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class SetupActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] states = new TextView[4];
    private Button next;
    private Runnable nextAction;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            boolean notify = getSystemService(NotificationManager.class).areNotificationsEnabled();
            boolean vietmap = getPackageManager().getLaunchIntentForPackage("vn.vietmap.live") != null;
            boolean reader = Hub.readerAlive();
            boolean overlay = Settings.canDrawOverlays(SetupActivity.this);
            boolean[] done = {notify && overlay, vietmap && Hub.bubbleSeen, reader, reader && Hub.bubbleSeen};
            for (int i = 0; i < 4; i++) {
                states[i].setText(done[i] ? "Xong" : "Cần làm");
                states[i].setTextColor(done[i] ? Ui.GREEN : Ui.AMBER);
            }
            if (!notify) {
                show("Cho phép thông báo", () -> startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
            } else if (!overlay) {
                show("Cho phép hiện trên ứng dụng khác", () -> startActivity(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:" + getPackageName()))));
            } else if (!reader && !Shell.up()) {
                show("Mở Shizuku và bấm Start", () -> {
                    Intent open = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
                    if (open != null) startActivity(open);
                });
            } else if (!reader && !Shell.allowed()) {
                show("Cho Cardroid dùng Shizuku", Shell::ask);
            } else if (!reader) {
                show("Bật bộ đọc", Shell::start);
            } else if (!Hub.bubbleSeen) {
                show("Mở Vietmap và thử đọc", () -> {
                    Hub.paused = false;
                    Hub.manual = true;
                    Hub.retry = true;
                });
            } else {
                show("Xong", SetupActivity.this::finish);
            }
            handler.postDelayed(this, 1_000);
        }
    };

    private void show(String text, Runnable action) {
        next.setText(text);
        nextAction = action;
        next.setEnabled(action != null);
        next.setAlpha(action == null ? 0.6f : 1);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this);
        page.addView(Ui.back(this));
        Ui.add(page, Ui.title(this, "Thiết lập", 32), 8);
        String[][] steps = {
            {"1. Cho phép thông báo và hiện nổi", "Để hiện trong ô, và đọc khi bạn mở app khác"},
            {"2. Bật bong bóng Vietmap", "Chọn mẫu 2×2 trong cài đặt Vietmap"},
            {"3. Bật Shizuku", "Làm lại sau mỗi lần khởi động máy"},
            {"4. Tìm thấy bong bóng", "Tự tìm, để bong bóng ở nửa trái phía trên"},
        };
        for (int i = 0; i < 4; i++) {
            LinearLayout words = Ui.column(this);
            TextView head = Ui.text(this, steps[i][0], 17, Ui.INK);
            head.setTypeface(Ui.semi(this));
            words.addView(head);
            words.addView(Ui.text(this, steps[i][1], 14, Ui.MUTED));
            states[i] = Ui.text(this, "", 15, Ui.AMBER);
            states[i].setTypeface(Ui.semi(this));
            Ui.add(page, Ui.row(this, words, states[i], 78), i == 0 ? 12 : 0);
            page.addView(Ui.line(this));
        }
        Ui.add(page, Ui.note(this, "Cardroid chỉ đọc vùng bong bóng Vietmap khi cảnh báo đang bật. "
                + "Hình không được lưu hay gửi đi.", 0xFFE4EEF9, Ui.INK), 20);
        next = Ui.button(this, "", Ui.BLUE, 0xFFFFFFFF, 56, () -> {
            if (nextAction != null) nextAction.run();
        });
        Ui.addBottom(page, next);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refresh);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }
}
