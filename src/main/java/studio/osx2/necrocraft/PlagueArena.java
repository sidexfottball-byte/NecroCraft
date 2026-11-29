package studio.osx2.necrocraft;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Shared coordinates for generation, the acid pit and the wall encounter. */
final class PlagueArena {
    static final int CENTER=34, RADIUS=21, FLOOR=3, WALL_X=25, WALL_Y=11, WALL_SHIFT=10;
    static final String WALL_BROOD="necrocraft.plague_wall_brood";
    final BlockPos home;
    final EnumFacing forward;
    PlagueArena(BlockPos home, EnumFacing forward) { this.home=home; this.forward=forward; }

    static boolean circle(int x,int dz) { return x*x+dz*dz<=RADIUS*RADIUS; }
    static boolean bridge(int x,int dz) { return Math.abs(x)<=4 && dz<0 && dz>=-CENTER; }
    static boolean deck(int x,int dz) { return circle(x,dz) || bridge(x,dz); }
    static boolean rim(int x,int dz) {
        return deck(x,dz) && (!deck(x-1,dz)||!deck(x+1,dz)||!deck(x,dz-1)||!deck(x,dz+1));
    }
    static boolean anchor(int x,int dz) {
        return dz+CENTER>FLOOR && rim(x,dz) && ((x+dz+CENTER)&3)!=0 && Math.floorMod(2*x+dz,3)==0;
    }
    BlockPos at(int x,int y,int dz) { return home.offset(forward,dz).offset(forward.rotateY(),x).up(y-(FLOOR+1)); }
    Vec3d feet(int x,int y,int dz) { return new Vec3d(at(x,y,dz)).addVector(.5,0,.5); }
    Vec3d wall(int sign) { return feet(WALL_X,WALL_Y,sign*WALL_SHIFT); }
    boolean anchor(BlockPos pos) {
        BlockPos d=pos.subtract(home);
        EnumFacing right=forward.rotateY();
        return d.getY()==-1 && anchor(d.getX()*right.getFrontOffsetX()+d.getZ()*right.getFrontOffsetZ(),
                d.getX()*forward.getFrontOffsetX()+d.getZ()*forward.getFrontOffsetZ());
    }
    boolean pit(BlockPos pos) {
        BlockPos d=pos.subtract(home);
        int y=d.getY()+FLOOR+1;
        int dz=d.getX()*forward.getFrontOffsetX()+d.getZ()*forward.getFrontOffsetZ();
        EnumFacing right=forward.rotateY();
        int x=d.getX()*right.getFrontOffsetX()+d.getZ()*right.getFrontOffsetZ();
        return y>=1 && y<=FLOOR+2 && Math.abs(x)<30 && dz>-CENTER && dz<33 && !deck(x,dz);
    }
    Vec3d inside(Vec3d p,double radius) {
        double dx=p.x-(home.getX()+.5), dz=p.z-(home.getZ()+.5), d=Math.hypot(dx,dz);
        if (d<=radius) return p;
        return new Vec3d(home.getX()+.5+dx*radius/d,p.y,home.getZ()+.5+dz*radius/d);
    }
    static double ease(double x) { x=Math.max(0,Math.min(1,x)); return x*x*(3-2*x); }
    static Vec3d flight(Vec3d from,Vec3d to,double t,double lift) {
        double u=ease(t), a=Math.sin(Math.PI*u);
        return from.add(to.subtract(from).scale(u)).addVector(0,lift*a,0);
    }
}
