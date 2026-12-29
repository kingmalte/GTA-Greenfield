package streetlife.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Finds where something can stand. The city data gives heights only roughly. */
public final class Ground {
    private static final int REACH = 12;

    private Ground() {}

    /** The floor nearest to {@code y} with two free blocks above it, else the surface. The chunk has to be loaded. */
    public static Vec3 at(ServerLevel level, double x, double y, double z) {
        for (int d = 0; d <= REACH; d++) {
            for (int s = d == 0 ? 1 : -1; s <= 1; s += 2) {
                double floor = floor(level, BlockPos.containing(x, Mth.floor(y) + d * s, z));
                if (!Double.isNaN(floor)) return new Vec3(x, floor, z);
            }
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, top, z);
    }

    public static Vec3 at(ServerLevel level, Vec3 p) {
        return at(level, p.x, p.y, p.z);
    }

    /** The height of the floor at the feet position {@code feet}, or NaN if nobody can stand there. */
    private static double floor(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        VoxelShape in = level.getBlockState(feet).getCollisionShape(level, feet);
        if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return Double.NaN;
        if (!level.getFluidState(feet).isEmpty()) return Double.NaN;
        // A slab, a carpet or a path in the feet block is the floor itself.
        if (!in.isEmpty()) return in.max(net.minecraft.core.Direction.Axis.Y) <= 0.5 ? feet.getY() + in.max(net.minecraft.core.Direction.Axis.Y) : Double.NaN;
        BlockState state = level.getBlockState(below);
        VoxelShape shape = state.getCollisionShape(level, below);
        if (shape.isEmpty()) return Double.NaN;
        double top = shape.max(net.minecraft.core.Direction.Axis.Y);
        return top > 1 ? Double.NaN : below.getY() + top;
    }

    public static boolean loaded(ServerLevel level, Vec3 p) {
        return level.isPositionEntityTicking(BlockPos.containing(p));
    }

    public static boolean outdoors(ServerLevel level, Vec3 p) {
        return level.canSeeSky(BlockPos.containing(p.x, p.y + 1, p.z));
    }
}
