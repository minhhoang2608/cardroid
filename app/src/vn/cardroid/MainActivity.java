package vn.cardroid;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ImageView sign;
    private TextView headline;
    private TextView detail;
    private TextView status;
    private Button toggle;
    private String drawn = "";

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            boolean want = Hub.wanted(MainActivity.this);
            boolean live = AlertService.running && AlertService.showingLive;
            String key = live ? AlertService.limit + AlertService.over : "?";
            if (!key.equals(drawn)) {
                drawn = key;
                sign.setImageBitmap(AlertService.sign(live ? AlertService.limit : "?", live && AlertService.over));
            }
            headline.setText(live ? AlertService.title : "Chưa chạy");
            detail.setText(live ? AlertService.body
                    : Hub.on(MainActivity.this, Hub.AUTO) ? "Tự bật khi nối Android Auto" : "Bật bằng nút bên dưới");
            Shell.refresh();
            status.setText(NoShizuku.home(Hub.shizuku, Hub.readerAlive(), live, Hub.car(MainActivity.this) == 2));
            toggle.setText(want || AlertService.running ? "Tắt cảnh báo trên xe" : "Bật cảnh báo trên xe");
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this);

        LinearLayout brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icon);
        logo.setClipToOutline(true);
        logo.setBackground(Ui.box(this, Ui.BLUE, 11));
        logo.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        brand.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView name = Ui.title(this, "Cardroid", 36);
        name.setPadding(Ui.dp(this, 12), 0, 0, 0);
        brand.addView(name);
        Ui.add(page, brand, 8);

        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.box(this, Ui.BLUE, 12));
        int p = Ui.dp(this, 20);
        card.setPadding(p, p, p, p);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        sign = new ImageView(this);
        top.addView(sign, new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        LinearLayout words = Ui.column(this);
        words.setPadding(Ui.dp(this, 16), 0, 0, 0);
        headline = Ui.text(this, "", 26, 0xFFFFFFFF);
        headline.setTypeface(Ui.head(this));
        detail = Ui.text(this, "", 15, 0xFFFFFFFF);
        words.addView(headline);
        words.addView(detail);
        top.addView(words, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        card.addView(top);
        status = Ui.text(this, "", 15, 0xFFFFFFFF);
        Ui.add(card, status, 14);
        Ui.add(page, card, 20);

        toggle = Ui.button(this, "", Ui.INK, 0xFFFFFFFF, 60, () -> {
            if (Hub.wanted(this) || AlertService.running) {
                Hub.manual = false;
                Hub.paused = true;
                stopService(new Intent(this, AlertService.class));
            } else {
                Hub.paused = false;
                Hub.manual = true;
                startForegroundService(new Intent(this, AlertService.class).setAction(AlertService.LIVE));
            }
        });
        Ui.add(page, toggle, 20);

        setting(page, "Tự bật khi nối Android Auto", Hub.AUTO, 12);
        setting(page, "Nhấn mạnh khi gần camera", Hub.CAMERA, 0);
        setting(page, "Nhấn mạnh khi quá tốc độ", Hub.OVER, 0);
        setting(page, "Giữ điện thoại thức khi chạy", Hub.AWAKE, 0);
        setting(page, "Ô tự vẽ trên xe", Hub.ART, 0);
        View[] lockRow = new View[2];
        View[] liftRow = new View[2];
        boolean hasLift = Hub.liftSensor(this) != null;
        setting(page, "Tắt hẳn màn hình khi chạy", ScreenOff.SUBTITLE, Hub.SCREENOFF,
                ScreenOff.DEFAULT, 0, on -> {
                    for (View v : lockRow) v.setVisibility(ScreenOff.lockRowShown(on) ? View.VISIBLE : View.GONE);
                    for (View v : liftRow) v.setVisibility(Lift.rowShown(on, hasLift) ? View.VISIBLE : View.GONE);
                });
        View[] lift = setting(page, "Nhấc máy lên thì sáng màn", null, Hub.LIFT, Lift.DEFAULT, 0, null);
        liftRow[0] = lift[0];
        liftRow[1] = lift[1];
        for (View v : liftRow) v.setVisibility(Lift.rowShown(Hub.screenOff(this), hasLift) ? View.VISIBLE : View.GONE);
        View[] lock = setting(page, "Khoá chạm ở màn hình đen", null, Hub.LOCK, true, 0, null);
        lockRow[0] = lock[0];
        lockRow[1] = lock[1];
        for (View v : lockRow) v.setVisibility(ScreenOff.lockRowShown(Hub.screenOff(this)) ? View.VISIBLE : View.GONE);
        setting(page, "Tắt Vietmap khi ngắt xe", Hub.CLOSE, 0);
        link(page, "Thiết lập", "4 bước", SetupActivity.class);
        link(page, "Thử với số giả", "Mở", TestActivity.class);
        link(page, "Chẩn đoán", "Mở", DiagActivity.class);
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            String version = AppVersion.line(info.versionName, info.getLongVersionCode(), Stamp.RELEASE, Stamp.COMMIT);
            if (!version.isEmpty()) {
                TextView v = Ui.text(this, version, 13, Ui.MUTED);
                v.setGravity(android.view.Gravity.CENTER);
                Ui.add(page, v, 16);
            }
        } catch (Exception e) {
            // No version line rather than a wrong one.
        }

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        handleExtra(getIntent());
    }

    private void setting(LinearLayout page, String label, String key, int top) {
        setting(page, label, null, key, true, top, null);
    }

    /** Returns the row and its divider line. Hiding never writes the pref, so the old value comes back. */
    private View[] setting(LinearLayout page, String label, String hint, String key, boolean def, int top,
            java.util.function.Consumer<Boolean> changed) {
        CheckBox box = new CheckBox(this);
        box.setChecked(Hub.prefs(this).getBoolean(key, def));
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(Ui.BLUE));
        box.setContentDescription(label);
        box.setOnCheckedChangeListener((v, on) -> {
            Hub.prefs(this).edit().putBoolean(key, on).apply();
            if (changed != null) changed.accept(on);
        });
        View left = Ui.text(this, label, 16, Ui.INK);
        if (hint != null) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(left);
            col.addView(Ui.text(this, hint, 13, Ui.MUTED));
            left = col;
        }
        LinearLayout row = Ui.row(this, left, box, 60);
        row.setOnClickListener(v -> box.toggle());
        Ui.add(page, row, top);
        View line = Ui.line(this);
        page.addView(line);
        return new View[] {row, line};
    }

    private void link(LinearLayout page, String label, String hint, Class<?> target) {
        LinearLayout row = Ui.row(this, Ui.text(this, label, 16, Ui.INK), Ui.text(this, hint, 16, Ui.MUTED), 60);
        row.setOnClickListener(v -> startActivity(new Intent(this, target)));
        Ui.add(page, row, 0);
        page.addView(Ui.line(this));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleExtra(intent);
    }

    /** For tests, debug builds only: `am start ... --es do start|live|stop|intro|hang|die`. */
    private void handleExtra(Intent intent) {
        String extra = intent.getStringExtra("do");
        if (extra == null) return;
        // Release builds ignore this: any app could start the activity with it.
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return;
        if ("hang".equals(extra)) {
            handler.postDelayed(() -> android.os.SystemClock.sleep(12_000), 500);
        } else if ("die".equals(extra)) {
            android.os.Process.killProcess(android.os.Process.myPid());
        } else if ("stop".equals(extra)) {
            Hub.manual = false;
            Hub.paused = true;
            stopService(new Intent(this, AlertService.class));
        } else {
            Hub.paused = "start".equals(extra);
            Hub.manual = "live".equals(extra);
            startForegroundService(new Intent(this, AlertService.class)
                    .setAction("start".equals(extra) ? null : extra));
        }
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
