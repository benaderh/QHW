package com.benaderh.qhw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Bouton rond de confirmation de rotation : un telephone vertical ou horizontal et une fleche. */
final class RotateButton extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private boolean toLandscape;

    RotateButton(Context context) {
        super(context);
        fill.setColor(0xCC2C6E5B);
        fill.setStyle(Paint.Style.FILL);
        line.setColor(0xFFFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription("Rotation de l'ecran");
    }

    /** true : le bouton propose de passer en paysage, false : en portrait. */
    void setTarget(boolean landscape) {
        toLandscape = landscape;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f;
        canvas.drawCircle(cx, cy, r, fill);

        float stroke = r * 0.09f;
        line.setStrokeWidth(stroke);
        RectF oval = new RectF(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f);
        canvas.drawArc(oval, -60, 250, false, line);
        // pointe de fleche au bout de l'arc (a -60 degres)
        double a = Math.toRadians(-60);
        float ex = cx + (float) (r * 0.72f * Math.cos(a));
        float ey = cy + (float) (r * 0.72f * Math.sin(a));
        float s = r * 0.26f;
        arrow.reset();
        arrow.moveTo(ex + s * 0.9f, ey - s * 0.2f);
        arrow.lineTo(ex - s * 0.1f, ey - s * 0.3f);
        arrow.lineTo(ex + s * 0.5f, ey + s * 0.8f);
        arrow.close();
        line.setStyle(Paint.Style.FILL);
        canvas.drawPath(arrow, line);
        line.setStyle(Paint.Style.STROKE);

        // le telephone, dans l'orientation proposee
        float pw = toLandscape ? r * 0.62f : r * 0.36f;
        float ph = toLandscape ? r * 0.36f : r * 0.62f;
        canvas.drawRoundRect(new RectF(cx - pw, cy - ph, cx + pw, cy + ph),
                r * 0.08f, r * 0.08f, line);
    }
}
