package com.example.dronecontroller;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class JoystickView extends View {
    private Paint circlePaint;
    private Paint knobPaint;
    private float centerX, centerY;
    private float knobX, knobY;
    private float radius;
    private float knobRadius;
    private OnJoystickMoveListener listener;

    public interface OnJoystickMoveListener {
        void onJoystickMove(float percentX, float percentY);
    }

    public JoystickView(Context context) {
        super(context);
        init();
    }

    public JoystickView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        circlePaint = new Paint();
        circlePaint.setColor(Color.GRAY);
        circlePaint.setStyle(Paint.Style.FILL_AND_STROKE);
        circlePaint.setAlpha(150);

        knobPaint = new Paint();
        knobPaint.setColor(Color.WHITE);
        knobPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        centerX = w / 2f;
        centerY = h / 2f;
        radius = Math.min(w, h) / 2f * 0.8f;
        knobRadius = radius * 0.25f;
        knobX = centerX;
        knobY = centerY;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // Draw outer circle
        canvas.drawCircle(centerX, centerY, radius, circlePaint);

        // Draw center cross
        Paint crossPaint = new Paint();
        crossPaint.setColor(Color.DKGRAY);
        crossPaint.setStrokeWidth(2);
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, crossPaint);
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, crossPaint);

        // Draw knob
        canvas.drawCircle(knobX, knobY, knobRadius, knobPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                float x = event.getX();
                float y = event.getY();

                float dx = x - centerX;
                float dy = y - centerY;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);

                if (distance <= radius) {
                    knobX = x;
                    knobY = y;
                } else {
                    float ratio = radius / distance;
                    knobX = centerX + dx * ratio;
                    knobY = centerY + dy * ratio;
                }

                if (listener != null) {
                    float percentX = (knobX - centerX) / radius;
                    float percentY = (knobY - centerY) / radius;
                    listener.onJoystickMove(percentX, -percentY); // Invert Y for standard controls
                }

                invalidate();
                break;

            case MotionEvent.ACTION_UP:
                knobX = centerX;
                knobY = centerY;
                if (listener != null) {
                    listener.onJoystickMove(0, 0);
                }
                invalidate();
                break;
        }
        return true;
    }

    public void setOnJoystickMoveListener(OnJoystickMoveListener listener) {
        this.listener = listener;
    }
}