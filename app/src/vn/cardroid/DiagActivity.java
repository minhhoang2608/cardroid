package vn.cardroid;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.ZoneId;

public final class DiagActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this);
        page.addView(Ui.back(this));
        Ui.add(page, Ui.title(this, "Chẩn đoán", 32), 8);
        list = Ui.column(this);
        Ui.add(page, list, 16);
        Button[] copy = new Button[1];
        copy[0] = Ui.button(this, "Sao chép", 0, Ui.INK, 56, () -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            if (cm == null) return;
            cm.setPrimaryClip(ClipData.newPlainText("Cardroid", DiagLog.APP.toText()));
            copy[0].setText("Đã sao chép");
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> copy[0].setText("Sao chép"), 2000);
        });
        Ui.addBottom(page, copy[0]);
    }

    @Override
    protected void onResume() {
        super.onResume();
        list.removeAllViews();
        java.util.List<DiagLog.Entry> all = DiagLog.APP.entries();
        if (all.isEmpty()) {
            list.addView(Ui.text(this, "Chưa có lần đọc nào.", 16, Ui.MUTED));
            return;
        }
        ZoneId z = ZoneId.systemDefault();
        for (DiagLog.Entry e : all) {
            TextView result = Ui.text(this, e.result, 16, Ui.INK);
            result.setTypeface(Ui.semi(this));
            list.addView(Ui.row(this, Ui.text(this, DiagLog.time(e, z), 16, Ui.INK), result, 48));
            if (!e.reason.isEmpty()) {
                Ui.add(list, Ui.text(this, e.reason, 14, Ui.MUTED), 0);
            }
            list.addView(Ui.line(this));
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
