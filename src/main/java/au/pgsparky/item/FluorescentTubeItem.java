package au.pgsparky.item;

import au.pgsparky.tube.FluorescentTubeState;
import au.pgsparky.tube.TubeColors;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.light.bulb.IFixtureEntity;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulb;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulbState;

import java.util.List;

public class FluorescentTubeItem extends LightBulb {
    public static final float RATED_VOLTAGE = 120f;

    public static final float RATED_POWER = 12f;

    public static final float RATED_RESISTANCE = RATED_VOLTAGE * RATED_VOLTAGE / RATED_POWER;

    public static final String WEAR_TAG = "TubeWear";

    public FluorescentTubeItem(Item.Properties properties) {
        super(properties);

        this.R_min = RATED_RESISTANCE;
        this.R_max = RATED_RESISTANCE;
        this.T_max = 1450f;
        float dissipation = RATED_POWER / (1450f - ThermalBehaviour.STANDARD_TEMPERATURE);
        this.thermalProperties = new org.patryk3211.powergrid.electricity.light.bulb.ILightBulb.Properties(dissipation, 0.01f, 10000f);
        this.power = RATED_POWER;
        this.voltage = RATED_VOLTAGE;
        this.canBeDyed = false;
    }

    @Override
    public <F extends SmartBlockEntity & IFixtureEntity> LightBulbState createState(F fixture) {
        return new FluorescentTubeState(this, fixture);
    }

    @Override
    public boolean canBeDyed() {
        return false;
    }

    public static float getWear(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null)
            return -1;
        var tag = data.copyTag();
        return tag.contains(WEAR_TAG) ? tag.getFloat(WEAR_TAG) : -1;
    }

    public static void setWear(ItemStack stack, float wear) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putFloat(WEAR_TAG, wear));
    }

    @Override
    public Component getName(ItemStack stack) {
        var color = TubeColors.get(stack);
        return color == null ? super.getName(stack) : Component.translatable(getDescriptionId() + ".dyed",
                Component.translatable("color.minecraft." + color.getName()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        float wear = getWear(stack);
        String key;
        ChatFormatting color;
        if (wear < 0) {
            key = "new";
            color = ChatFormatting.GREEN;
        } else if (wear < 0.4f) {
            key = "used";
            color = ChatFormatting.GRAY;
        } else if (wear < 0.75f) {
            key = "worn";
            color = ChatFormatting.YELLOW;
        } else if (wear < 1f) {
            key = "flickery";
            color = ChatFormatting.GOLD;
        } else {
            key = "dead";
            color = ChatFormatting.RED;
        }
        tooltip.add(Component.translatable("tooltip.pgsparky.tube_condition",
                        Component.translatable("tooltip.pgsparky.tube_condition." + key).withStyle(color))
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
