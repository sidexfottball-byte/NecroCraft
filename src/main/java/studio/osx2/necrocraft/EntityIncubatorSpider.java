package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** A regular, non-poisonous spider with matching model and collision scale. */
public final class EntityIncubatorSpider extends EntitySpider {
    public static final float SCALE=.48F;
    private UUID parent;
    private int life=20*40;
    private boolean loyal;
    public EntityIncubatorSpider(World world) {super(world);setSize(1.4F*SCALE,.9F*SCALE);experienceValue=0;}
    void assign(UUID id,boolean loyal) {
        parent=id;
        this.loyal=loyal;
        if (loyal) for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry task : new java.util.ArrayList<>(targetTasks.taskEntries))
            targetTasks.removeTask(task.action);
    }
    EntityIncubator retaliationParent() {
        if(parent==null || !(world instanceof WorldServer))return null;
        Entity e=((WorldServer)world).getEntityFromUuid(parent);
        return e instanceof EntityIncubator && e.isEntityAlive()?(EntityIncubator)e:null;
    }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(5);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
    }
    @Override protected ResourceLocation getLootTable() {return null;}
    @Override protected boolean canDropLoot() {return false;}
    @Override public float getEyeHeight() {return super.getEyeHeight()*SCALE;}
    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if(world.isRemote) return;
        if(--life<=0) {setDead();return;}
        if (loyal) {
            Entity entity=parent==null?null:((WorldServer)world).getEntityFromUuid(parent);
            if (!(entity instanceof EntityIncubator) || !entity.isEntityAlive() || Servants.ownerOf(entity)==null) {setDead();return;}
            EntityIncubator incubator=(EntityIncubator)entity;
            EntityLivingBase next=incubator.getAttackTarget();
            if (!incubator.acceptsBroodTarget(next)) next=null;
            if (getAttackTarget()!=next) setAttackTarget(next);
            return;
        }
        if(ticksExisted%8==0) {
            EntityLivingBase rival=world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,4,12),
                    e->Servants.ownerOf(e)!=null && e.isEntityAlive() && canEntityBeSeen(e))
                    .stream().min(java.util.Comparator.comparingDouble(e->SpiderCombat.priority(this,e))).orElse(null);
            EntityLivingBase recent=DungeonRetaliation.recent(this,e->true);
            if(recent!=null && !isSwingInProgress && !isHandActive())setAttackTarget(recent);
            else if(rival!=null && (getAttackTarget()==null || rival==getRevengeTarget()
                    || getDistanceSq(rival)<getDistanceSq(getAttackTarget()))) setAttackTarget(rival);
        }
        if(parent!=null && ticksExisted%20==0) {
            Entity entity=((WorldServer)world).getEntityFromUuid(parent);
            if(!(entity instanceof EntityIncubator) || !entity.isEntityAlive()) {setDead();return;}
            checkRoom((EntityIncubator)entity);
        }
    }
    @Override public boolean attackEntityAsMob(Entity victim) {
        if (loyal && !world.isRemote) {
            Entity source=parent==null?null:((WorldServer)world).getEntityFromUuid(parent);
            if (!(source instanceof EntityIncubator) || !(victim instanceof EntityLivingBase)
                    || !((EntityIncubator)source).acceptsBroodTarget((EntityLivingBase)victim)) return false;
        }
        return super.attackEntityAsMob(victim);
    }

    private void checkRoom(EntityIncubator incubator) {
        if(incubator.gallery()==null) return;
        PlagueGallery room=QueenDungeons.gallery((WorldServer)world,incubator.gallery());
        if(room==null || !room.inside(this)) {setDead();return;}
        EntityLivingBase target=getAttackTarget();if(target!=null && !room.inside(target)) setAttackTarget(null);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);if(parent!=null) tag.setUniqueId("Parent",parent);tag.setInteger("BroodLife",life);tag.setBoolean("Loyal",loyal);
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);assign(tag.hasUniqueId("Parent")?tag.getUniqueId("Parent"):null,tag.getBoolean("Loyal"));
        if(tag.hasKey("BroodLife")) life=tag.getInteger("BroodLife");
    }
}
