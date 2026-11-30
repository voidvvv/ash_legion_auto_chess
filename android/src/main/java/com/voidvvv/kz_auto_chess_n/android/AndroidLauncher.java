package com.voidvvv.kz_auto_chess_n.android;

import android.os.Bundle;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;
import com.voidvvv.kz_auto_chess_n.render.ui.ReferenceViewport;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.badlogic.gdx.backends.android.AndroidGraphics;
import com.voidvvv.kz_auto_chess_n.Main;

/** Launches the Android application. */
public class AndroidLauncher extends AndroidApplication {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration configuration = new AndroidApplicationConfiguration();
        configuration.useImmersiveMode = true; // Recommended, but not required.
        initialize(new Main(), configuration);
        View decor = getWindow().getDecorView();
        View game = ((AndroidGraphics) getGraphics()).getView();
        decor.setOnApplyWindowInsetsListener((view, insets) -> {
            publishReadingInsets(view, game, insets);
            return view.onApplyWindowInsets(insets);
        });
        if (Build.VERSION.SDK_INT >= 23) {
            game.addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
                WindowInsets insets = view.getRootWindowInsets();
                if (insets != null) publishReadingInsets(decor, view, insets);
            });
        }
        decor.requestApplyInsets();
    }

    private static void publishReadingInsets(View window, View game, WindowInsets insets) {
        int left = insets.getSystemWindowInsetLeft();
        int top = insets.getSystemWindowInsetTop();
        int right = insets.getSystemWindowInsetRight();
        int bottom = insets.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets edges = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            left = edges.left;
            top = edges.top;
            right = edges.right;
            bottom = edges.bottom;
        } else if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                left = Math.max(left, cutout.getSafeInsetLeft());
                top = Math.max(top, cutout.getSafeInsetTop());
                right = Math.max(right, cutout.getSafeInsetRight());
                bottom = Math.max(bottom, cutout.getSafeInsetBottom());
            }
        }
        int[] origin = new int[2];
        game.getLocationInWindow(origin);
        ReferenceViewport.setInsets(Math.max(0, left - origin[0]), Math.max(0, top - origin[1]),
                Math.max(0, origin[0] + game.getWidth() - (window.getWidth() - right)),
                Math.max(0, origin[1] + game.getHeight() - (window.getHeight() - bottom)));
    }
}
