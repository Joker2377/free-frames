package dev.freeframes.entity;

import com.mojang.blaze3d.platform.NativeImage;

public interface PlainSkin {
    int MAX_SIZE = 128;

    boolean freeframes$plain();

    static boolean plain(NativeImage image) {
        if (image == null || image.isClosed() || image.format() != NativeImage.Format.RGBA
            || image.getWidth() > MAX_SIZE || image.getHeight() > MAX_SIZE) return false;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int alpha = image.getPixel(x, y) >>> 24;
                if (alpha != 0 && alpha != 255) return false;
            }
        }
        return true;
    }
}
