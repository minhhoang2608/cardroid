package vn.cardroid.slottest;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The look from the "Màn hình Cardroid" design: colours, type and rows shared by the phone screens. */
final class Ui {
    static final int PAGE = 0xFFF5F8FB;
    static final int INK = 0xFF14202E;
    static final int MUTED = 0xFF526173;
    static final int LINE = 0xFFD3DDE7;
    static final int BLUE = 0xFF0B56A8;
    static final int GREEN = 0xFF14703F;
    static final int AMBER = 0xFF8F5800;
    static final int FILL = LinearLayout.LayoutParams.MATCH_PARENT;
    static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Headline face; condensed like the design's Barlow Semi Condensed. */
    static Typeface head(Context c) {
        return c.getResources().getFont(R.font.barlow_bold);
    }

    static Typeface semi(Context c) {
        return c.getResources().getFont(R.font.bevietnam_semibold);
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setTypeface(c.getResources().getFont(R.font.bevietnam_regular));
        v.setIncludeFontPadding(false);
        return v;
    }

    static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    /** Scrollable page with the design's padding; returns the column to fill. */
    static LinearLayout page(Activity a) {
        LinearLayout column = column(a);
        column.setBackgroundColor(PAGE);
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(PAGE);
        scroll.setFillViewport(true);
        scroll.addView(column, new ViewGroup.LayoutParams(FILL, WRAP));
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
            column.setPadding(dp(a, 20), bars.top + dp(a, 16), dp(a, 20), bars.bottom + dp(a, 20));
            return insets;
        });
        a.setContentView(scroll);
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        return column;
    }

    static void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(FILL, WRAP);
        p.topMargin = dp(parent.getContext(), topDp);
        parent.addView(v, p);
    }

    static void addBottom(LinearLayout parent, View v) {
        View space = new View(parent.getContext());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(FILL, 0, 1);
        parent.addView(space, p);
        add(parent, v, 20);
    }

    static GradientDrawable box(Context c, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static Button button(Context c, String s, int back, int ink, int heightDp, Runnable click) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTextColor(ink);
        b.setTypeface(semi(c));
        b.setStateListAnimator(null);
        GradientDrawable d = box(c, back, 10);
        if (back == 0) d.setStroke(dp(c, 2), ink);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33808080), d, null));
        b.setMinHeight(dp(c, heightDp));
        b.setOnClickListener(v -> click.run());
        return b;
    }

    static View line(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(FILL, Math.max(1, dp(c, 1))));
        return v;
    }

    static LinearLayout row(Context c, View left, View right, int minDp) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(c, minDp));
        r.addView(left, new LinearLayout.LayoutParams(0, WRAP, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.leftMargin = dp(c, 14);
        r.addView(right, p);
        return r;
    }

    static TextView back(Activity a) {
        TextView v = text(a, "Quay lại", 16, BLUE);
        v.setPaintFlags(v.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setMinHeight(dp(a, 44));
        v.setOnClickListener(x -> a.finish());
        return v;
    }

    static TextView title(Context c, String s, float sp) {
        TextView v = text(c, s, sp, INK);
        v.setTypeface(head(c));
        return v;
    }

    static TextView note(Context c, String s, int back, int ink) {
        TextView v = text(c, s, 15, ink);
        v.setBackground(box(c, back, 12));
        int p = dp(c, 18);
        v.setPadding(p, p, p, p);
        v.setLineSpacing(0, 1.2f);
        return v;
    }
}
