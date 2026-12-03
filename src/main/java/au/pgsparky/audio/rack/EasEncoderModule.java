package au.pgsparky.audio.rack;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.content.ModContent;
import au.pgsparky.audio.eas.EasEvent;
import au.pgsparky.audio.eas.EasMessage;
import au.pgsparky.audio.eas.WarningNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class EasEncoderModule extends RackModule {
    public static final int ADD_AREA = 0;
    public static final int REMOVE_AREA = 1;
    public static final int ISSUE = 2;
    public static final int CANCEL = 3;
    public static final int TOGGLE_AUTO = 4;

    public static final List<EasEvent> ISSUABLE = List.of(EasEvent.TOR, EasEvent.SVR, EasEvent.FFW, EasEvent.WSW, EasEvent.RWT);

    public record AreaView(int id, String name, int x, int z, int radius, String warning) {}

    public static final TicketController TICKETS = new TicketController(GridAudio.id("eas_encoder"), (level, helper) -> {
        for (BlockPos owner : List.copyOf(helper.getBlockTickets().keySet()))
            if (!level.getBlockState(owner).is(ModContent.SERVER_RACK.get()))
                helper.removeAllTickets(owner);
    });

    private boolean powered;
    private boolean forced;
    private boolean synced;
    @Nullable private BlockPos ticketOwner;
    @Nullable private WarningNetwork network;
    private List<AreaView> view = List.of();
    private boolean viewAuto = true;

    public EasEncoderModule() {
        super(ModuleType.EAS_ENCODER);
    }

    @Override
    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean nowPowered) {
        powered = nowPowered;
        network = WarningNetwork.get(level);
        if (powered)
            network.stationTick(level);
        setForced(level, rack.getBlockPos(), powered);
    }

    private void setForced(ServerLevel level, BlockPos rackPos, boolean on) {
        if (forced == on && synced)
            return;
        synced = true;
        BlockPos owner = on ? rackPos.immutable() : ticketOwner;
        if (owner != null) {
            ChunkPos chunk = new ChunkPos(owner);
            TICKETS.forceChunk(level, owner, chunk.x, chunk.z, on, true);
        }
        forced = on;
        ticketOwner = on ? owner : null;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server)
            setForced(server, pos, false);
    }

    @EventBusSubscriber(modid = GridAudio.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Tickets {
        @SubscribeEvent
        public static void register(RegisterTicketControllersEvent event) {
            event.register(TICKETS);
        }

        private Tickets() {}
    }

    public Component handle(ServerLevel level, int op, int areaId, int value, int x, int z, String name) {
        WarningNetwork net = WarningNetwork.get(level);
        switch (op) {
            case ADD_AREA -> {
                if (WarningNetwork.cleanName(name).isEmpty())
                    return Component.translatable("gridaudio.eas_encoder.bad_name");
                WarningNetwork.Area area = net.addArea(name, x, z, value);
                return area == null ? Component.translatable("gridaudio.eas_encoder.full")
                        : Component.translatable("gridaudio.eas_encoder.added", area.name(), area.radius());
            }
            case REMOVE_AREA -> {
                WarningNetwork.Area area = net.area(areaId);
                if (area != null && net.removeArea(areaId))
                    return Component.translatable("gridaudio.eas_encoder.removed", area.name());
            }
            case ISSUE -> {
                if (!powered)
                    return Component.translatable("gridaudio.eas_encoder.offline");
                EasEvent event = value >= 0 && value < ISSUABLE.size() ? ISSUABLE.get(value) : null;
                WarningNetwork.Warning warning = event == null ? null : net.issue(level, areaId, event);
                if (warning != null)
                    return Component.translatable("gridaudio.eas_encoder.issued", warning.message().headline());
            }
            case CANCEL -> {
                WarningNetwork.Area area = net.area(areaId);
                if (area != null && net.cancel(areaId))
                    return Component.translatable("gridaudio.eas_encoder.cancelled", area.name());
            }
            case TOGGLE_AUTO -> {
                net.setAutoWeather(!net.autoWeather());
                return Component.translatable(net.autoWeather() ? "gridaudio.eas_encoder.auto_on" : "gridaudio.eas_encoder.auto_off");
            }
            default -> {
            }
        }
        return Component.empty();
    }

    public List<AreaView> areas() {
        return view;
    }

    public boolean autoWeather() {
        return viewAuto;
    }

    public boolean isHoldingChunk() {
        return forced;
    }

    public boolean isPowered() {
        return powered;
    }

    @Override
    protected String statusKey() {
        if (!powered)
            return "gridaudio.eas_encoder.status.offline";
        return "gridaudio.eas_encoder.status.online";
    }

    @Override
    protected int[] statusArgs() {
        if (network == null)
            return new int[]{0, 0, 0};
        return new int[]{network.areas().size(), network.warningCount(), network.revision()};
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Powered", powered);
        if (network == null)
            return;
        ListTag list = new ListTag();
        for (WarningNetwork.Area area : network.areas()) {
            CompoundTag a = new CompoundTag();
            a.putInt("Id", area.id());
            a.putString("Name", area.name());
            a.putInt("X", area.x());
            a.putInt("Z", area.z());
            a.putInt("Radius", area.radius());
            WarningNetwork.Warning warning = network.warning(area.id());
            if (warning != null)
                a.putString("Warning", warning.message().sound().toString());
            list.add(a);
        }
        tag.put("View", list);
        tag.putBoolean("Auto", network.autoWeather());
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        powered = tag.getBoolean("Powered");
        List<AreaView> areas = new ArrayList<>();
        for (Tag t : tag.getList("View", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            EasMessage warning = EasMessage.parse(ResourceLocation.tryParse(a.getString("Warning")));
            areas.add(new AreaView(a.getInt("Id"), a.getString("Name"), a.getInt("X"), a.getInt("Z"), a.getInt("Radius"),
                    warning == null ? "" : warning.event().title()));
        }
        view = List.copyOf(areas);
        viewAuto = !tag.contains("Auto") || tag.getBoolean("Auto");
    }
}
