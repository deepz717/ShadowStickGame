package com.example.game;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ComboText {
    private float x, y;
    private int comboCount;
    private float life = 1.0f;
    private float floatOffset = 0f;
    private static final float LIFE_DURATION = 1.2f;
    private static final float FLOAT_SPEED = 40f;

    private static List<ComboText> activeTexts = new ArrayList<>();

    public ComboText(float x, float y, int comboCount) {
        this.x = x;
        this.y = y;
        this.comboCount = comboCount;
        this.life = LIFE_DURATION;
    }

    public static void addCombo(float x, float y, int comboCount) {
        if (comboCount >= 3) {
            activeTexts.add(new ComboText(x, y, comboCount));
        }
    }

    public static void update(float dt) {
        Iterator<ComboText> it = activeTexts.iterator();
        while (it.hasNext()) {
            ComboText ct = it.next();
            ct.life -= dt;
            ct.floatOffset += FLOAT_SPEED * dt;
            if (ct.life <= 0) {
                it.remove();
            }
        }
    }

    public static void render(SpriteBatch batch, BitmapFont font) {
        for (ComboText ct : activeTexts) {
            ct.renderText(batch, font);
        }
    }

    private void renderText(SpriteBatch batch, BitmapFont font) {
        float alpha = Math.min(1.0f, life * 2.0f);

        // Scale based on combo
        float scale = 0.8f + comboCount * 0.1f;
        scale = Math.min(2.5f, scale);
        font.getData().setScale(scale);

        // Color based on combo
        if (comboCount >= 10) {
            font.setColor(1f, 0.2f, 0.2f, alpha); // Red for 10+
        } else if (comboCount >= 7) {
            font.setColor(1f, 0.5f, 0f, alpha); // Orange for 7-9
        } else if (comboCount >= 5) {
            font.setColor(1f, 0.8f, 0f, alpha); // Yellow for 5-6
        } else {
            font.setColor(1f, 1f, 1f, alpha); // White for 3-4
        }

        String text = comboCount + " HIT COMBO!";
        float textWidth = font.getRegion().getTexture().getWidth() * scale;
        font.draw(batch, text, x - textWidth / 2, y + floatOffset);

        // Add "EPIC!" for big combos
        if (comboCount >= 8) {
            font.getData().setScale(scale * 0.8f);
            font.setColor(1f, 0.5f, 1f, alpha);
            String epicText = comboCount >= 10 ? "LEGENDARY!" : "EPIC!";
            float epicWidth = font.getRegion().getTexture().getWidth() * scale * 0.8f;
            font.draw(batch, epicText, x - epicWidth / 2, y + floatOffset + 25f);
        }

        // Reset font
        font.getData().setScale(1f);
        font.setColor(1f, 1f, 1f, 1f);
    }

    public static void clear() {
        activeTexts.clear();
    }
}
