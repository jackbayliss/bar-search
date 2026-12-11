package dev.barsearch;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Circle to Search for phones without it.
 *
 * An invisible strip sits over the middle of the bottom edge (where the gesture bar lives):
 *
 * - Hold still on it: haptic tick, the screen freezes under a CircleView; circle / scribble /
 *   tap something and just that area is opened in Google Lens.
 * - Swipe: ignored here; the system gesture navigation reads the same touches through its
 *   own input monitor, so home / back / recents keep working.
 * - Quick tap: replayed underneath with the strip made untouchable for a moment, so apps
 *   with controls at the very bottom still get their taps.
 */
public class BarHoldService extends AccessibilityService {

    static final String TAG = "BarSearch";

    private static final long HOLD_MS = 450;
    private static final float STRIP_HEIGHT_DP = 18f;
    private static final float STRIP_WIDTH_FRACTION = 0.6f;

    private static final ComponentName LENS = new ComponentName(
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.search.lens.LensShareEntryPointActivity");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private WindowManager windowManager;
    private WindowManager.LayoutParams stripParams;
    private View strip;
    private CircleView circle;

    private float downX;
    private float downY;
    private long downAt;
    private boolean moved;
    private boolean held;

    private final Runnable onHold = () -> {
        held = true;
        strip.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        captureScreen();
    };

    @Override
    protected void onServiceConnected() {
        windowManager = getSystemService(WindowManager.class);

        strip = new View(this);
        strip.setOnTouchListener((view, event) -> handleStripTouch(event));

        stripParams = overlayParams(stripWidth(), dp(STRIP_HEIGHT_DP), false);
        stripParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        stripParams.setTitle("BarSearchStrip");

        windowManager.addView(strip, stripParams);

        Log.i(TAG, "strip attached");
    }

    // ------------------------------------------------------------------ strip

    private boolean handleStripTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                downAt = SystemClock.uptimeMillis();
                moved = false;
                held = false;
                handler.postDelayed(onHold, HOLD_MS);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(event.getRawX() - downX, event.getRawY() - downY) > touchSlop()) {
                    moved = true;
                    handler.removeCallbacks(onHold);
                }
                return true;

            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(onHold);

                if (! held && ! moved && SystemClock.uptimeMillis() - downAt < HOLD_MS) {
                    replayTap(downX, downY);
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(onHold);
                return true;

            default:
                return true;
        }
    }

    private void replayTap(float x, float y) {
        setStripTouchable(false);

        Path path = new Path();
        path.moveTo(x, y);

        GestureDescription tap = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 40))
                .build();

        boolean dispatched = dispatchGesture(tap, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gesture) {
                setStripTouchable(true);
            }

            @Override
            public void onCancelled(GestureDescription gesture) {
                setStripTouchable(true);
            }
        }, handler);

        if (! dispatched) {
            setStripTouchable(true);
        }
    }

    private void setStripTouchable(boolean touchable) {
        if (touchable) {
            stripParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            stripParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }

        windowManager.updateViewLayout(strip, stripParams);
    }

    // ------------------------------------------------------------------ circle

    private void captureScreen() {
        if (circle != null) {
            return;
        }

        takeScreenshot(Display.DEFAULT_DISPLAY, worker, new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult result) {
                try (HardwareBuffer buffer = result.getHardwareBuffer()) {
                    Bitmap shot = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace())
                            .copy(Bitmap.Config.ARGB_8888, false);

                    handler.post(() -> showCircle(shot));
                }
            }

            @Override
            public void onFailure(int errorCode) {
                Log.w(TAG, "screenshot failed: " + errorCode);
            }
        });
    }

    private void showCircle(Bitmap shot) {
        circle = new CircleView(this, shot, new CircleView.Listener() {
            @Override
            public void onSelected(Rect area) {
                circle.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                search(shot, area);
            }

            @Override
            public void onCancelled() {
                dismissCircle();
            }
        });

        WindowManager.LayoutParams params = overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                true);
        params.setTitle("BarSearchCircle");

        windowManager.addView(circle, params);
    }

    private void dismissCircle() {
        if (circle != null) {
            windowManager.removeView(circle);
            circle = null;
        }
    }

    private void search(Bitmap shot, Rect area) {
        worker.execute(() -> {
            Bitmap crop = Bitmap.createBitmap(shot, area.left, area.top, area.width(), area.height());

            try (FileOutputStream out = new FileOutputStream(ShotProvider.file(this))) {
                crop.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                Log.w(TAG, "saving selection failed", e);
                handler.post(this::dismissCircle);
                return;
            }

            // Launch while the circle window is still up (it counts as our visible window
            // for background-activity-start rules), then take it down behind Lens.
            handler.post(() -> {
                openInLens();
                handler.postDelayed(this::dismissCircle, 350);
            });
        });
    }

    private void openInLens() {
        Intent intent = new Intent(Intent.ACTION_SEND)
                .setComponent(LENS)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, ShotProvider.URI)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);

        intent.setClipData(ClipData.newRawUri("selection", ShotProvider.URI));

        try {
            startActivity(intent);
            Log.i(TAG, "opened Lens");
        } catch (Exception e) {
            Log.w(TAG, "Lens launch failed", e);
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);

        dismissCircle();

        if (strip != null) {
            stripParams.width = stripWidth();
            windowManager.updateViewLayout(strip, stripParams);
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        dismissCircle();

        if (strip != null) {
            windowManager.removeView(strip);
        }

        worker.shutdown();

        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        //
    }

    @Override
    public void onInterrupt() {
        //
    }

    // ------------------------------------------------------------------ helpers

    private WindowManager.LayoutParams overlayParams(int width, int height, boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        if (! focusable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);

        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        params.setFitInsetsTypes(0);

        return params;
    }

    private int stripWidth() {
        return (int) (windowManager.getCurrentWindowMetrics().getBounds().width() * STRIP_WIDTH_FRACTION);
    }

    private int touchSlop() {
        return ViewConfiguration.get(this).getScaledTouchSlop();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
