package studio.osx2.necrocraft;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Coffin Dweller: the small skeleton that lives in the Grave Digger's coffin. It climbs out when the digger is badly
 * hurt, fights the digger's foe for 20 seconds and crumbles. A shadow digger's dweller never turns on the owner.
 */
public final class EntityCoffinDweller extends EntitySkeleton {
    public static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "coffin_dweller");
    static final int LIFE = 400;

    private UUID diggerId;
    private EntityGraveDigger digger;

    public EntityCoffinDweller(World world) {
        super(world);
        setSize(0.42F, 1.1F);
        experienceValue = 0;
    }

    EntityCoffinDweller(World world, EntityGraveDigger digger) {
        this(world);
        this.digger = digger;
        this.diggerId = digger.getUniqueID();
        setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SHOVEL));
        setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        setDropChance(EntityEquipmentSlot.HEAD, 0);
    }

    @Nullable EntityGraveDigger digger() {
        if (digger == null && diggerId != null && world instanceof WorldServer) {
            Entity e = ((WorldServer) world).getEntityFromUuid(diggerId);
            if (e instanceof EntityGraveDigger) digger = (EntityGraveDigger) e;
        }
        return digger;
    }

    @Override protected void initEntityAI() {
        tasks.addTask(1, new EntityAISwimming(this));
        tasks.addTask(2, new EntityAIAttackMelee(this, 1.25, false));
    }

    @Override public void setCombatTask() {}

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.32);
    }

    @Override public float getEyeHeight() { return 0.9F; }
    @Override protected float getSoundPitch() { return 1.5F + rand.nextFloat() * 0.1F; }
    @Override protected boolean canDropLoot() { return false; }
    @Override protected boolean canDespawn() { return false; }

    @Override protected void updateAITasks() {
        super.updateAITasks();
        EntityGraveDigger d = digger();
        EntityLivingBase target = getAttackTarget();
        if (d != null && d.isEntityAlive()) {
            EntityLivingBase theirs = d.getAttackTarget();
            if (d.enemy(theirs)) setAttackTarget(theirs);
            else if (target != null && !d.enemy(target)) setAttackTarget(null);
        } else if (target instanceof EntityPlayer && (((EntityPlayer) target).isCreative() || ((EntityPlayer) target).isSpectator())) {
            setAttackTarget(null);
        }
        if (ticksExisted >= LIFE) crumble();
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity by = source.getTrueSource();
        if (by != null && by == digger()) return false;
        return super.attackEntityFrom(source, amount);
    }

    private void crumble() {
        if (world instanceof WorldServer)
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY + 0.5, posZ, 15, 0.2, 0.3, 0.2, 0.02);
        playSound(SoundEvents.ENTITY_SKELETON_DEATH, 0.6F, 1.6F);
        setDead();
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (diggerId != null) tag.setUniqueId("Digger", diggerId);
        tag.setInteger("Lived", ticksExisted);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasUniqueId("Digger")) diggerId = tag.getUniqueId("Digger");
        ticksExisted = tag.getInteger("Lived");
    }
}
