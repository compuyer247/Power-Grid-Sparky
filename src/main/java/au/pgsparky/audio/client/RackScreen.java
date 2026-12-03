package au.pgsparky.audio.client;

import au.pgsparky.audio.rack.AmpModule;
import au.pgsparky.audio.eas.EasEvent;
import au.pgsparky.audio.eas.WarningNetwork;
import au.pgsparky.audio.rack.DeasModule;
import au.pgsparky.audio.rack.EasEncoderAction;
import au.pgsparky.audio.rack.EasEncoderModule;
import net.minecraft.client.gui.components.EditBox;
import java.util.List;
import au.pgsparky.audio.rack.EasModule;
import au.pgsparky.audio.rack.MixerModule;
import au.pgsparky.audio.rack.PlayerModule;
import au.pgsparky.audio.rack.PowerAmpModule;
import au.pgsparky.audio.rack.RackAction;
import au.pgsparky.audio.rack.RackModule;
import au.pgsparky.audio.rack.ServerRackBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class RackScreen extends Screen {
    private static final int WIDTH = 348;
    private static final int HEIGHT = 216;
    private static final int LIST_WIDTH = 132;
    private static final int ROW = 22;
    private static final int OUTPUTS_PAGE = -2;
    private static final int DEAS_CONTROLS_Y = 95;

    private final BlockPos pos;
    private int selected;

    private int encoderArea;
    private int encoderEvent;
    private String encoderName = "";
    private String encoderX = "";
    private String encoderZ = "";
    private String encoderRadius = "64";
    private int lastConfig;
    private int left;
    private int top;
    private int controlX;
    private int controlWidth;

    public RackScreen(BlockPos pos, int slot) {
        super(Component.translatable("block.pgsparky.server_rack"));
        this.pos = pos;
        this.selected = slot;
    }

    @Nullable
    private ServerRackBlockEntity rack() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockEntity(pos) instanceof ServerRackBlockEntity found ? found : null;
    }

    private void send(int action, int slot, int arg, int value) {
        PacketDistributor.sendToServer(new RackAction(pos, action, slot, arg, value));
    }

    @Override
    protected void init() {
        ServerRackBlockEntity rack = rack();
        if (rack == null)
            return;
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        controlX = left + LIST_WIDTH + 18;
        controlWidth = WIDTH - LIST_WIDTH - 26;
        lastConfig = rack.configHash();
        if (selected != OUTPUTS_PAGE) {
            int occupant = rack.occupantOf(selected);
            selected = occupant == ServerRackBlockEntity.NONE ? selected : occupant;
        }

        for (int slot = 0; slot < ServerRackBlockEntity.SLOTS; slot++) {
            int occupant = rack.occupantOf(slot);
            if (occupant != ServerRackBlockEntity.NONE && occupant != slot)
                continue;
            RackModule module = rack.module(slot);
            int units = module == null ? 1 : module.type().units();
            Component label = module == null
                    ? Component.translatable("gridaudio.rack.empty_slot", slot + 1)
                    : Component.translatable("gridaudio.rack.at_slot", slot + 1, ServerRackBlockEntity.moduleName(module.type()));
            int target = slot;
            Button button = Button.builder(label, b -> select(target))
                    .bounds(left + 8, top + 22 + slot * 20, LIST_WIDTH, units * 20 - 2).build();
            button.active = module != null && selected != slot;
            addRenderableWidget(button);
        }
        Button outputs = Button.builder(Component.translatable("gridaudio.rack.outputs"), b -> select(OUTPUTS_PAGE))
                .bounds(left + 8, top + 22 + ServerRackBlockEntity.SLOTS * 20, LIST_WIDTH, 18).build();
        outputs.active = selected != OUTPUTS_PAGE;
        addRenderableWidget(outputs);

        if (selected == OUTPUTS_PAGE)
            outputControls(rack);
        else if (rack.module(selected) != null)
            moduleControls(rack, rack.module(selected));
    }

    private void select(int slot) {
        selected = slot;
        rebuildWidgets();
    }

    private void outputControls(ServerRackBlockEntity rack) {
        for (int i = 0; i < ServerRackBlockEntity.OUTPUTS; i++) {
            int output = i;
            Component label = Component.translatable("gridaudio.rack.output", i + 1, rack.routeName(rack.outputRoute(i)));
            addRenderableWidget(Button.builder(label, b -> send(RackAction.OUTPUT_ROUTE, output, 0, 1))
                    .bounds(controlX, rowY(i), controlWidth, 20).build());
        }
    }

    private void moduleControls(ServerRackBlockEntity rack, RackModule module) {
        int row = 0;
        if (module instanceof PlayerModule player) {
            Button eject = Button.builder(Component.translatable("gridaudio.rack.eject_disc"),
                    b -> send(RackAction.EJECT_DISC, selected, 0, 0)).bounds(controlX, rowY(row++), controlWidth, 20).build();
            eject.active = player.hasDisc();
            addRenderableWidget(eject);
        } else if (module instanceof MixerModule mixer) {
            for (int channel = 0; channel < MixerModule.CHANNELS; channel++) {
                Component input = Component.translatable("gridaudio.rack.channel_input", channel + 1, rack.sourceName(mixer.input(channel)));
                int ch = channel;
                addRenderableWidget(Button.builder(input, b -> send(RackAction.AUDIO_INPUT, selected, ch, 1))
                        .bounds(controlX, rowY(row), controlWidth - 76, 20).build());
                stepper(row++, mixer.faderPercent(channel), RackAction.FADER, channel);
            }

            addRenderableWidget(Button.builder(Component.translatable("gridaudio.rack.eas_input", rack.sourceName(mixer.easInput())),
                    b -> send(RackAction.AUDIO_INPUT, selected, MixerModule.EAS_CHANNEL, 1))
                    .bounds(controlX, rowY(row), controlWidth - 76, 20).build());
            stepper(row++, mixer.easLevel(), RackAction.FADER, MixerModule.EAS_CHANNEL);
        } else if (module instanceof AmpModule amp) {
            addRenderableWidget(Button.builder(Component.translatable("gridaudio.rack.input", rack.sourceName(amp.audioIn())),
                    b -> send(RackAction.AUDIO_INPUT, selected, 0, 1)).bounds(controlX, rowY(row++), controlWidth, 20).build());
            for (int channel = 0; channel < amp.channels(); channel++) {
                String key = amp.channels() == 1 ? "gridaudio.rack.gain" : channel == 0 ? "gridaudio.rack.gain_a" : "gridaudio.rack.gain_b";
                addRenderableWidget(Button.builder(Component.translatable(key), b -> {
                }).bounds(controlX, rowY(row), controlWidth - 76, 20).build()).active = false;
                stepper(row++, amp.gainPercent(channel), RackAction.GAIN, channel);
            }
            if (amp instanceof PowerAmpModule power) {
                Component mode = Component.translatable(power.isMono() ? "gridaudio.power_amp.mode.mono" : "gridaudio.power_amp.mode.stereo");
                addRenderableWidget(Button.builder(Component.translatable("gridaudio.rack.mode", mode),
                        b -> send(RackAction.TOGGLE_MONO, selected, 0, 0)).bounds(controlX, rowY(row++), controlWidth, 20).build());
            }
        } else if (module instanceof DeasModule deas) {
            deasControls(deas);
        } else if (module instanceof EasModule eas) {
            addRenderableWidget(Button.builder(Component.translatable(eas.alert() == null ? "gridaudio.rack.eas_test" : "gridaudio.rack.eas_ack"),
                    b -> send(RackAction.EAS_BUTTON, selected, 0, 0)).bounds(controlX, rowY(row++), controlWidth, 20).build());
            addRenderableWidget(Button.builder(Component.translatable(eas.isWeatherOff() ? "gridaudio.rack.weather_off" : "gridaudio.rack.weather_on"),
                    b -> send(RackAction.EAS_WEATHER, selected, 0, 0)).bounds(controlX, rowY(row++), controlWidth, 20).build());
        } else if (module instanceof EasEncoderModule encoder) {
            encoderControls(encoder);
        } else if (module instanceof au.pgsparky.audio.rack.UpsModule) {
            upsControls(rack);
        }
        addRenderableWidget(Button.builder(Component.translatable("gridaudio.rack.remove"),
                b -> send(RackAction.EJECT_MODULE, selected, 0, 0)).bounds(controlX, top + HEIGHT - 28, controlWidth, 20).build());
    }

    private void sendEncoder(int op, int area, int value, int x, int z, String name) {
        PacketDistributor.sendToServer(new EasEncoderAction(pos, selected, op, area, value, x, z, name));
    }

    private void encoderControls(EasEncoderModule encoder) {
        List<EasEncoderModule.AreaView> areas = encoder.areas();
        if (!areas.isEmpty())
            encoderArea = Math.floorMod(encoderArea, areas.size());
        EasEncoderModule.AreaView area = areas.isEmpty() ? null : areas.get(encoderArea);
        int w = controlWidth;

        Button previous = Button.builder(Component.literal("<"), b -> { encoderArea--; rebuildWidgets(); })
                .bounds(controlX, rowY(0), 18, 20).build();
        Button next = Button.builder(Component.literal(">"), b -> { encoderArea++; rebuildWidgets(); })
                .bounds(controlX + w - 18, rowY(0), 18, 20).build();
        previous.active = next.active = areas.size() > 1;
        addRenderableWidget(previous);
        addRenderableWidget(next);
        Component label = area == null ? Component.translatable("gridaudio.eas_encoder.no_areas")
                : area.warning().isEmpty() ? Component.translatable("gridaudio.eas_encoder.area", area.name(), area.radius())
                : Component.translatable("gridaudio.eas_encoder.area_warning", area.name(), area.warning());
        addRenderableWidget(Button.builder(label, b -> {
        }).bounds(controlX + 20, rowY(0), w - 40, 20).build()).active = false;

        int small = 40;
        EasEvent event = EasEncoderModule.ISSUABLE.get(Math.floorMod(encoderEvent, EasEncoderModule.ISSUABLE.size()));
        addRenderableWidget(Button.builder(Component.literal(event.title()), b -> { encoderEvent++; rebuildWidgets(); })
                .bounds(controlX, rowY(1), w - 2 * small - 4, 20).build());
        Button issue = Button.builder(Component.translatable("gridaudio.eas_encoder.issue"),
                b -> sendEncoder(EasEncoderModule.ISSUE, area.id(), Math.floorMod(encoderEvent, EasEncoderModule.ISSUABLE.size()), 0, 0, ""))
                .bounds(controlX + w - 2 * small - 2, rowY(1), small, 20).build();
        Button cancel = Button.builder(Component.translatable("gridaudio.eas_encoder.cancel"),
                b -> sendEncoder(EasEncoderModule.CANCEL, area.id(), 0, 0, 0, ""))
                .bounds(controlX + w - small, rowY(1), small, 20).build();
        issue.active = area != null && encoder.isPowered();
        cancel.active = area != null && !area.warning().isEmpty();
        addRenderableWidget(issue);
        addRenderableWidget(cancel);

        int half = (w - 4) / 2;
        Button remove = Button.builder(Component.translatable("gridaudio.eas_encoder.remove_area"),
                b -> sendEncoder(EasEncoderModule.REMOVE_AREA, area.id(), 0, 0, 0, "")).bounds(controlX, rowY(2), half, 20).build();
        remove.active = area != null;
        addRenderableWidget(remove);
        addRenderableWidget(Button.builder(Component.translatable("gridaudio.eas_encoder.auto",
                        Component.translatable(encoder.autoWeather() ? "gridaudio.eas_encoder.on" : "gridaudio.eas_encoder.off")),
                b -> sendEncoder(EasEncoderModule.TOGGLE_AUTO, 0, 0, 0, 0, "")).bounds(controlX + half + 4, rowY(2), half, 20).build());

        Minecraft mc = Minecraft.getInstance();
        if (encoderX.isEmpty() && mc.player != null) {
            encoderX = String.valueOf(mc.player.getBlockX());
            encoderZ = String.valueOf(mc.player.getBlockZ());
        }
        EditBox name = new EditBox(font, controlX + 1, rowY(3) + 1, w - 2, 18, Component.translatable("gridaudio.eas_encoder.name_hint"));
        name.setMaxLength(WarningNetwork.MAX_NAME);
        name.setValue(encoderName);
        name.setHint(Component.translatable("gridaudio.eas_encoder.name_hint"));
        name.setResponder(text -> encoderName = text);
        addRenderableWidget(name);

        int box = 46;
        EditBox x = numberBox(rowY(4), controlX + 1, box, encoderX, "gridaudio.eas_encoder.x", text -> encoderX = text);
        EditBox z = numberBox(rowY(4), controlX + box + 4, box, encoderZ, "gridaudio.eas_encoder.z", text -> encoderZ = text);
        EditBox radius = numberBox(rowY(4), controlX + 2 * box + 7, 34, encoderRadius, "gridaudio.eas_encoder.radius", text -> encoderRadius = text);
        addRenderableWidget(x);
        addRenderableWidget(z);
        addRenderableWidget(radius);
        addRenderableWidget(Button.builder(Component.translatable("gridaudio.eas_encoder.add"), b -> {
            Integer ax = parse(encoderX), az = parse(encoderZ), ar = parse(encoderRadius);
            if (ax != null && az != null && ar != null) {
                sendEncoder(EasEncoderModule.ADD_AREA, 0, ar, ax, az, encoderName);
                encoderName = "";
            }
        }).bounds(controlX + 2 * box + 44, rowY(4), w - 2 * box - 44, 20).build());
    }

    private EditBox numberBox(int y, int x, int width, String value, String hint, java.util.function.Consumer<String> responder) {
        EditBox box = new EditBox(font, x, y + 1, width - 2, 18, Component.translatable(hint));
        box.setFilter(text -> text.matches("-?\\d{0,8}"));
        box.setValue(value);
        box.setHint(Component.translatable(hint));
        box.setResponder(responder);
        return box;
    }

    @Nullable
    private static Integer parse(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void deasButton(String label, DeasModule.Button button, int x, int y, int w) {
        addRenderableWidget(Button.builder(Component.translatable(label),
                b -> send(RackAction.DEAS_BUTTON, selected, button.ordinal(), 0)).bounds(x, y, w, 20).build());
    }

    private void deasControls(DeasModule deas) {
        int y = top + DEAS_CONTROLS_Y;
        int fifth = (controlWidth - 8) / 5;
        DeasModule.Button[] transport = {DeasModule.Button.POWER, DeasModule.Button.PREVIOUS, DeasModule.Button.PAUSE,
                DeasModule.Button.NEXT, DeasModule.Button.ANNOUNCE};
        String[] labels = {"gridaudio.deas.power", "gridaudio.deas.previous",
                deas.isPaused() ? "gridaudio.deas.play" : "gridaudio.deas.pause", "gridaudio.deas.next", "gridaudio.deas.ann"};
        for (int i = 0; i < transport.length; i++)
            deasButton(labels[i], transport[i], controlX + i * (fifth + 2), y, fifth);

        int half = (controlWidth - 4) / 2;
        y += ROW;
        deasButton("gridaudio.deas.volume_down", DeasModule.Button.VOLUME_DOWN, controlX, y, half / 2 - 1);
        deasButton("gridaudio.deas.volume_up", DeasModule.Button.VOLUME_UP, controlX + half / 2 + 1, y, half / 2 - 1);
        deasButton("gridaudio.deas.playlist_previous", DeasModule.Button.PLAYLIST_PREVIOUS, controlX + half + 4, y, half / 2 - 1);
        deasButton("gridaudio.deas.playlist_next", DeasModule.Button.PLAYLIST_NEXT, controlX + half + 5 + half / 2, y, half / 2 - 1);

        y += ROW;
        addRenderableWidget(Button.builder(Component.translatable(deas.loadsToAnnouncements()
                        ? "gridaudio.deas.load_announcements" : "gridaudio.deas.load_playlist", deas.playlistIndex() + 1),
                b -> send(RackAction.DEAS_BUTTON, selected, DeasModule.Button.LOAD_TARGET.ordinal(), 0))
                .bounds(controlX, y, half, 20).build());
        addRenderableWidget(Button.builder(deas.frequency() == 0 ? Component.translatable("gridaudio.deas.ann_off")
                        : Component.translatable("gridaudio.deas.ann_every", deas.frequency()),
                b -> send(RackAction.DEAS_BUTTON, selected, DeasModule.Button.ANNOUNCE_FREQUENCY.ordinal(), 0))
                .bounds(controlX + half + 4, y, half, 20).build());

        y += ROW;
        Button eject = Button.builder(Component.translatable("gridaudio.deas.eject"),
                b -> send(RackAction.DEAS_BUTTON, selected, DeasModule.Button.EJECT.ordinal(), 0))
                .bounds(controlX, y, controlWidth, 20).build();
        eject.active = deas.current() != null;
        addRenderableWidget(eject);
    }

    private void renderDeasLcd(GuiGraphics graphics, DeasModule deas) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        long now = mc.level.getGameTime();
        int x = controlX, y = top + 36, h = 54;
        DeasDisplay.Frame frame = DeasDisplay.frame(deas, mc.level, now);
        graphics.fill(x - 1, y - 1, x + controlWidth + 1, y + h + 1, 0xFF0B0C0D);
        graphics.fill(x, y, x + controlWidth, y + h, frame.backlight() ? 0xFFC4C9C3 : 0xFF3A3F3C);
        if (!frame.backlight())
            return;
        graphics.pose().pushPose();
        graphics.pose().translate(x + 3, y + 2, 0);
        graphics.pose().scale(0.8f, 0.8f, 1f);
        int width = (int) ((controlWidth - 6) / 0.8f);
        for (int line = 0; line < DeasDisplay.LINES; line++) {
            String text = frame.lines()[line];
            int textX = 0;
            if (line == 2 && frame.progress() >= 0) {
                int barWidth = width - font.width(text) - 6;
                graphics.fill(0, line * 10 + 1, barWidth, line * 10 + 7, 0xFF9EA39D);
                graphics.fill(0, line * 10 + 1, (int) (barWidth * frame.progress()), line * 10 + 7, 0xFF23272A);
                textX = width - font.width(text);
            }
            graphics.drawString(font, DeasDisplay.fit(font, text, width, now), textX, line * 10, 0xFF23272A, false);
        }
        graphics.pose().popPose();
    }

    private void stepper(int row, int percent, int action, int channel) {
        int x = controlX + controlWidth - 72;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> send(action, selected, channel, -1))
                .bounds(x, rowY(row), 18, 20).build());
        addRenderableWidget(Button.builder(Component.literal(percent + "%"), b -> {
        }).bounds(x + 19, rowY(row), 34, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> send(action, selected, channel, 1))
                .bounds(x + 54, rowY(row), 18, 20).build());
    }

    private void upsControls(ServerRackBlockEntity rack) {
        int row = 0;
        for (int slot = 0; slot < ServerRackBlockEntity.SLOTS; slot++) {
            RackModule other = rack.module(slot);
            if (other == null || other instanceof au.pgsparky.audio.rack.UpsModule)
                continue;
            int target = slot;
            Component label = Component.translatable(rack.isUpsBacked(slot) ? "gridaudio.rack.ups_backed" : "gridaudio.rack.ups_mains",
                    slot + 1, ServerRackBlockEntity.moduleName(other.type()));
            addRenderableWidget(Button.builder(label, b -> send(RackAction.UPS_BACKUP, target, 0, 0))
                    .bounds(controlX, top + 62 + row++ * 20, controlWidth, 18).build());
        }
    }

    private int rowY(int row) {
        return top + 62 + row * ROW;
    }

    @Override
    public void tick() {
        ServerRackBlockEntity rack = rack();
        if (rack == null) {
            onClose();
            return;
        }
        int config = rack.configHash();
        if (config != lastConfig)
            rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xF01B1D22);
        graphics.renderOutline(left, top, WIDTH, HEIGHT, 0xFFC98F35);
        graphics.fill(controlX - 8, top + 20, controlX - 7, top + HEIGHT - 6, 0xFF444852);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        ServerRackBlockEntity rack = rack();
        if (rack == null)
            return;
        graphics.drawString(font, title, left + 8, top + 7, 0xFFF2C75C);
        Component power = Component.translatable(!rack.isBusOn() ? "gridaudio.rack.power_off"
                : rack.isOnBattery() ? "gridaudio.rack.power_battery" : "gridaudio.rack.power_on");
        graphics.drawString(font, power, left + WIDTH - 8 - font.width(power), top + 7,
                !rack.isBusOn() ? 0xFFE05A50 : rack.isOnBattery() ? 0xFFF0AA28 : 0xFF58D880);

        Component heading;
        Component status = Component.empty();
        if (selected == OUTPUTS_PAGE) {
            heading = Component.translatable("gridaudio.rack.outputs");
            status = Component.translatable("gridaudio.rack.outputs_help");
        } else if (rack.module(selected) != null) {
            RackModule module = rack.module(selected);
            heading = ServerRackBlockEntity.moduleName(module.type());
            status = module.statusText();
        } else {
            heading = Component.translatable("gridaudio.rack.empty_slot", selected + 1);
            status = Component.translatable("gridaudio.rack.empty_help");
        }
        graphics.drawString(font, heading, controlX, top + 24, 0xFFFFFFFF);
        if (selected != OUTPUTS_PAGE && rack.module(selected) instanceof DeasModule deas)
            renderDeasLcd(graphics, deas);
        else
            graphics.drawWordWrap(font, status, controlX, top + 38, controlWidth, 0xFFB8BCC6);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
