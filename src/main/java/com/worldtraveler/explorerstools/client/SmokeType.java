package com.worldtraveler.explorerstools.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** A see-through quad drawn the way the game draws its smoke particles, which shader packs know to treat as smoke. */
final class SmokeType extends RenderStateShard {

    private static final Function<ResourceLocation, RenderType> TYPE = Util.memoize(texture -> RenderType.create(
            "explorerstools_trail_smoke", DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 1536, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(GameRenderer::getParticleShader))
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private SmokeType() {
        super("", () -> { }, () -> { });
    }

    static RenderType of(ResourceLocation texture) {
        return TYPE.apply(texture);
    }
}
