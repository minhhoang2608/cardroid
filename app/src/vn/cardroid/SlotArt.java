package vn.cardroid;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the whole slot on the car's dashboard: the limit in the first of three columns, four signs beside it. Sizes are fractions of the height, so it fits any car; long
 * words shrink to the space left. Kinds: a number = limit sign, "camera", "ai", other = unknown warning.
 */
final class SlotArt {
    private static final int CARD = 0xFF1F2226;
    private static final int CARD_OVER = 0xFF8E161C;
    private static final int RED = 0xFFD8232A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFF6B7885;
    private static final int SOFT = 0xFFC3CED9;
    private static final int SOFT_OVER = 0xFFFFD9D6;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface head;
    private final Typeface words;
    private Canvas c;
    private float h;

    SlotArt(Context context) {
        head = context.getResources().getFont(R.font.barlow_bold);
        words = context.getResources().getFont(R.font.bevietnam_semibold);
    }

    Bitmap draw(LiveAlert a, int width, int height, float density) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        c = new Canvas(bitmap);
        h = height;
        // Black behind the rounded corners, like Android Auto's own background, hides the card underneath.
        c.drawColor(0xFF000000);
        p.setStyle(Paint.Style.FILL);
        p.setColor(a.over ? CARD_OVER : CARD);
        float r = 26 * density;
        c.drawRoundRect(0, 0, width, height, r, r, p);
        float pad = h * 0.12f;
        float d = Math.min(h - 2 * pad, width / 3f - h * 0.10f);
        sign(a.limit, a.lost ? pad + d / 2 : width / 6f + h * 0.02f, h / 2, d / 2, a.lost);
        float x = pad + d + h * 0.15f;
        float w = width - x - pad;
        int soft = a.over ? SOFT_OVER : SOFT;
        if (a.lost) {
            text(words, a.title, x, h * 0.47f, h * 0.19f, w, WHITE);
            text(words, a.body, x, h * 0.70f, h * 0.135f, w, soft);
            return bitmap;
        }
        cells(a, width);
        return bitmap;
    }

    /** Two rows of two beside the limit: a sign with its distance below, or a larger sign in force. */
    private void cells(LiveAlert a, int width) {
        List<Board.Sign> signs = a.board.shown();
        float left = width / 3f;
        float cw = (width - left - h * 0.06f) / 2;
        float ch = h / 2;
        for (int i = 0; i < Board.CELLS; i++) {
            float cx = left + cw * (i % 2) + cw / 2;
            float top = ch * (i / 2) + (i < 2 ? h * 0.035f : h * 0.012f);
            if (i >= signs.size()) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(a.over ? 0x22FFFFFF : 0x14FFFFFF);
                c.drawCircle(cx, top + ch * 0.47f, h * 0.05f, p);
                continue;
            }
            Board.Sign s = signs.get(i);
            if (s.at.isEmpty()) {
                icon(s.kind, s.pic, cx, top + ch * 0.49f, h * 0.185f);
                continue;
            }
            int layer = -1;
            if (s.alpha() < 255) layer = c.saveLayerAlpha(cx - cw / 2, top, cx + cw / 2, top + ch, s.alpha());
            icon(s.kind, s.pic, cx, top + h * 0.15f, h * 0.145f);
            String label = s.label();
            p.setTypeface(head);
            p.setTextSize(h * 0.17f);
            float tw = Math.min(p.measureText(label), cw * 0.96f);
            text(head, label, cx - tw / 2, top + h * 0.435f, h * 0.17f, cw * 0.96f, s.stale ? GREY : near(a, s));
            if (layer >= 0) c.restoreToCount(layer);
        }
    }

    /** Cameras get a colour by distance, as the bar on the old card did. */
    private static int near(LiveAlert a, Board.Sign s) {
        if (a.over || !a.bar() || !Kinds.camera(s.kind) || s.metres < 0 || s.metres > 500) return WHITE;
        return s.metres < 200 ? 0xFFFF6B63 : s.metres < 300 ? 0xFFF4B942 : 0xFF6BD694;
    }

    private void picture(int[] pixels, float cx, float cy, float r) {
        Bitmap b = Bitmap.createBitmap(pixels, Kinds.PIC, Kinds.PIC, Bitmap.Config.ARGB_8888);
        p.setColor(0xFFFFFFFF);
        p.setFilterBitmap(true);
        c.drawBitmap(b, new Rect(0, 0, Kinds.PIC, Kinds.PIC), new RectF(cx - r, cy - r, cx + r, cy + r), p);
    }

    /** Made-up signs for the test screen: no overtaking, the lowest speed allowed, no stopping. */
    static List<int[]> samples(int count) {
        List<int[]> out = new ArrayList<>();
        int n = Kinds.PIC;
        for (int k = 0; k < count; k++) {
            Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(k == 1 ? WHITE : RED);
            c.drawCircle(n / 2f, n / 2f, n / 2f, p);
            p.setColor(k == 0 ? WHITE : 0xFF1F6FE0);
            c.drawCircle(n / 2f, n / 2f, n * (k == 1 ? 0.47f : 0.40f), p);
            if (k == 0) {
                p.setColor(RED);
                c.drawRoundRect(n * 0.17f, n * 0.40f, n * 0.47f, n * 0.62f, 6, 6, p);
                p.setColor(0xFF111111);
                c.drawRoundRect(n * 0.53f, n * 0.40f, n * 0.83f, n * 0.62f, 6, 6, p);
            } else if (k == 1) {
                p.setColor(WHITE);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(n * 0.5f);
                c.drawText("60", n / 2f, n * 0.68f, p);
            } else {
                p.setColor(RED);
                p.setStrokeWidth(n * 0.1f);
                c.drawLine(n * 0.22f, n * 0.22f, n * 0.78f, n * 0.78f, p);
                c.drawLine(n * 0.78f, n * 0.22f, n * 0.22f, n * 0.78f, p);
            }
            int[] px = new int[n * n];
            b.getPixels(px, 0, n, 0, 0, n, n);
            out.add(px);
        }
        return out;
    }

    /** Baseline text, shrunk to fit. */
    private void text(Typeface face, String s, float x, float y, float size, float max, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(size);
        float w = p.measureText(s);
        if (w > max) p.setTextSize(size * Math.max(0.5f, max / w));
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    private void sign(String value, float cx, float cy, float r, boolean lost) {
        p.setStyle(Paint.Style.FILL);
        boolean known = Kinds.number(value) && !lost;
        p.setColor(known ? WHITE : GREY);
        c.drawCircle(cx, cy, r, p);
        p.setColor(known ? RED : 0xFF26323F);
        c.drawCircle(cx, cy, r * 0.96f, p);
        p.setColor(known ? WHITE : 0xFF26323F);
        c.drawCircle(cx, cy, r * 0.74f, p);
        String s = known ? value : "?";
        p.setTypeface(head);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(r * (s.length() > 2 ? 0.80f : 1.06f));
        p.setColor(known ? 0xFF111111 : WHITE);
        Paint.FontMetrics m = p.getFontMetrics();
        c.drawText(s, cx, cy - (m.ascent + m.descent) / 2 - r * 0.02f, p);
    }

    private void icon(String kind, int[] pixels, float cx, float cy, float r) {
        if (Kinds.number(kind)) {
            sign(kind, cx, cy, r, false);
            return;
        }
        p.setStyle(Paint.Style.FILL);
        if (Kinds.camera(kind)) {
            // A camera on its arm, seen from the side.
            p.setColor(WHITE);
            c.drawCircle(cx, cy, r, p);
            p.setColor(0xFF1F2226);
            c.save();
            c.rotate(24, cx, cy);
            c.drawRoundRect(cx - r * 0.62f, cy - r * 0.42f, cx + r * 0.48f, cy + r * 0.12f, r * 0.12f, r * 0.12f, p);
            c.drawRect(cx + r * 0.52f, cy - r * 0.32f, cx + r * 0.70f, cy + r * 0.02f, p);
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.16f);
            c.drawLine(cx - r * 0.10f, cy + r * 0.10f, cx - r * 0.42f, cy + r * 0.50f, p);
            c.drawLine(cx - r * 0.42f, cy + r * 0.50f, cx - r * 0.66f, cy + r * 0.50f, p);
            p.setStyle(Paint.Style.FILL);
            if ("redlight".equals(kind)) trafficLight(cx + r * 0.62f, cy - r * 0.42f, r);
            if ("ai".equals(kind)) aiMark(cx + r * 0.56f, cy - r * 0.56f, r);
            if ("speedcam".equals(kind)) {
                p.setColor(RED);
                c.drawCircle(cx + r * 0.58f, cy - r * 0.50f, r * 0.42f, p);
                p.setColor(WHITE);
                c.drawCircle(cx + r * 0.58f, cy - r * 0.50f, r * 0.30f, p);
            }
            return;
        }
        if (pixels != null && pixels.length == Kinds.PIC * Kinds.PIC) {
            picture(pixels, cx, cy, r * 1.1f);
            return;
        }
        Path tri = new Path();
        tri.moveTo(cx, cy - r);
        tri.lineTo(cx + r * 1.05f, cy + r * 0.82f);
        tri.lineTo(cx - r * 1.05f, cy + r * 0.82f);
        tri.close();
        p.setColor(0xFFF4B942);
        c.drawPath(tri, p);
        p.setColor(0xFF1F2226);
        c.drawRoundRect(new RectF(cx - r * 0.11f, cy - r * 0.42f, cx + r * 0.11f, cy + r * 0.26f), r * 0.1f, r * 0.1f, p);
        c.drawCircle(cx, cy + r * 0.52f, r * 0.14f, p);
    }

    /** A blue "AI" tag over the corner of the camera, edged like the traffic light. */
    private void aiMark(float cx, float cy, float r) {
        float w = r * 0.52f;
        float h = r * 0.36f;
        float e = r * 0.08f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(WHITE);
        c.drawRoundRect(cx - w - e, cy - h - e, cx + w + e, cy + h + e, h + e, h + e, p);
        p.setColor(0xFF1F6FE0);
        c.drawRoundRect(cx - w, cy - h, cx + w, cy + h, h, h, p);
        p.setColor(WHITE);
        p.setTypeface(head);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * 1.45f);
        Paint.FontMetrics m = p.getFontMetrics();
        c.drawText("AI", cx, cy - (m.ascent + m.descent) / 2, p);
    }

    /** Over the corner of the camera, with a light edge so it stands out on any background. */
    private void trafficLight(float cx, float cy, float r) {
        float w = r * 0.30f;
        float t = r * 0.64f;
        p.setColor(WHITE);
        c.drawRoundRect(cx - w - r * 0.08f, cy - t - r * 0.08f, cx + w + r * 0.08f, cy + t + r * 0.08f, w, w, p);
        p.setColor(0xFF1F2226);
        c.drawRoundRect(cx - w, cy - t, cx + w, cy + t, w * 0.7f, w * 0.7f, p);
        int[] lights = {0xFFFF3B30, 0xFFF4B942, 0xFF34C759};
        for (int i = 0; i < 3; i++) {
            p.setColor(lights[i]);
            c.drawCircle(cx, cy + (i - 1) * r * 0.40f, r * 0.17f, p);
        }
    }
}
