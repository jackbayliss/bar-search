package dev.barsearch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * Full-screen "circle to search" surface: shows the frozen screenshot, lets the user
 * circle / scribble / tap, and reports the chosen area in screenshot pixels.
 *
 * Everything here is hardware-drawable (no blur filters), and strokes use every
 * historical touch sample joined with quadratic curves, so drawing stays smooth at
 * the panel's full refresh rate.
 */
public class CircleView extends View {

    public interface Listener {
        void onSelected(Rect area);

        void onCancelled();
    }

    private static final int[] GOOGLE_COLOURS = {
            0xFF4285F4, 0xFFEA4335, 0xFFFBBC05, 0xFF34A853, 0xFF4285F4,
    };

    private final Bitmap shot;
    private final Listener listener;
    private final float density;

    private final Path stroke = new Path();
    private final RectF strokeBounds = new RectF();
    private final Rect screen = new Rect();

    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint coreStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint();
    private final Paint brackets = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint close = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Matrix spinMatrix = new Matrix();
    private final ValueAnimator spin = ValueAnimator.ofFloat(0f, 360f);

    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean drawing;

    /** Set once the finger lifts; drawn bright with brackets while the rest dims. */
    private RectF selection;
    private float settle;

    public CircleView(Context context, Bitmap shot, Listener listener) {
        super(context);

        this.shot = shot;
        this.listener = listener;
        this.density = context.getResources().getDisplayMetrics().density;

        coreStroke.setColor(Color.WHITE);
        coreStroke.setStyle(Paint.Style.STROKE);
        coreStroke.setStrokeCap(Paint.Cap.ROUND);
        coreStroke.setStrokeJoin(Paint.Join.ROUND);
        coreStroke.setStrokeWidth(dp(6));

        innerGlow.set(coreStroke);
        innerGlow.setStrokeWidth(dp(14));
        innerGlow.setAlpha(80);

        outerGlow.set(coreStroke);
        outerGlow.setStrokeWidth(dp(26));
        outerGlow.setAlpha(34);

        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(dp(5));

        dim.setColor(Color.BLACK);

        brackets.set(coreStroke);
        brackets.setStrokeWidth(dp(4));

        hint.setColor(Color.WHITE);
        hint.setTextAlign(Paint.Align.CENTER);
        hint.setTextSize(dp(17));
        hint.setShadowLayer(dp(4), 0, 0, 0xAA000000);

        close.setColor(Color.WHITE);
        close.setStrokeWidth(dp(2.5f));
        close.setStrokeCap(Paint.Cap.ROUND);

        setFocusable(true);
        setFocusableInTouchMode(true);

        spin.setDuration(2600);
        spin.setRepeatCount(ValueAnimator.INFINITE);
        spin.setInterpolator(new LinearInterpolator());
        spin.addUpdateListener(animation -> postInvalidateOnAnimation());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestFocus();
        spin.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        spin.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        screen.set(0, 0, width, height);
        border.setShader(new SweepGradient(width / 2f, height / 2f, GOOGLE_COLOURS, null));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawBitmap(shot, null, screen, bitmapPaint);

        if (selection == null) {
            dim.setAlpha(60);
            canvas.drawRect(screen, dim);
        } else {
            dim.setAlpha((int) (60 + 70 * settle));
            canvas.save();
            canvas.clipOutRect(selection);
            canvas.drawRect(screen, dim);
            canvas.restore();
            drawBrackets(canvas, selection, settle);
        }

        drawBorder(canvas);

        if (selection == null && ! drawing) {
            canvas.drawText("Circle or tap anything to search", getWidth() / 2f, dp(110), hint);
            drawClose(canvas);
        }

        int fade = selection == null ? 255 : (int) (255 * (1f - settle));

        if (fade > 0 && ! stroke.isEmpty()) {
            outerGlow.setAlpha(34 * fade / 255);
            innerGlow.setAlpha(80 * fade / 255);
            coreStroke.setAlpha(fade);

            canvas.drawPath(stroke, outerGlow);
            canvas.drawPath(stroke, innerGlow);
            canvas.drawPath(stroke, coreStroke);
        }
    }

    private void drawBorder(Canvas canvas) {
        spinMatrix.setRotate((Float) spin.getAnimatedValue(), getWidth() / 2f, getHeight() / 2f);
        border.getShader().setLocalMatrix(spinMatrix);

        float inset = dp(2.5f);
        canvas.drawRoundRect(inset, inset, getWidth() - inset, getHeight() - inset, dp(38), dp(38), border);
    }

