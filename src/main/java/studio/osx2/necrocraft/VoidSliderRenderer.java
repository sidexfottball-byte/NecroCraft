package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.animation.FastTESR;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Render with the original baked geometry in a single Forge batch. */
@Mod.EventBusSubscriber(value=Side.CLIENT,modid=NecroCraft.ID)
public final class VoidSliderRenderer extends FastTESR<VoidRelics.MotionTile> {
    @SubscribeEvent public static void register(ModelRegistryEvent e){
        ClientRegistry.bindTileEntitySpecialRenderer(VoidRelics.MotionTile.class,new VoidSliderRenderer());
    }
    private static final Map<BlockPos,Slide> slides=new HashMap<>();
    private static java.lang.ref.WeakReference<World> scene=new java.lang.ref.WeakReference<>(null);
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    private static final class Slide {
        final double start, duration, distance;
        final EnumFacing axis;
        Slide(double now,double ticks,double length,EnumFacing axis){
            start=now;duration=ticks;distance=length;this.axis=axis;
        }
        double remaining(double now){
            double t=clamp((now-start)/duration);
            return distance*(1-t*t*(3-2*t));
        }
    }
    static void begin(World w,BlockPos origin,int kind,int arg){
        if(w!=scene.get()){slides.clear();scene=new java.lang.ref.WeakReference<>(w);}
        EnumFacing f=EnumFacing.getHorizontal(arg>>6),right=f.rotateY();
        double now=w.getTotalWorldTime()+Minecraft.getMinecraft().getRenderPartialTicks();
        slides.values().removeIf(s->now-s.start>8);
        int delta=(arg&63)-32;
        boolean ghost=kind==195,channel=kind==191;
        int depth=channel?0:ghost?0:21-2*(kind-192);
        BlockPos center=channel?origin.offset(right,-6):origin.offset(f,depth);
        EnumFacing axis=ghost?f:right;
        Slide previous=slides.get(center);
        double length=delta+(previous==null?0:previous.remaining(now));
        Slide s=new Slide(now,ghost?2:Math.abs(delta)>2?5:3,length,axis);
        int width=channel?6:ghost?0:12;
        int bottom=channel?-2:ghost?0:kind==192?11:kind==193?7:3;
        int top=channel?-1:ghost?1:kind==192?18:kind==193?11:6;
        int half=channel?3:0;
        slides.put(center,s);
        for(int x=-width;x<=width;x++)for(int z=-half;z<=half;z++)for(int y=bottom;y<=top;y++)
            slides.put(center.offset(right,x).offset(f,z).up(y),s);
    }
    @Override public void renderTileEntityFast(VoidRelics.MotionTile tile,double x,double y,double z,float partial,
                                                int destroy,float alpha,BufferBuilder buffer){
        World w=tile.getWorld();
        BlockPos p=tile.getPos();
        IBlockState state=w.getBlockState(p);
        if(!state.getBlock().hasTileEntity(state) || !state.getPropertyKeys().contains(BlockHorizontal.FACING))return;
        String id=state.getBlock().getRegistryName().getResourcePath();
        double now=w.getTotalWorldTime()+partial;
        double age=Math.max(0,now-tile.born);
        Slide s=w==scene.get()?slides.get(p):null;
        if(s!=null && now-s.start<=s.duration){
            double d=s.remaining(now);
            x-=d*s.axis.getFrontOffsetX();z-=d*s.axis.getFrontOffsetZ();
        }
        if(id.equals("weave_crest")){
            EnumFacing r=state.getValue(BlockHorizontal.FACING).rotateY();
            double d=2*(1-clamp(age/2));
            x-=d*r.getFrontOffsetX();z-=d*r.getFrontOffsetZ();
        }
        boolean water=id.equals("v5_stream"),fall=id.equals("v5_spill");
        if(water)y+=.022*Math.sin(now*.31+.9*(p.getX()+p.getZ()));
        BlockRendererDispatcher blocks=Minecraft.getMinecraft().getBlockRendererDispatcher();
        int first=buffer.getVertexCount();
        buffer.setTranslation(x-p.getX(),y-p.getY(),z-p.getZ());
        try{
            blocks.getBlockModelRenderer().renderModelFlat(w,blocks.getModelForState(state),state,p,buffer,false,0L);
        }finally{buffer.setTranslation(0,0,0);}
        if((water||fall)&&age<2){
            EnumFacing dir=fall?EnumFacing.DOWN:state.getValue(BlockHorizontal.FACING);
            int axis=fall?1:dir.getFrontOffsetX()!=0?0:2;
            double near=(axis==0?x:axis==1?y:z)+(dir.getAxisDirection()==EnumFacing.AxisDirection.NEGATIVE?1:0);
            int stride=buffer.getVertexFormat().getNextOffset();
            java.nio.ByteBuffer bytes=buffer.getByteBuffer();
            for(int i=first;i<buffer.getVertexCount();i++){
                int k=i*stride+axis*4;
                bytes.putFloat(k,(float)(near+(bytes.getFloat(k)-near)*clamp(age/2)));
            }
        }
    }
}
