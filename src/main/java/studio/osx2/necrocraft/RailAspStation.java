package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The public metro arena, not the summoned companion. Shared server/client footprints. */
public final class RailAspStation {
    public static final int LINE_WARN=27, ECHO_WARN=31, SETTLE=7, OPEN_SHORT=35, OPEN_CLEAN=56;
    public static final double LINE_SPEED=1.38, ECHO_SPEED=1.12, ECHO_RADIUS=15.2;
    public static final double HEAD_SIDE=3.95;
    public static final double LINE_OUTER=9.30, LINE_INNER=-1.52, FLOOR=GateRules.FLOOR+1;
    public static final double ECHO_RAY_Y=FLOOR+1.12, ECHO_JUMP=.78;
    private static final double[] WEST_GAPS={61,82.5,105};
    private static final double[] EAST_GAPS={67,91.5,104};

    private RailAspStation(){}

    public static double centre(double x){return GateRules.instanceAt(x)*(double)GateRules.SPACING+.5;}
    public static double lineMin(double centre,int side){return centre+(side>0?LINE_INNER:-LINE_OUTER);}
    public static double lineMax(double centre,int side){return centre+(side>0?LINE_OUTER:-LINE_INNER);}
    public static double lineFront(double age,double reach){return MathHelper.clamp((age-LINE_WARN)*LINE_SPEED,0,reach);}
    public static double echoFront(double age){return MathHelper.clamp((age-ECHO_WARN)*ECHO_SPEED,0,ECHO_RADIUS);}

    /** Actual wagon collision, not a dot-product test on the boss's facing. */
    public static double echoCut(World world,double x,double z,double tx,double tz) {
        Vec3d from=new Vec3d(x,ECHO_RAY_Y,z),end=new Vec3d(tx,ECHO_RAY_Y,tz);
        RayTraceResult ray=world.rayTraceBlocks(from,end,false,true,false);
        return ray==null?from.distanceTo(end):Math.max(0,from.distanceTo(ray.hitVec)-.08);
    }

    public static boolean cover(World world,double x,double z,double tx,double tz) {
        return echoCut(world,x,z,tx,tz)+.02<Math.hypot(tx-x,tz-z);
    }

    public static boolean lineBlocked(World w,double x,double start,double z) {
        return w.rayTraceBlocks(new Vec3d(x,FLOOR+.32,start),new Vec3d(x,FLOOR+.32,z),
                false,true,false)!=null;
    }

    /** Mostly y=65 in the track bed; the outside passenger platforms are a block higher. */
    public static double deck(World w,double x,double z) {
        BlockPos at=new BlockPos(x,FLOOR,z);
        IBlockState state=w.getBlockState(at);
        AxisAlignedBB shape=state.getCollisionBoundingBox(w,at);
        return shape==null?FLOOR:FLOOR+Math.min(1,shape.maxY);
    }

    static double gap(double headZ,double fighterZ,int side) {
        double best=fighterZ,score=Double.POSITIVE_INFINITY;
        for(double z:side<0?WEST_GAPS:EAST_GAPS) {
            double cost=Math.abs(z-fighterZ)+.42*Math.abs(z-headZ);
            if(cost<score){score=cost;best=z;}
        }
        return best;
    }
}
