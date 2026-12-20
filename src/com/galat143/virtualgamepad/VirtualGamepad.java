package com.galat143.virtualgamepad;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.HashMap;
import java.util.Map;

/**
 * VirtualGamepad — a small, dependency-free on-screen gamepad for Android.
 *
 * Original code by GALAT143. All artwork is drawn programmatically
 * (circles, a cross-shaped D-pad and text labels); no image assets and
 * no third-party code are included, so this file can be shared freely
 * under the license in this repository.
 *
 * Layout is sized from the screen HEIGHT so the pad keeps the same
 * proportions on any landscape phone:
 *   nominal button = 0.18 * H * scale
 *   D-pad          = 0.36 * H * scale   (exactly 2x the nominal button)
 *   visible button = 0.8  * nominal, diamond offset = 0.6 * nominal
 * so the A/B/X/Y diamond extent (2 * nominal) matches the D-pad size
 * and both sides look balanced.
 *
 * Touching a control dispatches real Android KeyEvents to the host
 * Activity, so the game only needs normal keyboard handling.
 */
public final class VirtualGamepad {

    /** Tunable settings. Defaults match a typical RPG layout. */
    public static final class Config {
        public float scale = 1.2f;          // 120%
        public float opacity = 0.8f;        // 80%
        public int color = 0xFFD32F2F;      // accent (ring / labels)
        public int fillColor = 0xFF20242B;  // button fill
        // Key mapping (Android KeyEvent codes)
        public int keyA = KeyEvent.KEYCODE_Z;          // confirm / action
        public int keyB = KeyEvent.KEYCODE_X;          // cancel / menu
        public int keyX = KeyEvent.KEYCODE_SHIFT_LEFT; // run
        public int keyY = KeyEvent.KEYCODE_C;          // special
        // Hold-to-repeat for A and the D-pad (dialogue fast-advance,
        // menu scrolling). B/X/Y do not repeat: B could toggle a menu,
        // X is a held state, Y is a one-shot action in most games.
        public boolean repeatEnabled = true;
        public long repeatDelayMs = 400;
        public long repeatIntervalMs = 100;
        public boolean showEyeToggle = true;
    }

    private final Activity activity;
    private final Config config;
    private final PadView view;
    private boolean attached;

    private VirtualGamepad(Activity activity, Config config) {
        this.activity = activity;
        this.config = config;
        this.view = new PadView(activity, config, this);
    }

    /** Attach with default settings. Call after the game view exists. */
    public static VirtualGamepad attach(Activity activity) {
        return attach(activity, new Config());
    }

    /** Attach with custom settings. */
    public static VirtualGamepad attach(Activity activity, Config config) {
        VirtualGamepad pad = new VirtualGamepad(activity, config);
        View decor = activity.getWindow().getDecorView();
        ((ViewGroup) decor).addView(pad.view,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        pad.attached = true;
        return pad;
    }

    public void show() { view.setPadVisible(true); }
    public void hide() { view.setPadVisible(false); }
    public boolean isShown() { return view.padVisible; }

    /** Remove the overlay and release any held keys. */
    public void detach() {
        view.releaseAll();
        if (attached && view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
        attached = false;
    }

    void sendKey(int action, int code, int repeatCount, long downTime) {
        activity.dispatchKeyEvent(new KeyEvent(
                downTime, SystemClock.uptimeMillis(), action, code, repeatCount));
    }

    // ------------------------------------------------------------------

    private static final class PadView extends View {
        private final Config cfg;
        private final VirtualGamepad owner;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Handler handler = new Handler(Looper.getMainLooper());
        /** pointerId -> keyCode currently held by that pointer (0 = eye). */
        private final Map<Integer, Integer> pointers = new HashMap<>();
        private final Map<Integer, Runnable> repeaters = new HashMap<>();
        boolean padVisible = true;
        private int dpadKey = 0;

        // Geometry, recomputed on size change.
        private float btn, btnVis, off, dpad, eye;
        private float dpadCx, dpadCy, diaCx, diaCy, eyeCx, eyeCy;

        PadView(Activity activity, Config cfg, VirtualGamepad owner) {
            super(activity);
            this.cfg = cfg;
            this.owner = owner;
            setBackground(null);
            setHapticFeedbackEnabled(false);
            setSoundEffectsEnabled(false);
        }

        void setPadVisible(boolean visible) {
            padVisible = visible;
            if (!visible) releaseAll();
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            btn = h * 0.18f * cfg.scale;
            dpad = h * 0.36f * cfg.scale;
            btnVis = btn * 0.8f;
            off = btn * 0.6f;
            eye = h * 0.06f * cfg.scale;
            float safeX = h * 0.032f, safeY = h * 0.024f;
            dpadCx = clamp(dpad / 2f, safeX + dpad / 2f, w - safeX - dpad / 2f);
            dpadCy = clamp(h - dpad / 2f, safeY + dpad / 2f, h - safeY - dpad / 2f);
            diaCx = clamp(w - btn, safeX + btn, w - safeX - btn);
            diaCy = clamp(h - btn, safeY + btn, h - safeY - btn);
            eyeCx = clamp(w - eye / 2f, safeX + eye / 2f, w - safeX - eye / 2f);
            eyeCy = clamp(h - eye / 2f, safeY + eye / 2f, h - safeY - eye / 2f);
        }

        private static float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        // ---------------- drawing (original, programmatic) ------------

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (getWidth() == 0) return;
            int alpha = Math.round(255 * cfg.opacity);
            if (padVisible) {
                drawDpad(canvas, alpha);
                drawButton(canvas, diaCx, diaCy - off, "Y", cfg.keyY, alpha);
                drawButton(canvas, diaCx - off, diaCy, "X", cfg.keyX, alpha);
                drawButton(canvas, diaCx + off, diaCy, "B", cfg.keyB, alpha);
                drawButton(canvas, diaCx, diaCy + off, "A", cfg.keyA, alpha);
            }
            if (cfg.showEyeToggle) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(cfg.fillColor);
                paint.setAlpha(alpha / 2);
                canvas.drawCircle(eyeCx, eyeCy, eye / 2f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, eye * 0.06f));
                paint.setColor(cfg.color);
                paint.setAlpha(alpha / 2);
                canvas.drawCircle(eyeCx, eyeCy, eye / 2.6f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(eyeCx, eyeCy, eye / 7f, paint);
            }
        }

        private void drawButton(Canvas canvas, float cx, float cy,
                                String label, int key, int alpha) {
            boolean pressed = pointers.containsValue(key);
            int a = pressed ? Math.round(alpha / 1.5f) : alpha;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(cfg.fillColor);
            paint.setAlpha(a);
            canvas.drawCircle(cx, cy, btnVis / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, btnVis * 0.045f));
            paint.setColor(cfg.color);
            paint.setAlpha(a);
            canvas.drawCircle(cx, cy, btnVis / 2f - paint.getStrokeWidth(), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(btnVis * 0.42f);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, paint);
        }

