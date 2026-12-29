package app.singroom.mic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.widget.Button;

public final class MicButton extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF capsule = new RectF(-15, -36, 15, 9);
    private final RectF arc = new RectF(-26, -32, 26, 20);
    private final float[] history = new float[65];
    private final float[] wave = new float[65];
    private boolean active;

    public MicButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClickable(true);
        setFocusable(true);
        setActive(false);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < wave.length; i++) {
            wave[i] = (float) Math.abs(Math.sin(i * .53) * Math.cos(i * .19));
        }
    }

    @Override public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    void setActive(boolean active) {
        this.active = active;
        setContentDescription(active ? "Stop microphone" : "Start microphone");
        java.util.Arrays.fill(history, 0);
        invalidate();
    }

    void update(float level) {
        System.arraycopy(history, 1, history, 0, history.length - 1);
        history[history.length - 1] = Math.min(1f, (float) Math.sqrt(level * 3));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        float scale = Math.min(getWidth() / 332f, getHeight() / 192f);
        canvas.scale(scale, scale);
        int color = active ? 0xFFFF988F : 0xFF81F5C5;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.8f);
        paint.setColor(active ? color : 0xFF63667F);
        for (int i = 0; i < wave.length; i++) {
            float x = (i - 32) * 5f;
            if (Math.abs(x) < 96) continue;
            float height = 1 + 32 * (active ? history[i] : wave[i] * .7f);
            canvas.drawLine(x, -height, x, height, paint);
        }
        paint.setStrokeWidth(1);
        paint.setColor((color & 0xFFFFFF) | 0x30200000);
        canvas.drawCircle(0, 0, 92, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(0, 0, 83, paint);
        paint.setColor(color);
        canvas.drawCircle(0, 0, isPressed() ? 68 : 72, paint);
        paint.setColor(0xFF101118);
        if (active) {
            canvas.drawRoundRect(-22, -22, 22, 22, 6, 6, paint);
        } else {
            canvas.drawRoundRect(capsule, 15, 15, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(5);
            canvas.drawArc(arc, 0, 180, false, paint);
            canvas.drawLine(0, 20, 0, 33, paint);
            canvas.drawLine(-10, 33, 10, 33, paint);
        }
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }
}
