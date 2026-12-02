package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.ButtonArt;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.render.UiKeys;

public final class ReferenceWidgets {
    static final Color INK = Color.valueOf("F2EDE2");
    static final Color SUBTLE = Color.valueOf("B9C3CC");
    static final Color PANEL = Color.valueOf("151925");
    static final Color SECTION = Color.valueOf("222A39");

    private ReferenceWidgets() {}

    static Drawable tint(Assets assets, Color color) {
        return new TextureRegionDrawable(assets.region(PlaceholderKeys.WHITE)).tint(color);
    }

    static Label label(BitmapFont font, String text, Color color, float scale, boolean wrap) {
        Label result = new Label(text, new Label.LabelStyle(font, color));
        // Label scale is absolute, whereas the UI role fonts already have a 0.5 logical scale.
        result.setFontScale(font.getData().scaleX * scale, font.getData().scaleY * scale);
        result.setWrap(wrap);
        return result;
    }

    static void paragraph(Table table, Assets assets, String text, Color color) {
        table.add(new Paragraph(assets.readingFont(), text, color))
                .growX().left().padBottom(5).row();
    }

    /** Use legal CJK break points instead of breaking each line at the last ASCII space. */
    private static final class Paragraph extends Label {
        private final String text;
        private final BitmapFont font;
        private float lastWidth = -1;

        Paragraph(BitmapFont font, String text, Color color) {
            super(text, new LabelStyle(font, color));
            this.font = font;
            this.text = text.replace(" ", "");
        }

        @Override public float getPrefWidth() { return 0; }

        @Override public float getPrefHeight() {
            reflow();
            return super.getPrefHeight();
        }

        @Override public void layout() {
            reflow();
            super.layout();
        }

        private void reflow() {
            float width = getWidth();
            if (width <= 0 || width == lastWidth) return;
            lastWidth = width;
            BitmapFont.BitmapFontData data = font.getData();
            setText(wrap(text, width, c -> {
                BitmapFont.Glyph glyph = data.getGlyph((char) c);
                return glyph == null ? 0 : glyph.xadvance * data.scaleX;
            }));
        }
    }

    static String wrap(String text, float width, java.util.function.IntToDoubleFunction advance) {
        StringBuilder result = new StringBuilder();
        for (int start = 0; start < text.length();) {
            int end = start;
            int breakAt = start;
            double used = 0;
            while (end < text.length() && text.charAt(end) != '\n') {
                used += advance.applyAsDouble(text.charAt(end));
                if (end > start && used > width) break;
                end++;
                if (end == text.length() || canBreak(text.charAt(end - 1), text.charAt(end))) breakAt = end;
            }
            if (end < text.length() && text.charAt(end) != '\n' && breakAt > start) end = breakAt;
            result.append(text, start, end);
            if (end < text.length()) {
                result.append('\n');
                if (text.charAt(end) == '\n') end++;
            }
            start = end;
        }
        return result.toString();
    }

    private static boolean canBreak(char before, char after) {
        if ("（《「【".indexOf(before) >= 0 || "，。！？；：、）》」】%".indexOf(after) >= 0) return false;
        if (before == '/' || after == '/' || "+−×.-".indexOf(before) >= 0 && Character.isDigit(after)) return false;
        return !Character.isDigit(before) || "0123456789.格秒点人名层次".indexOf(after) < 0;
    }

    public static ScrollPane scroll(Assets assets, Actor content) {
        ScrollPane.ScrollPaneStyle style = new ScrollPane.ScrollPaneStyle();
        style.vScroll = new NinePatchDrawable(assets.uiPatch(UiKeys.SCROLL_TRACK.id()));
        style.vScrollKnob = new NinePatchDrawable(assets.uiPatch(UiKeys.SCROLL_KNOB.id()));
        ScrollPane pane = new ScrollPane(content, style);
        pane.setScrollingDisabled(true, false);
        pane.setFadeScrollBars(false);
        pane.setOverscroll(false, false);
        pane.addListener(new InputListener() {
            @Override public void enter(InputEvent e, float x, float y, int pointer, Actor from) {
                if (pane.getStage() != null) pane.getStage().setScrollFocus(pane);
            }
        });
        return pane;
    }

    public static final class Action extends Actor {
        private final Assets assets;
        private String text;
        private final ClickListener listener;
        private final Runnable action;

        public Action(Assets assets, String text, Runnable action) {
            this.assets = assets;
            this.text = text;
            this.action = action;
            setName(text);
            listener = new ClickListener(Input.Buttons.LEFT) {
                @Override public void clicked(InputEvent e, float x, float y) {
                    action.run();
                }
            };
            addListener(listener);
        }

        public void activate() { action.run(); }

        public void setText(String text) {
            this.text = text;
            setName(text);
        }

        @Override public void draw(Batch batch, float alpha) {
            ButtonArt.drawShell(batch, assets, listener, getX(), getY(),
                    getWidth(), getHeight(), alpha, false);
            if (getStage() != null && getStage().getKeyboardFocus() == this) {
                Color color = batch.getColor();
                float saved = color.toFloatBits();
                batch.setColor(1f, 0.86f, 0.53f, alpha);
                batch.draw(assets.region(PlaceholderKeys.WHITE), getX() + 5, getY() + 3, getWidth() - 10, 2);
                batch.setPackedColor(saved);
            }
            assets.uiFont().draw(batch, text, getX(), getY() + getHeight() / 2 + 4,
                    getWidth(), Align.center, false);
        }
    }
}
