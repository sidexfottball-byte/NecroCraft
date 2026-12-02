package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/** Networked visuals. The spiders still own their attack hit tests and damage. */
public final class SpiderAttackVisual extends Entity implements IEntityAdditionalSpawnData {
    public enum Shape { ACID_JET, CRYSTAL_BOLT, ACID_SPLASH, CRYSTAL_SPIKES, COCOON_CAST, PARASITE_PULSE }
    private static final Shape[] SHAPES=Shape.values();
    private Shape shape=Shape.ACID_JET;
    private Vec3d launch=Vec3d.ZERO;
    private double gravity;
    private int lifetime=1;

    public SpiderAttackVisual(World world) {
        super(world);
        setSize(.25F,.25F);
        setNoGravity(true);
        noClip=true;
    }

    static SpiderAttackVisual launch(World world,Shape shape,Vec3d position,Vec3d velocity,double gravity,int lifetime) {
        SpiderAttackVisual visual=new SpiderAttackVisual(world);
        visual.shape=shape;
        visual.launch=velocity;
        visual.gravity=gravity;
        visual.lifetime=lifetime;
        visual.setPosition(position.x,position.y,position.z);
        return world.spawnEntity(visual)?visual:null;
    }

    static void burst(World world,Shape shape,Vec3d position,int lifetime) {
        launch(world,shape,position,Vec3d.ZERO,0,lifetime);
    }

    static void follow(SpiderAttackVisual visual,Vec3d position) {
        if(visual!=null) visual.setPosition(position.x,position.y,position.z);
    }

    static void finish(SpiderAttackVisual visual) {
        if(visual!=null) visual.setDead();
    }

    public Shape shape() {return shape;}
    public int lifetime() {return lifetime;}
    public Vec3d direction(float partial) {return launch.addVector(0,-gravity*(ticksExisted+partial),0);}
    @Override public boolean isInRangeToRenderDist(double distance) {return distance<4096;}

    @Override public void onUpdate() {
        super.onUpdate();
        if(ticksExisted>lifetime) {
            setDead();
        } else if(world.isRemote && launch.lengthSquared()>0) {
            Vec3d start=getPositionVector();
            Vec3d end=start.add(launch).addVector(0,-gravity*(ticksExisted-.5),0);
            RayTraceResult wall=world.rayTraceBlocks(start,end,false,true,false);
            if(wall==null) setPosition(end.x,end.y,end.z);
            else setPosition(wall.hitVec.x,wall.hitVec.y,wall.hitVec.z);
        }
    }

    @Override public void writeSpawnData(ByteBuf buf) {
        buf.writeByte(shape.ordinal()).writeByte(Math.max(1,lifetime-ticksExisted));
        Vec3d current=direction(0);
        buf.writeDouble(current.x).writeDouble(current.y).writeDouble(current.z).writeDouble(gravity);
    }

    @Override public void readSpawnData(ByteBuf buf) {
        shape=SHAPES[Math.min(buf.readUnsignedByte(),SHAPES.length-1)];
        lifetime=buf.readUnsignedByte();
        launch=new Vec3d(buf.readDouble(),buf.readDouble(),buf.readDouble());
        gravity=buf.readDouble();
    }

    @Override protected void entityInit() {}
    @Override public boolean writeToNBTOptional(NBTTagCompound tag) {return false;}
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {setDead();}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
