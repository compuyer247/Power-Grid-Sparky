package au.pgsparky.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import au.pgsparky.block.FluorescentFixtureBlock;
import au.pgsparky.block.FluorescentFixtureBlockEntity;
import au.pgsparky.block.LampState;
import au.pgsparky.block.TubeMount;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.tube.TubeColors;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedRenderLayers;

public class FluorescentFixtureRenderer extends SafeBlockEntityRenderer<FluorescentFixtureBlockEntity> {
    public FluorescentFixtureRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(FluorescentFixtureBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        boolean troffer = be.isTroffer();
        boolean glowEnabled = SparkyConfig.get(SparkyConfig.CLIENT.glow);

        for (int tube = 0; tube < 2; tube++) {
            LampState lamp = FluorescentFixtureBlock.lamp(state, tube);
            if (lamp == LampState.EMPTY || lamp == LampState.DEAD)
                continue;

            if (glowEnabled) {
                float glow = FluorescentClientEffects.glowIntensity(be, tube, lamp, time);
                if (glow > 0.01f)
                    draw((troffer ? FluorescentPartials.TROFFER_GLOW : FluorescentPartials.BATTEN_GLOW)[tube],
                            state, TubeColors.light(be.tubeColor(tube)), glow * TubeColors.halo(be.tubeColor(tube)), ms, buffer);
            }

            float cathodes = FluorescentClientEffects.cathodeIntensity(be, tube, lamp, time);
            if (cathodes > 0.01f)
                draw((troffer ? FluorescentPartials.TROFFER_CATHODES : FluorescentPartials.BATTEN_CATHODES)[tube],
                        state, 0xFFFFFF, cathodes, ms, buffer);
        }
    }

    private static void draw(PartialModel model, BlockState state, int rgb, float intensity, PoseStack ms, MultiBufferSource buffer) {
        float k = Math.min(intensity, 1f);
        VertexConsumer consumer = buffer.getBuffer(ModdedRenderLayers.getAdditive());
        CachedBuffers.partial(model, state)
                .light(LightTexture.FULL_BRIGHT)

                .rotateYCenteredDegrees(TubeMount.ry(state))
                .rotateXCenteredDegrees(TubeMount.rx(state))
                .rotateZCenteredDegrees(TubeMount.rz(state))
                .color((int) ((rgb >> 16 & 255) * k), (int) ((rgb >> 8 & 255) * k), (int) ((rgb & 255) * k), 255)
                .renderInto(ms, consumer);
    }
}
