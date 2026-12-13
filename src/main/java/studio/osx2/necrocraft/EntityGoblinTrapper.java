package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Lays jaw traps between itself and its enemy, keeps its distance behind them and swings the wrench when cornered. */
public final class EntityGoblinTrapper extends EntityGoblin {
    private static final int TRAPS = 3;
    private int nextTrap = 30;

    public EntityGoblinTrapper(World world) { super(world); }

    private EntityGoblinWarrior spearman;
    /** A trapper puts up one work in its life. */
    private boolean built;

    /** The net goes out, and the warrior's spear after it. */
    void net(EntityGoblinWarrior warrior) {
        spearman = warrior;
        if (getAttackTarget() != null) faceEntity(getAttackTarget(), 180, 40);
        perform(NETTHROW);
    }

    @Override void habits() {
        tasks.addTask(3, new Trapping());
        tasks.addTask(4, new Building());
    }

    @Override int hitTick() { return 7; }

    private int laid() {
        return world.getEntitiesWithinAABB(EntityGoblinTrap.class, getEntityBoundingBox().grow(16, 6, 16),
                trap -> trap.isEntityAlive() && !trap.snapped()).size();
    }

    @Override void during(int move, int tick) {
        super.during(move, tick);
        EntityLivingBase target = getAttackTarget();
        if (move == NETTHROW && tick == 9 && target != null && target.isEntityAlive() && getDistance(target) < 13 && getEntitySenses().canSee(target)) {
            EntityGoblinTrap net = new EntityGoblinTrap(world);
            net.setLocationAndAngles(target.posX, target.posY, target.posZ, renderYawOffset, 0);
            world.spawnEntity(net);
            net.setOwner(Servants.ownerOf(this));
            net.throwNet(target);
            // The spearman drops whatever shouting they were at.
            if (spearman != null && spearman.isEntityAlive() && !spearman.held() && spearman.move() != THROW) spearman.throwAt(target);
        }
        if (move != SET_TRAP) return;
        if (tick == 10 || tick == 16 || tick == 22) playSound(SoundEvents.BLOCK_ANVIL_PLACE, .25F, 1.9F);
        if (tick != 22) return;
        double yaw = Math.toRadians(renderYawOffset);
        BlockPos at = new BlockPos(posX - Math.sin(yaw) * .8, posY, posZ + Math.cos(yaw) * .8);
        if (!world.getBlockState(at.down()).getMaterial().blocksMovement() || world.getBlockState(at).getMaterial().blocksMovement())
            at = getPosition();
        EntityGoblinTrap trap = new EntityGoblinTrap(world);
        trap.setLocationAndAngles(at.getX() + .5, posY, at.getZ() + .5, renderYawOffset, 0);
        // A trap laid in service waits for monsters, not for people.
        trap.setOwner(Servants.ownerOf(this));
        world.spawnEntity(trap);
    }

    private class Trapping extends EntityAIBase {
        Trapping() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == SET_TRAP || move() == GLOAT) return true;
            EntityLivingBase target = getAttackTarget();
            return target != null && target.isEntityAlive() && ticksExisted >= nextTrap && !busy() && onGround
                    && getDistance(target) > 3.5 && laid() < TRAPS;
        }

        @Override public void startExecuting() {
            if (busy()) return;
            nextTrap = ticksExisted + 110;
            getNavigator().clearPath();
            EntityLivingBase target = getAttackTarget();
            if (target != null) faceEntity(target, 180, 40);
            perform(SET_TRAP);
        }

        @Override public void resetTask() {
            EntityLivingBase target = getAttackTarget();
            // The trap is laid: step back behind it and enjoy the thought.
            if (target == null) return;
            Vec3d away = RandomPositionGenerator.findRandomTargetBlockAwayFrom(EntityGoblinTrapper.this, 6, 3, target.getPositionVector());
            if (away != null) getNavigator().tryMoveToXYZ(away.x, away.y, away.z, 1.2);
        }
    }

    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("BuiltWorks", built);
    }

    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        built = tag.getBoolean("BuiltWorks");
    }

    /**
     * A wild trapper with nothing to do, in its own wilds and with nobody close by, looks for a free flat spot, walks
     * there and hammers a work together step by step.
     */
    private class Building extends EntityAIBase {
        private java.util.List<Runnable> steps = java.util.Collections.emptyList();
        private BlockPos site;
        private int next, ticks, walk, wait;

        Building() { setMutexBits(3); }

        private boolean quiet() {
            return !built && !busyFighting() && Servants.ownerOf(EntityGoblinTrapper.this) == null
                    && !world.isAnyPlayerWithinRangeAt(posX, posY, posZ, 20);
        }

        private boolean busyFighting() { return getAttackTarget() != null && getAttackTarget().isEntityAlive(); }

        @Override public boolean shouldExecute() {
            if (++wait < 30) return false;
            wait = 0;
            if (!quiet() || !onGround || !world.getGameRules().getBoolean("mobGriefing")
                    || world.getBiome(getPosition()) != GoblinWilds.biome() || rand.nextInt(3) != 0) return false;
            for (int tries = 0; tries < 8; tries++) {
                BlockPos spot = getPosition().add(rand.nextInt(21) - 10, 0, rand.nextInt(21) - 10);
                for (int dy = 3; dy >= -3; dy--) {
                    BlockPos at = spot.up(dy);
                    if (!GoblinTrapWorks.room(world, at)) continue;
                    site = at;
                    return true;
                }
            }
            return false;
        }

        @Override public void startExecuting() {
            steps = GoblinTrapWorks.plan(world, site, rand.nextInt(GoblinTrapWorks.KINDS.length), rand);
            next = ticks = walk = 0;
            // it stands at the edge of the square, not inside what it is building
            getNavigator().tryMoveToXYZ(site.getX() + .5, site.getY(), site.getZ() + GoblinTrapWorks.HALF + 1.5, 1);
        }

        @Override public boolean shouldContinueExecuting() { return next < steps.size() && !busyFighting(); }

        @Override public void updateTask() {
            if (ticks == 0 && !getNavigator().noPath() && ++walk < 200) return;
            getLookHelper().setLookPosition(site.getX() + .5, site.getY() + 1, site.getZ() + .5, 30, 30);
            if (ticks % 30 == 0) perform(SET_TRAP);
            if (ticks++ % 30 == 22) {
                built = true;
                steps.get(next++).run();
            }
        }
    }

    /** Someone walked into one of its traps. */
    void caught() {
        if (!busy() && getHealth() > 0) perform(GLOAT);
    }
}
