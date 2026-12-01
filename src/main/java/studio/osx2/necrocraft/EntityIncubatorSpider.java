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
    public EntityIncubatorSpider(World world) {super(world);setSize(1.4F*SCALE,.9F*SCALE);experienceValue=0;}
    void assign(UUID id) { parent=id; }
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
        if(parent!=null && ticksExisted%20==0) {
            Entity entity=((WorldServer)world).getEntityFromUuid(parent);
            if(!(entity instanceof EntityIncubator) || !entity.isEntityAlive()) {setDead();return;}
            checkRoom((EntityIncubator)entity);
        }
    }
    private void checkRoom(EntityIncubator incubator) {
        if(incubator.gallery()==null) return;
        PlagueGallery room=QueenDungeons.gallery((WorldServer)world,incubator.gallery());
        if(room==null || !room.inside(this)) {setDead();return;}
        EntityLivingBase target=getAttackTarget();if(target!=null && !room.inside(target)) setAttackTarget(null);
    }
    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);if(parent!=null) tag.setUniqueId("Parent",parent);tag.setInteger("BroodLife",life);
    }
    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);parent=tag.hasUniqueId("Parent")?tag.getUniqueId("Parent"):null;
        if(tag.hasKey("BroodLife")) life=tag.getInteger("BroodLife");
    }
}
