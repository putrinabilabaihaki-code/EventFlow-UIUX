package com.eventflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

final class StaffingRing extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF circle = new RectF();
    private final int percent;
    private final int accent, track, foreground;

    StaffingRing(Context context, int done, int total, int accent, int track, int foreground) {
        super(context);
        percent = total <= 0 ? 0 : Math.min(100, Math.max(0, Math.round(100f * done / total)));
        this.accent = accent;
        this.track = track;
        this.foreground = foreground;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        float radius = size * .42f;
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        circle.set(x - radius, y - radius, x + radius, y + radius);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(size * .085f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(track);
        canvas.drawOval(circle, paint);
        paint.setColor(accent);
        if (percent > 0) canvas.drawArc(circle, -90, percent * 3.6f, false, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(foreground);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(size * .24f);
        canvas.drawText(percent + "%", x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }
}
