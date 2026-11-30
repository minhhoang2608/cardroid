package vn.cardroid.spike.mediacard;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Test entry point: `--ei ms 500` sets the card interval, `--ei notify 30` posts 30 updates. */
public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CardService.intervalMs = Math.max(100, getIntent().getIntExtra("ms", 1000));
        int updates = getIntent().getIntExtra("notify", 0);
        if (updates > 0) NotificationProbe.run(this, updates, getIntent().getIntExtra("mode", 0));
        TextView text = new TextView(this);
        text.setPadding(48, 160, 48, 48);
        text.setTextSize(18);
        text.setText("Cardroid Spike: thẻ nhạc với số giả.\nChu kỳ: "
                + CardService.intervalMs + " ms.\nMở app này trong Android Auto để thử.");
        setContentView(text);
    }
}
