package vn.cardroid;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class TestActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] values = new TextView[5];
    private android.widget.Button on;
    private android.widget.Button off;
    private TextView note;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            values[0].setText(Hub.car(TestActivity.this) == 2 ? "Đã nối" : "Chưa nối");
            long ago = (android.os.SystemClock.elapsedRealtime() - AlertService.lastSent) / 1000;
            values[1].setText(AlertService.sent == 0 ? "-" : ago + " giây trước");
            values[2].setText(String.valueOf(AlertService.sent));
            values[3].setText(String.valueOf(AlertService.touches));
            boolean fake = AlertService.running && !AlertService.showingLive;
            boolean real = AlertService.running && AlertService.showingLive;
            values[4].setText(fake ? "Đang bật số giả" : real ? "Đang chạy số thật" : "Đang tắt");
            values[4].setTextColor(fake ? Ui.AMBER : real ? Ui.GREEN : Ui.MUTED);
            enable(on, !fake);
            enable(off, fake);
            note.setVisibility(fake ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
            handler.postDelayed(this, 500);
        }
    };

    /** Sample readings for the diagnostics page, one second apart. */
    static void addFakeEntries(long now) {
        Diag.apply(DiagLog.APP, false, Diag.entry(now - 3000, "Giới hạn 60", ""));
        Diag.apply(DiagLog.APP, false, Diag.entry(now - 2000, "Camera 300 m", ""));
        Diag.apply(DiagLog.APP, false, Diag.entry(now - 1000, "?", "glyph không khớp"));
        Diag.apply(DiagLog.APP, false, Diag.entry(now, Diag.LOST, Diag.LOST));
    }

    private static void enable(android.widget.Button b, boolean yes) {
        if (b.isEnabled() == yes) return;
        b.setEnabled(yes);
        b.setAlpha(yes ? 1 : 0.35f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this);
        page.addView(Ui.back(this));
        Ui.add(page, Ui.title(this, "Thử với số giả", 32), 8);
        Ui.add(page, Ui.text(this, "Dùng để xem ô có hiện trên xe không. Chỉ thử khi xe đỗ.", 16, Ui.INK), 16);
        on = Ui.button(this, "Bật thử", Ui.BLUE, 0xFFFFFFFF, 60, () -> {
            Hub.manual = false;
            Hub.paused = true;
            addFakeEntries(System.currentTimeMillis());
            stopService(new Intent(this, AlertService.class));
            handler.postDelayed(() -> startForegroundService(new Intent(this, AlertService.class)), 600);
        });
        Ui.add(page, on, 20);
        String[] names = {"Android Auto", "Lần gửi cuối", "Số lần gửi", "Nút bị chạm", "Trạng thái"};
        for (int i : new int[] {4, 0, 1, 2, 3}) {
            values[i] = Ui.text(this, "", 16, Ui.INK);
            values[i].setTypeface(Ui.semi(this));
            Ui.add(page, Ui.row(this, Ui.text(this, names[i], 16, Ui.INK), values[i], 48), i == 4 ? 16 : 0);
            page.addView(Ui.line(this));
        }
        note = Ui.note(this, "Số đang hiện là giả. Không dùng để lái xe.", 0xFFFFF3DC, 0xFF4A3200);
        Ui.add(page, note, 20);
        off = Ui.button(this, "Tắt thử", 0, Ui.INK, 56, () -> {
            stopService(new Intent(this, AlertService.class));
            Hub.paused = false;
        });
        Ui.addBottom(page, off);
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
