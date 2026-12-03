package au.pgsparky.audio.content;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class PaSpeakerBlock extends RackUnitBlock implements IBE<PaSpeakerBlockEntity> {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4, 3, 14, 7, 6, 16).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 9, 3, 14, 12, 6, 16).withColor(IDecoratedTerminal.GRAY)
    };

    public PaSpeakerBlock(Properties properties) {
        super(properties, FULL, TERMINALS);
    }

    @Override
    protected boolean isSignalTerminal(int terminal) {
        return false;
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return stack.is(ModContent.SPEAKER_WIRE.get());
    }

    @Override
    public Class<PaSpeakerBlockEntity> getBlockEntityClass() {
        return PaSpeakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PaSpeakerBlockEntity> getBlockEntityType() {
        return ModContent.PA_SPEAKER_BE.get();
    }
}
