package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.Viewport;

/** Platform adapters publish window-edge exclusions in the GL view's input coordinates. */
public final class ReferenceViewport {
    private static volatile int[] insets = {0, 0, 0, 0};

    private ReferenceViewport() {}

    public static void setInsets(int left, int top, int right, int bottom) {
        insets = new int[] {left, top, right, bottom};
    }

    public static Rectangle usable(Viewport viewport) {
        int[] edges = insets;
        float scale = viewport.getScreenWidth() / viewport.getWorldWidth();
        if (scale <= 0) return new Rectangle(8, 8, 624, 344);
        float left = Math.max(viewport.getScreenX(), edges[0]);
        float bottom = Math.max(viewport.getScreenY(), edges[3]);
        float right = Math.min(viewport.getScreenX() + viewport.getScreenWidth(), Gdx.graphics.getWidth() - edges[2]);
        float top = Math.min(viewport.getScreenY() + viewport.getScreenHeight(), Gdx.graphics.getHeight() - edges[1]);
        return new Rectangle((left - viewport.getScreenX()) / scale + 8,
                (bottom - viewport.getScreenY()) / scale + 8,
                Math.max(0, (right - left) / scale - 16), Math.max(0, (top - bottom) / scale - 16));
    }

    static boolean fits(Rectangle area, Rectangle card) {
        return card.x >= area.x && card.y >= area.y
                && card.x + card.width <= area.x + area.width
                && card.y + card.height <= area.y + area.height;
    }

    public static float target(Viewport viewport) {
        if (viewport.getScreenWidth() <= 0) return 44;
        return Math.max(44, (float) Math.ceil(44 * Gdx.graphics.getDensity()
                / (viewport.getScreenWidth() / viewport.getWorldWidth())));
    }
}
