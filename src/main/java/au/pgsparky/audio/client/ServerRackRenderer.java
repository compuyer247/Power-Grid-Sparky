package au.pgsparky.audio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.content.RackUnitBlock;
import au.pgsparky.audio.client.engine.GridAudioEngine;
import au.pgsparky.audio.client.engine.PlayerKey;
import au.pgsparky.audio.rack.CommercialAmpModule;
import au.pgsparky.audio.rack.DeasModule;
import au.pgsparky.audio.rack.EasEncoderModule;
import au.pgsparky.audio.rack.EasModule;
import au.pgsparky.audio.rack.KnobPanel;
import au.pgsparky.audio.rack.PlayerModule;
import au.pgsparky.audio.rack.PowerAmpModule;
import au.pgsparky.audio.rack.ModuleType;
import au.pgsparky.audio.rack.RackModule;
import au.pgsparky.audio.rack.ServerRackBlock;
import au.pgsparky.audio.rack.ServerRackBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ServerRackRenderer implements BlockEntityRenderer<ServerRackBlockEntity> {
    private static final float FACE_Z = 1 / 16f - 0.002f;

    private static final float LED_Z = 1 / 16f - 0.26f / 16f;
    private static final int METER_RED = 0xFFE0503C;
    private static final int LED_POWER = 0xFF7DDB8E;
    private static final int LED_AC = 0xFFE8A33D;
    private static final int LED_OPERATING = 0xFFE8ECEA;
    private static final int LCD_BACKLIGHT = 0xFFC4C9C3;
    private static final int LCD_TEXT = 0xFF23272A;
    private static final int METER_GREEN = 0xFF5FCB72;
    private static final int METER_AMBER = 0xFFE3C14B;
    private static final int LCD_LEFT = 50, LCD_TOP = 12, LCD_RIGHT = 160, LCD_BOTTOM = 78;
    private static final float TEXT_SCALE = 0.0029f;
    private static final int LINE_SPACING = 13;

    public ServerRackRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static ModelResourceLocation modelFor(ModuleType type) {
        return ModelResourceLocation.standalone(GridAudio.id("block/module/" + type.id()));
    }

    private record Panel(float bottomPixels, int units) {
        float x(float u) {
            return (16 - (1 + u / 16f)) / 16f;
        }

        float y(float v) {
            float height = units * ServerRackBlock.UNIT_PIXELS;
            return (bottomPixels + height * (1 - v / (units * 64f))) / 16f;
        }
    }

    @Override
    public void render(ServerRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (rack.getLevel() == null)
            return;
        Direction facing = rack.getBlockState().getValue(RackUnitBlock.FACING);
        float rotation = -(facing.toYRot() + 180f);
        int upperLight = LevelRenderer.getLightColor(rack.getLevel(), rack.getBlockPos().above());
        Minecraft mc = Minecraft.getInstance();
        long now = rack.getLevel().getGameTime();

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        pose.translate(-0.5, 0, -0.5);
        for (int slot = 0; slot < ServerRackBlockEntity.SLOTS; slot++) {
            RackModule module = rack.module(slot);
            if (module == null)
                continue;
            int units = module.type().units();
            float bottomPixels = 1 + (ServerRackBlockEntity.SLOTS - slot - units) * ServerRackBlock.UNIT_PIXELS;
            BakedModel model = mc.getModelManager().getModel(modelFor(module.type()));

            pose.pushPose();
            pose.translate(0, bottomPixels / 16f, 0);
            pose.scale(1f, ServerRackBlock.UNIT_PIXELS / 4f, 1f);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()),
                    null, model, 1f, 1f, 1f, bottomPixels >= 16 ? upperLight : light, overlay, ModelData.EMPTY, RenderType.solid());
            pose.popPose();

            Panel panel = new Panel(bottomPixels, units);
            VertexConsumer quads = buffers.getBuffer(RenderType.textBackground());
            if (module instanceof DeasModule deas) {
                renderDeas(rack, slot, deas, panel, pose, quads, buffers, mc.font, now);
                continue;
            }
            if (rack.isPowered(slot))
                rect(pose, quads, panel, 22, 12, 26, 16, LED_POWER, LED_Z);
            if (module instanceof PowerAmpModule)
                renderPowerAmpMeters(rack, slot, module, panel, pose, quads);
            else if (module instanceof CommercialAmpModule)
                renderLineAmpLights(rack, slot, module, panel, pose, quads);
            if (module instanceof KnobPanel knobs)
                renderKnobPointers(knobs, panel, pose, quads);
            if (module instanceof EasEncoderModule encoder)
                renderEncoder(rack, slot, encoder, panel, pose, quads, buffers, mc.font, now);
            else if (module instanceof EasModule receiver)
                renderReceiver(rack, slot, receiver, panel, pose, quads, buffers, mc.font, now);
            else if (module instanceof PlayerModule player)
                renderPlayer(rack, slot, player, panel, pose, quads, buffers, mc.font, now);
        }
        pose.popPose();
    }

    private static final float KNOB_Z = (1 - 1.42f) / 16f;

    private static final double KNOB_SWEEP = 270;

    private static void renderKnobPointers(KnobPanel panelKnobs, Panel panel, PoseStack pose, VertexConsumer quads) {
        var knobs = panelKnobs.knobs();
        for (int i = 0; i < knobs.size(); i++) {
            KnobPanel.Knob knob = knobs.get(i);
            double angle = Math.toRadians(-KNOB_SWEEP / 2 + KNOB_SWEEP * panelKnobs.knobPosition(i));
            double dx = Math.sin(angle), dy = -Math.cos(angle);

            double inner = knob.r() * 0.12, outer = knob.r() * 0.54, half = Math.max(0.9, knob.r() * 0.08);
            line(pose, quads, panel, knob.cx() + dx * inner, knob.cy() + dy * inner,
                    knob.cx() + dx * outer, knob.cy() + dy * outer, half, 0xFFF4F4F2, KNOB_Z);
        }
    }

    private static void line(PoseStack pose, VertexConsumer quads, Panel panel, double u1, double v1, double u2, double v2,
                             double halfWidth, int color, float z) {
        double len = Math.hypot(u2 - u1, v2 - v1);
        double pu = -(v2 - v1) / len * halfWidth, pv = (u2 - u1) / len * halfWidth;
        float[][] corners = {
                {(float) (u1 + pu), (float) (v1 + pv)}, {(float) (u2 + pu), (float) (v2 + pv)},
                {(float) (u2 - pu), (float) (v2 - pv)}, {(float) (u1 - pu), (float) (v1 - pv)}};
        Matrix4f m = pose.last().pose();
        for (int pass = 0; pass < 2; pass++)
            for (int i = 0; i < 4; i++) {
                float[] c = corners[pass == 0 ? i : 3 - i];
                quads.addVertex(m, panel.x(c[0]), panel.y(c[1]), z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
            }
    }

    private static final int EAS_LCD_BACKLIGHT = 0xFF173A30;
    private static final int EAS_LCD_TEXT = 0xFF8FF5C4;
    private static final int LED_ALERT = 0xFFE0503C;
    private static final float EAS_TEXT_SCALE = 0.0028f;

    private static void renderEncoder(ServerRackBlockEntity rack, int slot, EasEncoderModule encoder, Panel panel, PoseStack pose,
                                      VertexConsumer quads, MultiBufferSource buffers, Font font, long now) {
        boolean on = rack.isPowered(slot);
        if (!on)
            return;
        var areas = encoder.areas();
        List<String> warnings = new ArrayList<>();
        for (var area : areas)
            if (!area.warning().isEmpty())
                warnings.add(area.name().toUpperCase(Locale.ROOT) + ": " + area.warning().toUpperCase(Locale.ROOT));
        boolean blink = now % 20 < 10;
        rect(pose, quads, panel, 132.5f, 56.5f, 139.5f, 63.5f, LED_POWER, LED_Z);
        if (!warnings.isEmpty() && blink)
            rect(pose, quads, panel, 132.5f, 70.5f, 139.5f, 77.5f, LED_ALERT, LED_Z);
        if (encoder.autoWeather())
            rect(pose, quads, panel, 132.5f, 84.5f, 139.5f, 91.5f, METER_AMBER, LED_Z);
        if (!warnings.isEmpty() && now % 8 < 4)
            rect(pose, quads, panel, 132.5f, 98.5f, 139.5f, 105.5f, LED_POWER, LED_Z);

        rect(pose, quads, panel, 45, 15, 151, 45, EAS_LCD_BACKLIGHT, FACE_Z);
        String[] lines = {
                "ON AIR" + (encoder.autoWeather() ? "  AUTO WX" : "  MANUAL"),
                "AREAS " + areas.size() + "  IN EFFECT " + warnings.size(),
                warnings.isEmpty() ? (areas.isEmpty() ? "NO AREAS SET UP" : "ALL CLEAR") : String.join("  |  ", warnings)};
        drawLines(lines, panel, 48, 19.5f, 100, 8.7f, pose, buffers, font, now);
    }

    private static void renderReceiver(ServerRackBlockEntity rack, int slot, EasModule receiver, Panel panel, PoseStack pose,
                                       VertexConsumer quads, MultiBufferSource buffers, Font font, long now) {
        if (!rack.isPowered(slot))
            return;
        var kind = receiver.alert();
        boolean blink = now % 16 < 8;
        if (kind != null && blink) {
            float cx = switch (kind) { case FIRE -> 62; case WEATHER -> 92; case TEST -> 122; };
            int color = kind == au.pgsparky.audio.eas.EasAlert.FIRE ? LED_ALERT
                    : kind == au.pgsparky.audio.eas.EasAlert.WEATHER ? METER_AMBER : 0xFFE8E26A;
            rect(pose, quads, panel, cx - 3.5f, 14.5f, cx + 3.5f, 21.5f, color, LED_Z);
        }
        rect(pose, quads, panel, 153, 15, 197, 37, EAS_LCD_BACKLIGHT, FACE_Z);
        var message = receiver.message();
        String[] lines = message == null
                ? new String[]{receiver.isWeatherOff() ? "WX OFF" : "MONITOR", "READY"}
                : new String[]{message.event().code(), message.headline().toUpperCase(Locale.ROOT)};
        drawLines(lines, panel, 155, 17, 40, 9, pose, buffers, font, now);
    }

    private static void renderPlayer(ServerRackBlockEntity rack, int slot, PlayerModule player, Panel panel, PoseStack pose,
                                     VertexConsumer quads, MultiBufferSource buffers, Font font, long now) {
        if (!rack.isPowered(slot) || rack.getLevel() == null)
            return;
        rect(pose, quads, panel, 133, 15, 193, 45, EAS_LCD_BACKLIGHT, FACE_Z);
        String[] lines;
        var song = player.currentSong(rack.getLevel());
        if (!player.hasDisc()) {
            lines = new String[]{"NO DISC", "INSERT DISC", ""};
        } else if (song.isEmpty()) {
            lines = new String[]{"DISC ERROR", "NOT MUSIC", ""};
        } else {
            boolean playing = player.syncedStatusKey().endsWith("playing");
            int length = Math.max(1, song.get().lengthInTicks() / 20);
            int at = playing ? player.elapsedSeconds(now) % length : 0;
            lines = new String[]{playing ? "> PLAYING" : "STOPPED",
                    song.get().description().getString().toUpperCase(Locale.ROOT),
                    clock(at) + " / " + clock(length)};
        }
        drawLines(lines, panel, 135.5f, 18, 56, 8.7f, pose, buffers, font, now);
    }

    private static String clock(int seconds) {
        return seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60);
    }

    private static void drawLines(String[] lines, Panel panel, float u, float v, float widthPx, float lineSpacingPx,
                                  PoseStack pose, MultiBufferSource buffers, Font font, long now) {
        pose.pushPose();
        pose.translate(panel.x(u), panel.y(v), FACE_Z - 0.0015f);
        pose.mulPose(Axis.YP.rotationDegrees(180f));
        pose.scale(EAS_TEXT_SCALE, -EAS_TEXT_SCALE, EAS_TEXT_SCALE);
        float pxToBlock = 1 / 16f / 16f;
        int width = (int) (widthPx * pxToBlock / EAS_TEXT_SCALE);
        float spacing = lineSpacingPx * pxToBlock / EAS_TEXT_SCALE;
        Matrix4f matrix = pose.last().pose();
        for (int line = 0; line < lines.length; line++)
            font.drawInBatch(DeasDisplay.fit(font, lines[line], width, now), 0, line * spacing, EAS_LCD_TEXT, false, matrix, buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static final Map<Long, float[]> BALLISTICS = new HashMap<>();

    private static final float METER_FLOOR_DB = 42f;

    private static final float RELEASE_PER_SECOND = 0.8f;

    static float meterLevel(ServerRackBlockEntity rack, int slot, RackModule module, int channel) {
        float target = 0f;
        RackModule.Meter meter = module.syncedMeter();
        if (meter != null && rack.isPowered(slot)) {
            float[] level = GridAudioEngine.level(new PlayerKey(meter.sound(), meter.session(), meter.start()));
            if (level != null) {
                float rms = (channel == 0 ? level[0] : level[1]) * (channel == 0 ? meter.gainA() : meter.gainB());
                float db = 20f * (float) Math.log10(Math.max(rms, 1e-6f));
                target = Math.max(0f, Math.min(1f, (db + METER_FLOOR_DB) / METER_FLOOR_DB));
            }
        }
        long key = rack.getBlockPos().asLong() * 32 + slot * 2L + channel;
        long now = System.nanoTime();
        float[] state = BALLISTICS.computeIfAbsent(key, k -> new float[]{0f, now});
        float elapsed = Math.min(0.25f, (now - (long) state[1]) / 1e9f);
        if (elapsed < 0)
            elapsed = 0;
        state[0] = Math.max(target, state[0] - elapsed * RELEASE_PER_SECOND);
        state[1] = now;
        if (BALLISTICS.size() > 512)
            BALLISTICS.clear();
        return state[0];
    }

    private static void renderPowerAmpMeters(ServerRackBlockEntity rack, int slot, RackModule module, Panel panel, PoseStack pose, VertexConsumer quads) {
        for (int channel = 0; channel < 2; channel++) {
            double cx = channel == 0 ? 72 : 168;
            int lit = Math.round(meterLevel(rack, slot, module, channel) * 6);
            for (int i = 0; i < lit; i++) {
                float x = (float) (cx - 21 + i * 7.4);
                rect(pose, quads, panel, x, 98, x + 5.6f, 104, i < 4 ? METER_GREEN : i == 4 ? METER_AMBER : METER_RED, LED_Z);
            }
        }
    }

    private static void renderLineAmpLights(ServerRackBlockEntity rack, int slot, RackModule module, Panel panel, PoseStack pose, VertexConsumer quads) {
        var leds = ((CommercialAmpModule) module).panel();
        float level = meterLevel(rack, slot, module, 0);
        boolean clipping = module.syncedStatusKey().contains("clip");
        if (level > 0.08f || clipping)
            rect(pose, quads, panel, leds.signalX() - 2, leds.signalY() - 2, leds.signalX() + 2, leds.signalY() + 2,
                    clipping ? METER_RED : level > 0.9f ? METER_AMBER : METER_GREEN, LED_Z);
        if (module.syncedStatusKey().contains("protect"))
            rect(pose, quads, panel, leds.protectX() - 2, leds.protectY() - 2, leds.protectX() + 2, leds.protectY() + 2, METER_RED, LED_Z);
    }

    private static void renderDeas(ServerRackBlockEntity rack, int slot, DeasModule deas, Panel panel, PoseStack pose,
                                   VertexConsumer quads, MultiBufferSource buffers, Font font, long now) {
        if (rack.isPowered(slot))
            rect(pose, quads, panel, 22, 16, 26, 20, LED_AC, LED_Z);
        if (deas.isRunning()) {
            rect(pose, quads, panel, 22, 32, 26, 36, LED_OPERATING, LED_Z);
            boolean blink = deas.isBooting(now) && now % 20 < 10;
            if (blink)
                rect(pose, quads, panel, 22, 48, 26, 52, LED_AC, LED_Z);
            else if (!deas.isBooting(now) && rack.isPatched(slot))
                rect(pose, quads, panel, 22, 48, 26, 52, LED_POWER, LED_Z);
        }

        DeasDisplay.Frame frame = DeasDisplay.frame(deas, rack.getLevel(), now);
        if (frame.backlight()) {
            rect(pose, quads, panel, LCD_LEFT, LCD_TOP, LCD_RIGHT, LCD_BOTTOM, LCD_BACKLIGHT, FACE_Z);
            if (frame.progress() >= 0) {
                float top = LCD_TOP + 3 + 2 * 10.3f + 1;
                float right = LCD_LEFT + 4 + 56 * (float) frame.progress();
                rect(pose, quads, panel, LCD_LEFT + 4, top, LCD_LEFT + 60, top + 5, 0xFF9EA39D, FACE_Z - 0.0005f);
                rect(pose, quads, panel, LCD_LEFT + 4, top, right, top + 5, LCD_TEXT, FACE_Z - 0.001f);
            }
        }

        if (deas.isRunning() && !deas.isAlarm() && !deas.isBooting(now)) {
            int segments = 11;
            float level = Math.max(meterLevel(rack, slot, deas, 0), meterLevel(rack, slot, deas, 1));
            int lit = Math.round(level * segments);
            for (int i = 0; i < lit; i++) {
                float bottom = 78 - i * 6;
                rect(pose, quads, panel, 200, bottom - 4, 206, bottom, i >= segments - 2 ? METER_AMBER : METER_GREEN, FACE_Z);
            }
        }

        if (frame.backlight())
            renderText(frame, panel, pose, buffers, font, now);
    }

    private static void renderText(DeasDisplay.Frame frame, Panel panel, PoseStack pose, MultiBufferSource buffers, Font font, long now) {
        pose.pushPose();
        pose.translate(panel.x(LCD_LEFT + 4), panel.y(LCD_TOP + 3), FACE_Z - 0.0015f);
        pose.mulPose(Axis.YP.rotationDegrees(180f));
        pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
        int width = (int) ((LCD_RIGHT - LCD_LEFT - 8) / 16f / 16f / TEXT_SCALE);
        Matrix4f matrix = pose.last().pose();
        for (int line = 0; line < DeasDisplay.LINES; line++) {
            String text = frame.lines()[line];
            if (text.isEmpty())
                continue;
            float x = line == 2 && frame.progress() >= 0 ? width - font.width(text) : 0;
            font.drawInBatch(DeasDisplay.fit(font, text, width, now), x, line * LINE_SPACING, LCD_TEXT, false, matrix, buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    private static void rect(PoseStack pose, VertexConsumer quads, Panel panel, float u1, float v1, float u2, float v2, int color, float z) {
        Matrix4f m = pose.last().pose();
        float left = panel.x(u1), right = panel.x(u2), top = panel.y(v1), bottom = panel.y(v2);

        quads.addVertex(m, left, top, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(m, left, bottom, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(m, right, bottom, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(m, right, top, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }

    @Override
    public AABB getRenderBoundingBox(ServerRackBlockEntity rack) {
        return new AABB(rack.getBlockPos()).expandTowards(0, 1, 0);
    }
}
