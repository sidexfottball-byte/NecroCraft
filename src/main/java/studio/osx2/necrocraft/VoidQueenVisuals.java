package studio.osx2.necrocraft;

import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;

/** Legacy queen effects retain the same event points, but the Void variant uses original art. */
public final class VoidQueenVisuals {
    private VoidQueenVisuals(){}
    public static void impact(WorldServer w,EnumParticleTypes vanilla,
        double x,double y,double z,int count,double spreadX,double spreadY,double spreadZ,double speed,int[] args,
        EntitySpiderQueen queen){
        if(queen.variant()!=QueenVariant.VOID){
            w.spawnParticle(vanilla,x,y,z,count,spreadX,spreadY,spreadZ,speed,args);
            return;
        }
        int style=18;
        if(vanilla==EnumParticleTypes.PORTAL || vanilla==EnumParticleTypes.SMOKE_NORMAL || vanilla==EnumParticleTypes.SMOKE_LARGE)
            style=19;
        else if(vanilla==EnumParticleTypes.EXPLOSION_NORMAL || vanilla==EnumParticleTypes.CLOUD || vanilla==EnumParticleTypes.CRIT)
            style=16;
        int n=Math.min(style==19?2:24,Math.max(1,count));
        double spread=Math.max(Math.abs(spreadX),Math.max(Math.abs(spreadY),Math.abs(spreadZ)));
        VoidGuardianFx.emit(w,style,x,y,z,n,Math.min(style==19?.55:1.55,spread));
    }
}
