package au.pgsparky.block;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public record ModelTurn(int x, int y) {
    public static final ModelTurn NONE = new ModelTurn(0, 0);

    public Vec3 apply(Vec3 p) {
        return turnY(turnX(p.subtract(0.5, 0.5, 0.5), x), y).add(0.5, 0.5, 0.5);
    }

    public Vec3 undo(Vec3 p) {
        return turnX(turnY(p.subtract(0.5, 0.5, 0.5), -y), -x).add(0.5, 0.5, 0.5);
    }

    private static Vec3 turnX(Vec3 p, int degrees) {
        double c = cos(-degrees), s = sin(-degrees);
        return new Vec3(p.x, p.y * c - p.z * s, p.y * s + p.z * c);
    }

    private static Vec3 turnY(Vec3 p, int degrees) {
        double c = cos(-degrees), s = sin(-degrees);
        return new Vec3(p.x * c + p.z * s, p.y, -p.x * s + p.z * c);
    }

    private static double cos(int degrees) {
        return Math.round(Math.cos(Math.toRadians(degrees)));
    }

    private static double sin(int degrees) {
        return Math.round(Math.sin(Math.toRadians(degrees)));
    }

    public AABB apply(AABB box) {
        Vec3 a = apply(new Vec3(box.minX, box.minY, box.minZ)), b = apply(new Vec3(box.maxX, box.maxY, box.maxZ));
        return new AABB(a, b);
    }

    public VoxelShape apply(VoxelShape shape) {
        VoxelShape[] result = {Shapes.empty()};
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> result[0] = Shapes.or(result[0], Shapes.create(apply(new AABB(x1, y1, z1, x2, y2, z2)))));
        return result[0];
    }

    public TerminalBoundingBox apply(TerminalBoundingBox terminal) {
        if (terminal == null)
            return null;
        return new TerminalBoundingBox(terminal.getName(), apply(terminal.getOutline())).withColor(terminal.getColor());
    }
}
