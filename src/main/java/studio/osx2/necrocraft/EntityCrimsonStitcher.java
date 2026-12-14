package studio.osx2.necrocraft;

import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

import net.minecraft.network.datasync.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NBTTagCompound;


public final class EntityCrimsonStitcher extends EntityMob {
    private static final DataParameter<Integer> ROLE=EntityDataManager.createKey(EntityCrimsonStitcher.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> AGE=EntityDataManager.createKey(EntityCrimsonStitcher.class, DataSerializers.VARINT);
    private static final DataParameter<Float> AXIS=EntityDataManager.createKey(EntityCrimsonStitcher.class, DataSerializers.FLOAT);
    private static final DataParameter<BlockPos> MIN=EntityDataManager.createKey(EntityCrimsonStitcher.class, DataSerializers.BLOCK_POS);
    private static final DataParameter<BlockPos> MAX=EntityDataManager.createKey(EntityCrimsonStitcher.class, DataSerializers.BLOCK_POS);
    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(ROLE,-1);
        dataManager.register(AGE,-1);
        dataManager.register(AXIS,0f);
        dataManager.register(MIN,BlockPos.ORIGIN);
        dataManager.register(MAX,BlockPos.ORIGIN);
    }

    void stage(int role,float axis,AxisAlignedBB box){
        dataManager.set(ROLE,role);
        dataManager.set(AXIS,axis);
        dataManager.set(MIN,new BlockPos(box.minX,box.minY,box.minZ));
        dataManager.set(MAX,new BlockPos(box.maxX,box.maxY,box.maxZ));
        enablePersistence();
        setNoAI(true);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }
    public int role(){return dataManager.get(ROLE);}
    public int age(){return dataManager.get(AGE);}
    public float axis(){return dataManager.get(AXIS);}
    // A packet and the reset of render partialTicks need not arrive together.
    // Sample metadata once per client tick; integrate between adjacent local
    // endpoints even if the tracker batched two or more server ticks.
    private double fromAge = -1, toAge = -1;
    private int sampledAge = -1;
    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote && role() >= 0) advanceClock(age());
    }

    private void advanceClock(int sample) {
        if (sample < 0) {
            fromAge = toAge = sampledAge = -1;
            return;
        }
        if (sampledAge < 0 || sample < sampledAge || sample - toAge > 8) {
            // New entity, restarted encounter or a long network outage.
            fromAge = sample;
        } else {
            fromAge = toAge;
        }
        sampledAge = sample;
        // A one-tick-old sample is normal and needs no correction. Stop
        // extrapolating if the room stops ticking, never spin backwards.
        double error = sample - fromAge;
        double correction = error < -1 ? error + 1 : Math.max(0, error);
        double speed = 1 + Math.max(-.12, Math.min(.12, correction * .20));
        toAge = Math.max(fromAge, Math.min(sample + 3., fromAge + speed));
    }

    public double renderAge(float partial) {
        return fromAge + (toAge - fromAge) * Math.max(0, Math.min(1, partial));
    }

    private boolean exposed;
    void phase(int tick,boolean exposed){
        dataManager.set(AGE,tick);
        this.exposed=exposed;
    }
    public AxisAlignedBB room(){return new AxisAlignedBB(dataManager.get(MIN),dataManager.get(MAX));}
    @Override public AxisAlignedBB getRenderBoundingBox(){return role()<0?super.getRenderBoundingBox():room();}
    @Override public boolean canBePushed(){return role()<0&&super.canBePushed();}
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(role()>=0 && !exposed && source!=DamageSource.OUT_OF_WORLD && !source.isCreativePlayer())return false;
        return super.attackEntityFrom(source,amount);
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        if(role()<0)return;
        n.setInteger("StitchRole",role());n.setFloat("StitchAxis",axis());
        n.setLong("StitchMin",dataManager.get(MIN).toLong());n.setLong("StitchMax",dataManager.get(MAX).toLong());
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        if(n.hasKey("StitchRole"))stage(n.getInteger("StitchRole"),n.getFloat("StitchAxis"),
                new AxisAlignedBB(BlockPos.fromLong(n.getLong("StitchMin")),BlockPos.fromLong(n.getLong("StitchMax"))));
    }

    public EntityCrimsonStitcher(World world) {
        super(world);
        setSize(1.72F, .96F);
    }

    @Override protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(5, new EntityAIWander(this, 1.0));
        tasks.addTask(8, new EntityAILookIdle(this));
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(28);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(3);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SPIDER_DEATH; }
    @Override public EnumCreatureAttribute getCreatureAttribute() { return EnumCreatureAttribute.ARTHROPOD; }
    @Override public void setInWeb() {}
}
