package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The colour of a small stone: the average of its source block's texture, so any mod's or resource pack's stone matches. */
public final class StoneTints {

    /** The mean brightness of the grey stone textures, which the tint is multiplied with. */
    private static final float TEXTURE_BRIGHTNESS = 0.8F;

    private static final Map<ResourceLocation, Integer> TINTS = new ConcurrentHashMap<>();

    private StoneTints() {
    }

    public static int of(ResourceLocation source) {
        return TINTS.computeIfAbsent(source, StoneTints::average);
    }

    /** Textures may have changed. */
    static void clear() {
        TINTS.clear();
    }

    private static int average(ResourceLocation source) {
        NativeImage image = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper()
                .getParticleIcon(BuiltInRegistries.BLOCK.get(source).defaultBlockState()).contents().getOriginalImage();
        long red = 0;
        long green = 0;
        long blue = 0;
        int counted = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixelRGBA(x, y);
                if (FastColor.ABGR32.alpha(pixel) > 127) {
                    red += FastColor.ABGR32.red(pixel);
                    green += FastColor.ABGR32.green(pixel);
                    blue += FastColor.ABGR32.blue(pixel);
                    counted++;
                }
            }
        }
        return counted == 0 ? 0xFFFFFFFF : FastColor.ARGB32.color(255, lift(red, counted), lift(green, counted), lift(blue, counted));
    }

    private static int lift(long sum, int counted) {
        return Math.min(255, Math.round(sum / (float) counted / TEXTURE_BRIGHTNESS));
    }
}
