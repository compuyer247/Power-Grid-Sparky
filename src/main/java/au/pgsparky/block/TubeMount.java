package au.pgsparky.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

public enum TubeMount implements StringRepresentable {
    CEILING("ceiling"),
    WALL_NEG("wall_neg"),
    WALL_POS("wall_pos"),
    UPRIGHT_NEG("upright_neg"),
    UPRIGHT_POS("upright_pos");

    public static final EnumProperty<TubeMount> PROPERTY = EnumProperty.create("mount", TubeMount.class);

    private final String name;

    TubeMount(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean onWall() {
        return this != CEILING;
    }

    public boolean upright() {
        return this == UPRIGHT_NEG || this == UPRIGHT_POS;
    }

    private boolean positive() {
        return this == WALL_POS || this == UPRIGHT_POS;
    }

    public static TubeMount of(BlockState state) {
        return state.hasProperty(PROPERTY) ? state.getValue(PROPERTY) : CEILING;
    }

    private static Direction.Axis other(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    public static Direction.Axis runAxis(BlockState state) {
        return of(state).upright() ? Direction.Axis.Y : state.getValue(HORIZONTAL_AXIS);
    }

    public static Direction back(BlockState state) {
        TubeMount mount = of(state);
        if (!mount.onWall())
            return Direction.UP;
        return Direction.fromAxisAndDirection(other(state.getValue(HORIZONTAL_AXIS)),
                mount.positive() ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
    }

    public static boolean sameRun(BlockState a, BlockState b) {
        return b.is(a.getBlock()) && a.getValue(HORIZONTAL_AXIS) == b.getValue(HORIZONTAL_AXIS) && of(a) == of(b);
    }

    public static BlockState onWall(BlockState state, Direction back, boolean upright) {
        boolean positive = back.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return state.setValue(HORIZONTAL_AXIS, other(back.getAxis()))
                .setValue(PROPERTY, upright ? positive ? UPRIGHT_POS : UPRIGHT_NEG : positive ? WALL_POS : WALL_NEG);
    }

    public static BlockState turned(BlockState state) {
        return onWall(state, back(state), !of(state).upright());
    }

    public static boolean joins(BlockState state, BlockGetter level, BlockPos pos) {
        Direction.Axis axis = runAxis(state);
        return sameRun(state, level.getBlockState(pos.relative(axis, -1))) || sameRun(state, level.getBlockState(pos.relative(axis, 1)));
    }

    @Nullable
    public static BlockState forWall(BlockState state, BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        BlockGetter level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos againstPos = pos.relative(face.getOpposite());
        BlockState against = level.getBlockState(againstPos);
        if (against.is(state.getBlock()) && of(against).onWall()) {
            if (face.getAxis() == back(against).getAxis())
                return null;
            return state.setValue(HORIZONTAL_AXIS, against.getValue(HORIZONTAL_AXIS)).setValue(PROPERTY, of(against));
        }
        if (face.getAxis().isVertical() || !against.isFaceSturdy(level, againstPos, face))
            return null;
        Player player = ctx.getPlayer();
        BlockState sideways = onWall(state, face.getOpposite(), false), upright = turned(sideways);
        if (player != null && player.isShiftKeyDown())
            return upright;
        return !joins(sideways, level, pos) && joins(upright, level, pos) ? upright : sideways;
    }

    public static float rz(BlockState state) {
        TubeMount mount = of(state);
        if (!mount.onWall() || mount.upright())
            return 0;

        boolean alongX = state.getValue(HORIZONTAL_AXIS) == Direction.Axis.X;
        return mount.positive() == alongX ? 90 : -90;
    }

    public static float rx(BlockState state) {
        return of(state).upright() ? -90 : 0;
    }

    public static float ry(BlockState state) {
        if (of(state).upright())

            return switch (back(state)) {
                case EAST -> -90;
                case SOUTH -> 180;
                case WEST -> 90;
                default -> 0;
            };
        return state.getValue(HORIZONTAL_AXIS) == Direction.Axis.X ? 90 : 0;
    }

    public static Vec3 rotate(BlockState state, Vec3 p) {
        double x = p.x - 0.5, y = p.y - 0.5, z = p.z - 0.5, t;
        double c = cos(rz(state)), s = sin(rz(state));
        t = x * c - y * s;
        y = x * s + y * c;
        x = t;
        c = cos(rx(state));
        s = sin(rx(state));
        t = y * c - z * s;
        z = y * s + z * c;
        y = t;
        c = cos(ry(state));
        s = sin(ry(state));
        t = x * c + z * s;
        z = -x * s + z * c;
        x = t;
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }

    private static double cos(float degrees) {
        return Math.round(Math.cos(Math.toRadians(degrees)));
    }

    private static double sin(float degrees) {
        return Math.round(Math.sin(Math.toRadians(degrees)));
    }

    public static VoxelShape rotate(BlockState state, VoxelShape shape) {
        VoxelShape[] result = {Shapes.empty()};
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            Vec3 a = rotate(state, new Vec3(x1, y1, z1)), b = rotate(state, new Vec3(x2, y2, z2));
            result[0] = Shapes.or(result[0], Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
                    Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)));
        });
        return result[0];
    }
}
