package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class EntityIncubatorCocoon extends EntityLiving {
    static final int HATCH=82;
    private static final DataParameter<Integer> HATCH_AGE=EntityDataManager.createKey(EntityIncubatorCocoon.class,DataSerializers.VARINT);
    private UUID parent;
    private int age,absent,hatched;
    public EntityIncubatorCocoon(World world) { super(world);setSize(.44F,.36F);setNoAI(true);enablePersistence(); }
    @Override protected void entityInit() {super.entityInit();dataManager.register(HATCH_AGE,0);}
    public float hatchProgress() {return dataManager.get(HATCH_AGE)/(float)HATCH;}
    @Override protected void applyEntityAttributes() {super.applyEntityAttributes();getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(6);}
    @Override public boolean canBeLeashedTo(EntityPlayer p) {return false;}
    @Override public boolean canBePushed() {return false;}
    @Override public int getTalkInterval() {return 10000;}
    void assign(EntityIncubator source,BlockPos pos) {parent=source.getUniqueID();setPosition(pos.getX()+.5,pos.getY(),pos.getZ()+.5);}
    private EntityIncubator incubator() {
        Entity entity=parent==null?null:((WorldServer)world).getEntityFromUuid(parent);
        return entity instanceof EntityIncubator?(EntityIncubator)entity:null;
    }
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote || !isEntityAlive()) return;
        EntityIncubator source=incubator();
        if(parent==null || world.getDifficulty()==EnumDifficulty.PEACEFUL || source!=null && (!source.isEntityAlive() || !source.ownsEgg(getUniqueID()))) {setDead();return;}
        if(source==null) {if(++absent>=100) setDead();return;}
        absent=0;
        PlagueGallery room=source.gallery()==null?null:QueenDungeons.gallery((WorldServer)world,source.gallery());
        EntityPlayer player=world.getClosestPlayer(posX,posY,posZ,17,false);
        if(player==null || !player.isEntityAlive() || player.isCreative() || player.isSpectator() || room!=null && !room.inside(player)) {
            player=world.getEntitiesWithinAABB(EntityPlayer.class,getEntityBoundingBox().grow(17,5,17),
                p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator() && (room==null || room.inside(p))).stream().findFirst().orElse(null);
        }
        boolean loyal=Servants.ownerOf(source)!=null;
        net.minecraft.entity.EntityLivingBase target=loyal?source.getAttackTarget():player;
        if (target==null || loyal && !source.acceptsBroodTarget(target)) return;
        WorldServer w=(WorldServer)world;
        ++age;
        if(age<=HATCH && (age%3==0 || age==HATCH)) dataManager.set(HATCH_AGE,age);
        if(age>=HATCH-24 && age%6==0) {
            playSound(SoundEvents.BLOCK_SLIME_HIT,.65F,1.5F);
        }
        if(age>=HATCH && (age-HATCH)%8==0) {
            hatch(w,target,room,loyal);
            if(hatched>=2 || age>=HATCH+72) {playSound(SoundEvents.BLOCK_SLIME_BREAK,.9F,1.2F);setDead();}
        }
    }
    private void hatch(WorldServer w,net.minecraft.entity.EntityLivingBase target,PlagueGallery room,boolean loyal) {
        BlockPos center=getPosition();
        List<BlockPos> places=new ArrayList<>();
        for(int r=1;r<=2;r++) for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) if(Math.max(Math.abs(x),Math.abs(z))==r) places.add(center.add(x,0,z));
        for(BlockPos p:places) {
            if(hatched>=2) break;
            if(!w.isBlockLoaded(p) || !ServantAi.safeGround(w,p) || room!=null && !room.fightArea().contains(new Vec3d(p).addVector(.5,.3,.5))) continue;
            EntityIncubatorSpider spider=new EntityIncubatorSpider(w);
            spider.assign(parent,loyal);spider.setLocationAndAngles(p.getX()+.5,p.getY(),p.getZ()+.5,rotationYaw,0);
            if(Servants.hasRoom(spider,w,spider.getEntityBoundingBox()) && w.spawnEntity(spider)) {spider.setAttackTarget(target);hatched++;}
        }
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if(source.getTrueSource() instanceof EntityIncubator || source.getTrueSource() instanceof EntityIncubatorSpider) return false;
        boolean damaged=super.attackEntityFrom(source,amount);
        if(!world.isRemote && damaged && getHealth()<=0) {
            EntityIncubator parent=incubator();
            if(parent!=null) parent.eggBroken(getUniqueID(),source.getTrueSource());
            playSound(SoundEvents.BLOCK_SLIME_BREAK,.9F,1.4F);setDead();
        }
        return damaged;
    }
    @Override public void setDead() {
        if(!world.isRemote) {EntityIncubator source=incubator();if(source!=null) source.eggGone(getUniqueID());}
        super.setDead();
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag); if(parent!=null) tag.setUniqueId("Parent",parent);tag.setInteger("Age",age);tag.setInteger("Hatched",hatched);
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag); parent=tag.hasUniqueId("Parent")?tag.getUniqueId("Parent"):null;age=tag.getInteger("Age");hatched=tag.getInteger("Hatched");
        dataManager.set(HATCH_AGE,Math.max(0,Math.min(age,HATCH)));
    }
}