        private void drawDpad(Canvas canvas, int alpha) {
            float arm = dpad / 3f;          // cross arm thickness
            float half = dpad / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(cfg.fillColor);
            paint.setAlpha(alpha);          // D-pad does not dim on press;
            // only the pressed arm lights up in the accent color.
            canvas.drawRect(dpadCx - arm / 2f, dpadCy - half,
                    dpadCx + arm / 2f, dpadCy + half, paint);
            canvas.drawRect(dpadCx - half, dpadCy - arm / 2f,
                    dpadCx + half, dpadCy + arm / 2f, paint);
            paint.setColor(cfg.color);
            if (dpadKey == KeyEvent.KEYCODE_DPAD_UP)
                canvas.drawRect(dpadCx - arm / 2f, dpadCy - half,
                        dpadCx + arm / 2f, dpadCy - arm / 2f, paint);
            else if (dpadKey == KeyEvent.KEYCODE_DPAD_DOWN)
                canvas.drawRect(dpadCx - arm / 2f, dpadCy + arm / 2f,
                        dpadCx + arm / 2f, dpadCy + half, paint);
            else if (dpadKey == KeyEvent.KEYCODE_DPAD_LEFT)
                canvas.drawRect(dpadCx - half, dpadCy - arm / 2f,
                        dpadCx - arm / 2f, dpadCy + arm / 2f, paint);
            else if (dpadKey == KeyEvent.KEYCODE_DPAD_RIGHT)
                canvas.drawRect(dpadCx + arm / 2f, dpadCy - arm / 2f,
                        dpadCx + half, dpadCy + arm / 2f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, dpad * 0.02f));
            canvas.drawRect(dpadCx - arm / 2f, dpadCy - half,
                    dpadCx + arm / 2f, dpadCy + half, paint);
            canvas.drawRect(dpadCx - half, dpadCy - arm / 2f,
                    dpadCx + half, dpadCy + arm / 2f, paint);
        }

        // ---------------- touch handling -------------------------------

        @Override public boolean onTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            int index = e.getActionIndex();
            int pointerId = e.getPointerId(index);
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    return press(pointerId, e.getX(index), e.getY(index));
                case MotionEvent.ACTION_MOVE:
                    boolean handled = false;
                    for (int i = 0; i < e.getPointerCount(); i++) {
                        int id = e.getPointerId(i);
                        if (pointers.containsKey(id)
                                && isDpadKey(pointers.get(id))) {
                            slideDpad(id, e.getX(i), e.getY(i));
                            handled = true;
                        }
                    }
                    return handled;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_CANCEL:
                    return release(pointerId);
                default:
                    return false;
            }
        }

        private boolean press(int pointerId, float x, float y) {
            if (cfg.showEyeToggle && dist(x, y, eyeCx, eyeCy) <= eye) {
                pointers.put(pointerId, 0);
                setPadVisible(!padVisible);
                return true;
            }
            if (!padVisible) return false;
            int key = hitKey(x, y);
            if (key == 0) return false; // let the game see the touch
            pointers.put(pointerId, key);
            if (isDpadKey(key)) dpadKey = key;
            long now = SystemClock.uptimeMillis();
            owner.sendKey(KeyEvent.ACTION_DOWN, key, 0, now);
            startRepeat(pointerId, key, now);
            invalidate();
            return true;
        }

        private boolean release(int pointerId) {
            Integer key = pointers.remove(pointerId);
            if (key == null) return false;
            stopRepeat(pointerId);
            if (key != 0) {
                owner.sendKey(KeyEvent.ACTION_UP, key, 0,
                        SystemClock.uptimeMillis());
                if (key == dpadKey) dpadKey = 0;
            }
            invalidate();
            return true;
        }

        void releaseAll() {
            for (Map.Entry<Integer, Integer> entry
                    : new HashMap<>(pointers).entrySet()) {
                stopRepeat(entry.getKey());
                if (entry.getValue() != 0) {
                    owner.sendKey(KeyEvent.ACTION_UP, entry.getValue(), 0,
                            SystemClock.uptimeMillis());
                }
            }
            pointers.clear();
            dpadKey = 0;
            invalidate();
        }

        /** Slide-to-change direction without lifting the finger. */
        private void slideDpad(int pointerId, float x, float y) {
            int key = dpadDirection(x, y);
            int old = pointers.get(pointerId);
            if (key == 0 || key == old) return;
            stopRepeat(pointerId);
            owner.sendKey(KeyEvent.ACTION_UP, old, 0,
                    SystemClock.uptimeMillis());
            pointers.put(pointerId, key);
            dpadKey = key;
            long now = SystemClock.uptimeMillis();
            owner.sendKey(KeyEvent.ACTION_DOWN, key, 0, now);
            startRepeat(pointerId, key, now);
            invalidate();
        }

        private int hitKey(float x, float y) {
            float r = btnVis / 2f + btn * 0.1f; // forgiving hit radius
            if (dist(x, y, diaCx, diaCy + off) <= r) return cfg.keyA;
            if (dist(x, y, diaCx + off, diaCy) <= r) return cfg.keyB;
            if (dist(x, y, diaCx - off, diaCy) <= r) return cfg.keyX;
            if (dist(x, y, diaCx, diaCy - off) <= r) return cfg.keyY;
            if (Math.abs(x - dpadCx) <= dpad / 2f
                    && Math.abs(y - dpadCy) <= dpad / 2f) {
                return dpadDirection(x, y);
            }
            return 0;
        }

        private int dpadDirection(float x, float y) {
            float dx = x - dpadCx, dy = y - dpadCy;
            float threshold = dpad / 5f; // dead zone in the middle
            int key = 0;
            if (dy < -threshold) key = KeyEvent.KEYCODE_DPAD_UP;
            else if (dy > threshold) key = KeyEvent.KEYCODE_DPAD_DOWN;
            // Horizontal wins on diagonals (checked second on purpose).
            if (dx < -threshold) key = KeyEvent.KEYCODE_DPAD_LEFT;
            else if (dx > threshold) key = KeyEvent.KEYCODE_DPAD_RIGHT;
            return key;
        }

        private static boolean isDpadKey(int key) {
            return key >= KeyEvent.KEYCODE_DPAD_UP
                    && key <= KeyEvent.KEYCODE_DPAD_RIGHT;
        }

        private static float dist(float x, float y, float cx, float cy) {
            return (float) Math.hypot(x - cx, y - cy);
        }

        // ---------------- hold-to-repeat -------------------------------

        private void startRepeat(final int pointerId, final int key,
                                 final long downTime) {
            if (!cfg.repeatEnabled) return;
            if (key != cfg.keyA && !isDpadKey(key)) return;
            final int[] count = {0};
            Runnable repeater = new Runnable() {
                @Override public void run() {
                    Integer held = pointers.get(pointerId);
                    if (held == null || held != key) return;
                    count[0]++;
                    owner.sendKey(KeyEvent.ACTION_DOWN, key, count[0], downTime);
                    handler.postDelayed(this, cfg.repeatIntervalMs);
                }
            };
            repeaters.put(pointerId, repeater);
            handler.postDelayed(repeater, cfg.repeatDelayMs);
        }

        private void stopRepeat(int pointerId) {
            Runnable repeater = repeaters.remove(pointerId);
            if (repeater != null) handler.removeCallbacks(repeater);
        }
    }
}
