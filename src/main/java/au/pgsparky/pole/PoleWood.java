package au.pgsparky.pole;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public enum PoleWood implements StringRepresentable {
    OAK("oak", "oak_log", "oak_log_top", "oak_planks", MapColor.WOOD, true, SoundType.WOOD),
    SPRUCE("spruce", "spruce_log", "spruce_log_top", "spruce_planks", MapColor.PODZOL, true, SoundType.WOOD),
    BIRCH("birch", "birch_log", "birch_log_top", "birch_planks", MapColor.SAND, true, SoundType.WOOD),
    JUNGLE("jungle", "jungle_log", "jungle_log_top", "jungle_planks", MapColor.DIRT, true, SoundType.WOOD),
    ACACIA("acacia", "acacia_log", "acacia_log_top", "acacia_planks", MapColor.COLOR_ORANGE, true, SoundType.WOOD),
    DARK_OAK("dark_oak", "dark_oak_log", "dark_oak_log_top", "dark_oak_planks", MapColor.COLOR_BROWN, true, SoundType.WOOD),
    MANGROVE("mangrove", "mangrove_log", "mangrove_log_top", "mangrove_planks", MapColor.COLOR_RED, true, SoundType.WOOD),
    CHERRY("cherry", "cherry_log", "cherry_log_top", "cherry_planks", MapColor.TERRACOTTA_WHITE, true, SoundType.CHERRY_WOOD),
    BAMBOO("bamboo", "bamboo_block", "bamboo_block_top", "bamboo_planks", MapColor.COLOR_YELLOW, true, SoundType.BAMBOO_WOOD),
    CRIMSON("crimson", "crimson_stem", "crimson_stem_top", "crimson_planks", MapColor.CRIMSON_STEM, false, SoundType.STEM),
    WARPED("warped", "warped_stem", "warped_stem_top", "warped_planks", MapColor.WARPED_STEM, false, SoundType.STEM);

    public final String name;

    public final String log;
    public final String logTop;
    public final String planks;
    public final MapColor mapColor;

    public final boolean flammable;
    public final SoundType sound;

    PoleWood(String name, String log, String logTop, String planks, MapColor mapColor, boolean flammable, SoundType sound) {
        this.name = name;
        this.log = log;
        this.logTop = logTop;
        this.planks = planks;
        this.mapColor = mapColor;
        this.flammable = flammable;
        this.sound = sound;
    }

    public String poleId() {
        return name + "_utility_pole";
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