    private void drawBrackets(Canvas canvas, RectF area, float progress) {
        float arm = Math.min(dp(26), Math.min(area.width(), area.height()) / 3f);
        float radius = Math.min(dp(14), arm);

        brackets.setAlpha((int) (255 * progress));

        Path corners = new Path();

        corners.moveTo(area.left, area.top + arm);
        corners.lineTo(area.left, area.top + radius);
        corners.quadTo(area.left, area.top, area.left + radius, area.top);
        corners.lineTo(area.left + arm, area.top);

        corners.moveTo(area.right - arm, area.top);
        corners.lineTo(area.right - radius, area.top);
        corners.quadTo(area.right, area.top, area.right, area.top + radius);
        corners.lineTo(area.right, area.top + arm);

        corners.moveTo(area.right, area.bottom - arm);
        corners.lineTo(area.right, area.bottom - radius);
        corners.quadTo(area.right, area.bottom, area.right - radius, area.bottom);
        corners.lineTo(area.right - arm, area.bottom);

        corners.moveTo(area.left + arm, area.bottom);
        corners.lineTo(area.left + radius, area.bottom);
        corners.quadTo(area.left, area.bottom, area.left, area.bottom - radius);
        corners.lineTo(area.left, area.bottom - arm);

        canvas.drawPath(corners, brackets);
    }

    private void drawClose(Canvas canvas) {
        float cx = dp(36);
        float cy = dp(72);
        float arm = dp(9);

        canvas.drawLine(cx - arm, cy - arm, cx + arm, cy + arm, close);
        canvas.drawLine(cx - arm, cy + arm, cx + arm, cy - arm, close);
    }

    // ------------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (selection != null) {
            return true;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(event.getX() - dp(36), event.getY() - dp(72)) < dp(28)) {
                    listener.onCancelled();
                    return true;
                }

                downX = lastX = event.getX();
                downY = lastY = event.getY();
                drawing = true;
                stroke.reset();
                stroke.moveTo(downX, downY);
                postInvalidateOnAnimation();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (! drawing) {
                    return true;
                }

                for (int i = 0; i < event.getHistorySize(); i++) {
                    addPoint(event.getHistoricalX(i), event.getHistoricalY(i));
                }

                addPoint(event.getX(), event.getY());
                postInvalidateOnAnimation();
                return true;

            case MotionEvent.ACTION_UP:
                if (! drawing) {
                    return true;
                }

                drawing = false;
                stroke.lineTo(event.getX(), event.getY());
                stroke.computeBounds(strokeBounds, true);

                settleOn(isTap() ? around(downX, downY, dp(130)) : padded(strokeBounds, dp(14)));
                return true;

            case MotionEvent.ACTION_CANCEL:
                drawing = false;
                stroke.reset();
                postInvalidateOnAnimation();
                return true;

            default:
                return true;
        }
    }

    /** Midpoint quadratic smoothing: each sample becomes a control point, curves meet halfway. */
    private void addPoint(float x, float y) {
        if (Math.hypot(x - lastX, y - lastY) < dp(1)) {
            return;
        }

        stroke.quadTo(lastX, lastY, (x + lastX) / 2f, (y + lastY) / 2f);
        lastX = x;
        lastY = y;
    }

    private void settleOn(RectF area) {
        area.intersect(0, 0, getWidth(), getHeight());
        selection = area;

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(240);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            settle = (Float) animation.getAnimatedValue();
            postInvalidateOnAnimation();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                listener.onSelected(toShotPixels(area));
            }
        });
        animator.start();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                listener.onCancelled();
            }
            return true;
        }

        return super.dispatchKeyEvent(event);
    }

    // ------------------------------------------------------------------ geometry

    private boolean isTap() {
        return strokeBounds.width() < dp(24) && strokeBounds.height() < dp(24);
    }

    private RectF around(float x, float y, float half) {
        return new RectF(x - half, y - half, x + half, y + half);
    }

    private RectF padded(RectF area, float padding) {
        RectF result = new RectF(area);
        result.inset(-padding, -padding);
        return result;
    }

    /** Converts view coordinates to a clamped rectangle in screenshot pixels. */
    private Rect toShotPixels(RectF area) {
        float scaleX = shot.getWidth() / (float) getWidth();
        float scaleY = shot.getHeight() / (float) getHeight();

        Rect rect = new Rect(
                Math.round(area.left * scaleX),
                Math.round(area.top * scaleY),
                Math.round(area.right * scaleX),
                Math.round(area.bottom * scaleY));

        rect.intersect(0, 0, shot.getWidth(), shot.getHeight());

        return rect;
    }

    private float dp(float value) {
        return value * density;
    }
}
