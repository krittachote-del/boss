package com.example.godboss.power;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Random;

/** "Error" text: every character flips between black / white / grey, randomly turns into noise, and some characters keep changing (obfuscated). */
public final class ErrorText {
    private static final String NOISE = "#@%&?!/\\|01$*\u2588\u2593\u2592";
    private static final int[] SHADES = {0x000000, 0xFFFFFF, 0x808080, 0xBFBFBF, 0x404040};

    private ErrorText() {}

    public static MutableComponent flicker(String text) {
        long frame = System.currentTimeMillis() / 90;                      // a new "frame" about every 90 ms
        Random r = new Random(frame * 31L + text.hashCode());
        MutableComponent out = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ' && r.nextFloat() < 0.10F) c = NOISE.charAt(r.nextInt(NOISE.length()));
            Style style = Style.EMPTY.withColor(TextColor.fromRgb(SHADES[r.nextInt(SHADES.length)])).withObfuscated(c != ' ' && r.nextFloat() < 0.18F);
            out.append(Component.literal(String.valueOf(c)).withStyle(style));
        }
        return out;
    }
}
