package au.pgsparky.strip.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import au.pgsparky.block.LampState;
import au.pgsparky.block.TubeMount;
import au.pgsparky.tube.TubeColors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.strip.fixture.StripFixtureBlockEntity;
import au.pgsparky.strip.fixture.StripLamp;
import org.patryk3211.powergrid.collections.ModdedRenderLayers;

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

public class StripFixtureRenderer<T extends StripFixtureBlockEntity> extends SafeBlockEntityRenderer<T> {
    private final float yOffsetPixels;
    private final boolean troffer;

    public StripFixtureRenderer(BlockEntityRendererProvider.Context context, float yOffsetPixels, boolean troffer) {
        this.yOffsetPixels = yOffsetPixels;
        this.troffer = troffer;
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffers, int light, int overlay) {
        var state = be.getBlockState();
        if(!state.hasProperty(StripLamp.PROPERTY) || !state.hasProperty(HORIZONTAL_AXIS))
            return;
        LampState lamp = state.getValue(StripLamp.PROPERTY);
        if(lamp == LampState.EMPTY)
            return;

        boolean burned = lamp == LampState.DEAD;
        boolean lit = lamp.isLit();

        PartialModel body = burned ? StripPartials.TUBE_BURNT
                : lit ? StripPartials.TUBE_ON
                : lamp == LampState.PREHEAT ? StripPartials.TUBE_PREHEAT
                : StripPartials.TUBE_OFF;
        DyeColor colour = be.tubeColor();
        SuperByteBuffer buffer = place(CachedBuffers.partial(body, state), state);
        if(lit) {
            buffer.light(LightTexture.FULL_BRIGHT);
            buffer.disableDiffuse();
        } else {
            buffer.light(light);
        }
        if(colour != null) {
            int rgb = TubeColors.glass(colour, lit);
            buffer.color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255);
        }
        buffer.renderInto(ms, buffers.getBuffer(RenderType.cutout()));
        if(colour != null)
            place(CachedBuffers.partial(StripPartials.TUBE_CAPS, state), state).light(light)
                    .renderInto(ms, buffers.getBuffer(RenderType.cutout()));

        if(burned)
            return;

        var additive = buffers.getBuffer(ModdedRenderLayers.getAdditive());
        if(lamp == LampState.PREHEAT) {
            long seed = be.getBlockPos().asLong();
            float t = (be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partialTicks + (seed & 0xFF);
            float wobble = 0.85f + 0.15f * Mth.sin(t * 1.7f) * Mth.sin(t * 0.63f + 1.3f);
            int c = (int) (255 * wobble);
            SuperByteBuffer ends = place(CachedBuffers.partial(StripPartials.TUBE_ENDS, state), state);
            ends.light(LightTexture.FULL_BRIGHT);
            ends.color(c, c, c, 255);
            ends.renderInto(ms, additive);
        } else if(lit && SparkyConfig.get(SparkyConfig.CLIENT.glow)) {
            float k = (lamp == LampState.DIM ? 0.55f : 1f) * TubeColors.halo(colour);
            int rgb = TubeColors.light(colour);
            int r = (int) ((rgb >> 16 & 255) * k), g = (int) ((rgb >> 8 & 255) * k), b = (int) ((rgb & 255) * k);
            SuperByteBuffer halo = place(CachedBuffers.partial(StripPartials.TUBE_HALO, state), state);
            halo.light(LightTexture.FULL_BRIGHT);
            halo.color(r, g, b, 255);
            halo.renderInto(ms, additive);
            if(troffer) {
                SuperByteBuffer wash = CachedBuffers.partial(StripPartials.TROFFER_GLOW, state);
                wash.rotateYCenteredDegrees(TubeMount.ry(state));
                wash.light(LightTexture.FULL_BRIGHT);
                wash.color(r, g, b, 255);
                wash.renderInto(ms, additive);
            }
        }
    }

    private SuperByteBuffer place(SuperByteBuffer buffer, BlockState state) {
        buffer.rotateYCenteredDegrees(TubeMount.ry(state));
        buffer.rotateXCenteredDegrees(TubeMount.rx(state));
        buffer.rotateZCenteredDegrees(TubeMount.rz(state));
        if(yOffsetPixels != 0)
            buffer.translate(0f, yOffsetPixels / 16f, 0f);
        return buffer;
    }
}
