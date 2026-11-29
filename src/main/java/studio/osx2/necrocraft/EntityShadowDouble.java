package studio.osx2.necrocraft;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.*;
import net.minecraft.nbt.NBTTagCompound;

public final class EntityShadowDouble extends EntityLiving {
    private EntityPlayerMP owner;
    private final Map<EntityLiving, EntityLivingBase> diverted = new IdentityHashMap<>();

    public EntityShadowDouble(World world) {
        super(world);
        setSize(.6F,1.8F);
        setNoAI(true);
        setNoGravity(true);
        setHealth(16);
        enablePersistence();
    }
    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16);
    }
    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }
    @Override public boolean canBePushed() { return false; }
    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || !(source.getTrueSource() instanceof EntityLiving) || Servants.ownerOf(source.getTrueSource()) != null) return false;
        boolean hit = super.attackEntityFrom(source, amount);
        if (hit && isEntityAlive()) ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT_MAGIC,posX,posY+1,posZ,15,.3,.65,.3,.14);
        if (hit && !isEntityAlive()) setDead();
        return hit;
    }
    @Override public void setDead() {
        if (!isDead && world instanceof WorldServer) {
            diverted.forEach((mob,target) -> {
                if (mob.getAttackTarget() == this) mob.setAttackTarget(target != null && target.isEntityAlive() && target.world == world ? target : null);
            });
            diverted.clear();
            ((WorldServer)world).spawnParticle(EnumParticleTypes.SMOKE_LARGE,posX,posY+.9,posZ,24,.28,.6,.28,.07);
        }
        super.setDead();
    }
    @Override public void onUpdate() {
        super.onUpdate();
        if (!(world instanceof WorldServer)) return;
        if (owner == null || owner.world != world || !owner.isEntityAlive() || owner.hasDisconnected() || ticksExisted >= 80) { setDead(); return; }
        WorldServer server = (WorldServer)world;
        if (ticksExisted < 16 && ticksExisted % 3 == 0)
            PersonalSkills.ring(server,getPositionVector().addVector(0,ticksExisted/9D,0),.7,12,.39,.23,.72);
        if (ticksExisted % 4 == 1) {
            for (EntityLiving mob : server.getEntitiesWithinAABB(EntityLiving.class,getEntityBoundingBox().grow(9),ServantSkills::canControl)) {
                if (!mob.canEntityBeSeen(this) || mob.getDistanceSq(this)>81) continue;
                EntityLivingBase old = mob.getAttackTarget();
                if (!diverted.containsKey(mob)) {
                    if (diverted.size() >= 16 || old instanceof EntityShadowDouble) continue;
                    diverted.put(mob,old);
                }
                mob.setAttackTarget(this);
            }
        }
    }
    static boolean place(EntityPlayerMP player) {
        WorldServer world=player.getServerWorld();
        if (!world.getEntitiesWithinAABB(EntityShadowDouble.class,player.getEntityBoundingBox().grow(32),e -> e.owner==player && e.isEntityAlive()).isEmpty()) return false;
        EntityShadowDouble copy=new EntityShadowDouble(world);
        Vec3d a = player.getPositionVector(), f = Vec3d.fromPitchYaw(0,player.rotationYaw);
        for (Vec3d offset : new Vec3d[]{f.scale(2),new Vec3d(-f.z,0,f.x).scale(1.5),new Vec3d(f.z,0,-f.x).scale(1.5)}) {
            Vec3d b=a.add(offset);
            if (!PersonalSkills.safe(world,copy,null,b) || world.rayTraceBlocks(a.addVector(0,.6,0),b.addVector(0,.6,0),false,true,false)!=null) continue;
            copy.owner=player;
            copy.setLocationAndAngles(b.x,b.y,b.z,player.rotationYaw,0);
            if (!world.spawnEntity(copy)) return false;
            BestiaryProgressNetwork.rune(world,PersonalSkill.DECOY,b.addVector(0,.08,0),copy.getEntityId(),80,1.1F,.08F);
            PersonalSkills.ring(world,b.addVector(0,.1,0),1.1,22,.47,.25,.79);
            for (EntitySpiderQueen queen:world.getEntitiesWithinAABB(EntitySpiderQueen.class,copy.getEntityBoundingBox().grow(12))) {
                if (queen.divertPersonalAttack(player,copy)) break;
            }
            return true;
        }
        return false;
    }
}
