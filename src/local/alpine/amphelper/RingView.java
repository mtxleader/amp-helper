package local.alpine.amphelper;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** The round status dial: a sweep while busy, a countdown, sound bars when connected. */
class RingView extends View {
    static final int TEAL = 0xFF3DDBB4, AMBER = 0xFFFFB454, RED = 0xFFFF7B72, TRACK = 0xFF222B36, TEXT = 0xFFF0F4F8;
    int phase;
    boolean searching;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF box = new RectF();
    final float d;

    RingView(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; }

    int color() { return searching || phase == LinkService.WAITING || phase == LinkService.CONNECTING ? AMBER : phase == LinkService.PROBLEM ? RED : TEAL; }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 14 * d;
        long now = SystemClock.elapsedRealtime();
        box.set(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(10 * d);
        p.setColor(TRACK); c.drawCircle(cx, cy, r, p);
        p.setColor(color());
        boolean spin = searching || phase == LinkService.CONNECTING;
        long left = Math.max(0, LinkService.connectAt - now);
        if (spin) c.drawArc(box, now % 1200 * 0.3f, 80, false, p);
        else if (phase == LinkService.WAITING) c.drawArc(box, -90, 360f * left / (LinkService.DELAY_S * 1000f), false, p);
        else if (phase != LinkService.IDLE) c.drawCircle(cx, cy, r, p);

        if (!spin && phase == LinkService.WAITING) {
            p.setStyle(Paint.Style.FILL); p.setColor(TEXT); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(84 * d);
            p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            c.drawText(String.valueOf((left + 999) / 1000), cx, cy - (p.ascent() + p.descent()) / 2, p);
        } else if (!spin && phase == LinkService.PROBLEM) {
            p.setStrokeWidth(9 * d);
            c.drawLine(cx, cy - 38 * d, cx, cy + 10 * d, p); c.drawPoint(cx, cy + 36 * d, p);
        } else {
            float[] bars = {14, 32, 48, 32, 14};
            p.setStrokeWidth(9 * d);
            for (int i = 0; i < 5; i++) {
                float h = bars[i] * d;
                if (!spin && phase == LinkService.CONNECTED) h *= 0.7f + 0.3f * (float) Math.sin(now / 260.0 + i * 1.3);
                c.drawLine(cx + (i - 2) * 22 * d, cy - h, cx + (i - 2) * 22 * d, cy + h, p);
            }
        }
        if (spin || phase == LinkService.WAITING || phase == LinkService.CONNECTED) postInvalidateOnAnimation();
    }
}
