package com.example.mygame;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;

import com.galat143.virtualgamepad.VirtualGamepad;

/**
 * Minimal example: attach the pad after a short delay so it does not
 * cover boot logos, and handle the keys it sends.
 */
public class ExampleActivity extends Activity {

    private VirtualGamepad pad;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // setContentView(... your game view ...);

        // Wait for boot logos / loading, then show the pad.
        getWindow().getDecorView().postDelayed(new Runnable() {
            @Override public void run() {
                VirtualGamepad.Config config = new VirtualGamepad.Config();
                config.scale = 1.2f;
                config.opacity = 0.8f;
                config.color = 0xFFD32F2F; // red accent
                pad = VirtualGamepad.attach(ExampleActivity.this, config);
            }
        }, 3000);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // The pad sends these exactly like a physical keyboard.
        // event.getRepeatCount() > 0 while A / D-pad is held.
        switch (keyCode) {
            case KeyEvent.KEYCODE_Z:           // A: confirm
            case KeyEvent.KEYCODE_X:           // B: cancel / menu
            case KeyEvent.KEYCODE_SHIFT_LEFT:  // X: run (held)
            case KeyEvent.KEYCODE_C:           // Y: special
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                // handle in your game
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    protected void onDestroy() {
        if (pad != null) pad.detach();
        super.onDestroy();
    }
}
