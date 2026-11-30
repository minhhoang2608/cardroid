package vn.cardroid.slottest;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Draws the whole slot on the car's dashboard. Sizes are fractions of the height, so it fits any car; long
 * words shrink to the space left. Kinds: a number = limit sign, "camera", "ai", other = unknown warning.
 */
final class SlotArt {
    private static final int CARD = 0xFF1F2226;
    private static final int CARD_OVER = 0xFF8E161C;
    private static final int RED = 0xFFD8232A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int SOFT = 0xFFC3CED9;
    private static final int SOFT_OVER = 0xFFFFD9D6;
    private static final int OFF = 0xFF454A51;
    private static final int OFF_OVER = 0xFF6B1015;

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
        float d = Math.min(h - 2 * pad, width * 0.32f);
        sign(a.limit, pad + d / 2, h / 2, d / 2, a.lost);
        float x = pad + d + h * 0.15f;
        float w = width - x - pad;
        int soft = a.over ? SOFT_OVER : SOFT;
        if (a.lost) {
            text(words, a.title, x, h * 0.47f, h * 0.19f, w, WHITE);
            text(words, a.body, x, h * 0.70f, h * 0.135f, w, soft);
            return bitmap;
        }
        if (a.mainKind.isEmpty()) {
            text(words, a.over ? "Giảm tốc độ" : "Phía trước", x, h * 0.36f, h * 0.15f, w, soft);
            text(head, a.over ? "Quá " + a.limit : "Chưa có", x, h * 0.74f, h * 0.36f, w, WHITE);
            return bitmap;
        }
        float icon = h * 0.115f;
        icon(a.mainKind, x + icon, h * 0.22f, icon);
        text(words, a.over ? "Giảm tốc độ" : name(a.mainKind), x + icon * 2 + h * 0.06f, h * 0.275f,
                h * 0.145f, w - icon * 2 - h * 0.06f, soft);
        boolean known = !"chưa rõ".equals(a.mainDistance) && !"?".equals(a.mainDistance);
        text(head, known ? a.mainDistance : "Chưa rõ", x, h * 0.66f, h * 0.37f, w, WHITE);
        float y = h * 0.83f;
        float left = w;
        if (!a.nextKind.isEmpty()) {
            float small = h * 0.085f;
            p.setTypeface(words);
            p.setTextSize(h * 0.125f);
            String at = "chưa rõ".equals(a.nextDistance) ? "?" : a.nextDistance;
            float tw = p.measureText(at);
            float start = x + w - tw - small * 2 - h * 0.035f;
            icon(a.nextKind, start + small, y, small);
            text(words, at, start + small * 2 + h * 0.035f, y + h * 0.045f, h * 0.125f, tw + 2, soft);
            left = start - x - h * 0.08f;
        }
        if (a.bar && a.mainMetres >= 0 && a.mainMetres <= 500) {
            bar(a.mainMetres, x, y, left, a.over);
        } else if (a.nextKind.isEmpty()) {
            text(words, a.over ? "Giới hạn " + a.limit : "Sau đó: chưa có", x, y + h * 0.045f, h * 0.125f, w, soft);
        } else {
            text(words, "Sau đó", x, y + h * 0.045f, h * 0.125f, left, soft);
        }
        return bitmap;
    }

    private static String name(String kind) {
        if ("camera".equals(kind)) return "Camera";
        if ("ai".equals(kind)) return "Camera AI";
        return number(kind) ? "Giới hạn mới" : "Cảnh báo";
    }

    private static boolean number(String s) {
        return !s.isEmpty() && Character.isDigit(s.charAt(0));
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
        boolean known = number(value) && !lost;
        p.setColor(known ? WHITE : 0xFF6B7885);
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

    private void icon(String kind, float cx, float cy, float r) {
        if (number(kind)) {
            sign(kind, cx, cy, r, false);
            return;
        }
        p.setStyle(Paint.Style.FILL);
        if ("camera".equals(kind) || "ai".equals(kind)) {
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

    private void bar(int metres, float x, float y, float w, boolean over) {
        int filled = Math.max(1, Math.min(5, 5 - metres / 100));
        int on = over ? WHITE : filled >= 4 ? 0xFFFF5A52 : filled == 3 ? 0xFFF4B942 : 0xFF4FC27A;
        float gap = h * 0.035f;
        float one = (w - 4 * gap) / 5;
        float t = h * 0.045f;
        for (int i = 0; i < 5; i++) {
            p.setColor(i < filled ? on : over ? OFF_OVER : OFF);
            float l = x + i * (one + gap);
            c.drawRoundRect(l, y - t, l + one, y + t, t * 0.7f, t * 0.7f, p);
        }
    }
}
