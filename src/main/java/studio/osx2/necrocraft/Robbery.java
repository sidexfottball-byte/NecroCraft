package studio.osx2.necrocraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * The System token is the objective of the existing MANHUNT mandate, not a transferable item.
 * The server tracks one theft and one recovery for that run.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
final class Robbery {
    /** On a thief who is still on the way: blows do not stop it. */
    private static final String RUNNING = "NecroCraftRobber", OWNER = "NecroCraftRobberyOwner",
            RECOVERED = "NecroCraftRobberyRecovered";
    static final int TIME = 5 * 60 * 20;

    private final WorldServer world;
    private final List<Entity> cast;
    private final String mark;
    private final ArrayDeque<BlockPos> trail = new ArrayDeque<>();
    private EntityGoblinGatherer thief, returning;
    private boolean allowChunkReturn;
    private BlockPos den;
    private int age, robbedAt, traps, taunt, lostSight;
    private boolean robbed, home, ambushed;
    private double way, lastX, lastZ;

    private Robbery(WorldServer world, List<Entity> cast, String mark) {
        this.world = world;
        this.cast = cast;
        this.mark = mark;
    }

    /** Sets the den up and brings the thief to the player's elbow; null if there is no room for either. */
    static Robbery begin(WorldServer world, EntityPlayerMP player, List<Entity> cast, String mark) {
        Robbery robbery = new Robbery(world, cast, mark);
        robbery.den = robbery.site(player, 70, 95, true);
        if (robbery.den == null) robbery.den = robbery.site(player, 45, 70, true);
        // Hills or thick woods all round: any dry spot will have to do.
        if (robbery.den == null) robbery.den = robbery.site(player, 35, 95, false);
        BlockPos near = robbery.ring(player.posX, player.posY, player.posZ, 5, 8);
        if (robbery.den == null || near == null) return null;
        EntityGoblinGatherer thief = new EntityGoblinGatherer(world);
        for (EntityAITasks tasks : new EntityAITasks[]{thief.tasks, thief.targetTasks})
            for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries)) tasks.removeTask(entry.action);
        thief.tasks.addTask(0, new EntityAISwimming(thief));
        thief.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);
        thief.setHealth(30);
        thief.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.3);
        thief.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40);
        thief.getEntityData().setBoolean(RUNNING, true);
        thief.getEntityData().setUniqueId(OWNER, player.getUniqueID());
        // Identify the target at close range. Lost visibility is handled by the route below.
        thief.setCustomNameTag("\u00a7e\u00a7l\u25bc " + new TextComponentTranslation("necrocraft.challenge.runner").getUnformattedText() + " \u25bc");

        thief.stepHeight = 1.1F;
        if (!robbery.add(thief, near)) return null;
        robbery.thief = thief;
        robbery.way = robbery.flat(thief, robbery.den);
        robbery.camp();
        return robbery;
    }

    BlockPos den() { return den; }

    private boolean add(Entity entity, BlockPos at) {
        entity.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, world.rand.nextFloat() * 360, 0);
        entity.getEntityData().setBoolean(mark, true);
        if (entity instanceof EntityLiving) ((EntityLiving) entity).enablePersistence();
        if (!world.spawnEntity(entity)) return false;
        cast.add(entity);
        return true;
    }

    /** The hideout: a heap of loot with a totem, a drum, a pot and bones, and those who live there. Only entities. */
    private void camp() {
        int[][] props = {{EntityGoblinProp.LOOT, 0, 0}, {EntityGoblinProp.TOTEM, -4, 3}, {EntityGoblinProp.TOTEM, 4, 3},
                {EntityGoblinProp.DRUM, -4, -2}, {EntityGoblinProp.CAULDRON, 3, -2}, {EntityGoblinProp.BONES, 2, 4}};
        for (int[] prop : props) {
            BlockPos at = footing(den.getX() + prop[1], den.getY(), den.getZ() + prop[2]);
            if (at == null) continue;
            add(new EntityGoblinProp(world, prop[0], at.getX() + .5, at.getY(), at.getZ() + .5, world.rand.nextInt(360)), at);
        }
        EntityGoblin[] tribe = {new EntityGoblinWarrior(world), new EntityGoblinWarrior(world), new EntityGoblinDefender(world),
                new EntityGoblinShaman(world), new EntityGoblinTrapper(world)};
        for (EntityGoblin goblin : tribe) {
            BlockPos at = ring(den.getX() + .5, den.getY(), den.getZ() + .5, 2, 6);
            goblin.setHomePosAndDistance(den, 10);
            if (at != null) add(goblin, at);
        }
    }

    /** A place to stand at this column, within a few blocks of the height given. */
    private BlockPos footing(int x, int y, int z) {
        BlockPos column = new BlockPos(x, y, z);
        if (!world.isBlockLoaded(column)) return null;
        for (int step = 0; step <= 24; step++) {
            BlockPos pos = column.up(step % 2 == 0 ? step / 2 : -(step / 2 + 1));
            if (world.getBlockState(pos.down()).getMaterial().isSolid() && world.getBlockState(pos.down()).getMaterial() != Material.LEAVES && !world.getBlockState(pos).getMaterial().blocksMovement()
                    && !world.getBlockState(pos).getMaterial().isLiquid() && !world.getBlockState(pos.up()).getMaterial().blocksMovement())
                return pos;
        }
        return null;
    }

    /** The height of the ground at a column, under whatever trees stand on it. */
    private int ground(int x, int z) {
        BlockPos pos = world.getHeight(new BlockPos(x, 0, z));
        while (pos.getY() > 1) {
            Material material = world.getBlockState(pos.down()).getMaterial();
            if (material.isLiquid() || material.blocksMovement() && material != Material.WOOD && material != Material.LEAVES) break;
            pos = pos.down();
        }
        return pos.getY();
    }

    private BlockPos ring(double x, double y, double z, int from, int to) {
        for (int attempt = 0; attempt < 30; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = from + world.rand.nextDouble() * (to - from);
            BlockPos at = footing(MathHelper.floor(x + Math.cos(angle) * range), MathHelper.floor(y), MathHelper.floor(z + Math.sin(angle) * range));
            if (at != null) return at;
        }
        return null;
    }

    /** Dry and level enough for a bivouac. */
    private BlockPos site(EntityPlayerMP player, int from, int to, boolean even) {
        for (int attempt = 0; attempt < 80; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = from + world.rand.nextDouble() * (to - from);
            int x = MathHelper.floor(player.posX + Math.cos(angle) * range), z = MathHelper.floor(player.posZ + Math.sin(angle) * range);
            if (!world.isBlockLoaded(new BlockPos(x, 64, z))) continue;
            BlockPos middle = footing(x, ground(x, z), z);
            if (middle == null || Math.abs(middle.getY() - player.posY) > 20) continue;
            boolean level = true;
            if (even) for (int dx = -4; dx <= 4; dx += 4)
                for (int dz = -4; dz <= 4; dz += 4) {
                    BlockPos corner = footing(x + dx, middle.getY(), z + dz);
                    level &= corner != null && Math.abs(corner.getY() - middle.getY()) <= 3;
                }
            if (level) return middle;
        }
        return null;
    }

    private double flat(Entity from, BlockPos to) {
        double dx = to.getX() + .5 - from.posX, dz = to.getZ() + .5 - from.posZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void sound(net.minecraft.util.SoundEvent sound, float volume, float pitch) {
        world.playSound(null, thief.posX, thief.posY, thief.posZ, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    private void tell(EntityPlayerMP player, String key) {
        BestiaryProgressNetwork.sendNotice(player, 1, new TextComponentTranslation("necrocraft.system.quest.manhunt.name"),
                new TextComponentTranslation("necrocraft.challenge.robbery." + key));
    }

    /** Which way to turn, as an arrow. */
    private static String arrow(EntityPlayerMP player, double x, double z) {
        float wanted = (float) Math.toDegrees(Math.atan2(z - player.posZ, x - player.posX)) - 90;
        int index = Math.floorMod(Math.round(MathHelper.wrapDegrees(wanted - player.rotationYaw) / 45), 8);
        return "↑↗→↘↓↙←↖".substring(index, index + 1);
    }

    int remaining() { return robbed ? Math.max(0, TIME - (age - robbedAt)) : TIME; }

    /** Only the existing personal event opts in; a server restart never reconstructs this runtime state. */
    void allowChunkReturn() { allowChunkReturn = true; }

    boolean allowReturn(Entity entity, java.util.UUID owner) {
        if (!allowChunkReturn || thief == null || !(entity instanceof EntityGoblinGatherer)
                || !entity.isEntityAlive() || entity.world != world
                || !entity.getUniqueID().equals(thief.getUniqueID())
                || !entity.getEntityData().hasUniqueId(OWNER)
                || !owner.equals(entity.getEntityData().getUniqueId(OWNER))) return false;
        returning = (EntityGoblinGatherer) entity;
        return true;
    }

    void rebind() {
        EntityGoblinGatherer fresh = returning;
        if (fresh == null || !fresh.isAddedToWorld() || world.getEntityFromUuid(fresh.getUniqueID()) != fresh) return;
        returning = null;
        if (fresh == thief) return;
        for (EntityAITasks tasks : new EntityAITasks[]{fresh.tasks, fresh.targetTasks})
            for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries)) tasks.removeTask(entry.action);
        fresh.tasks.addTask(0, new EntityAISwimming(fresh));
        fresh.getNavigator().clearPath();
        fresh.setAttackTarget(null);
        fresh.stepHeight = 1.1F;
        int index = cast.indexOf(thief);
        if (index >= 0) cast.set(index, fresh);
        else if (!cast.contains(fresh)) cast.add(fresh);
        thief = fresh;
    }

    /** 0 in progress, 1 recovered, -1 lost, -2 timed out. */
    int step(EntityPlayerMP player, boolean reward) {
        rebind();
        if (!thief.isEntityAlive() && (!allowChunkReturn || thief.getHealth() <= 0F)) {
            if (!thief.getEntityData().getBoolean(RECOVERED)) return -1;
            // Consume the run's completion flag before granting the unchanged loot.
            thief.getEntityData().removeTag(RECOVERED);
            if (reward) {
                thief.entityDropItem(new ItemStack(Items.EMERALD, 3 + world.rand.nextInt(4)), .5F);
                thief.entityDropItem(new ItemStack(Items.GOLD_INGOT, 2 + world.rand.nextInt(3)), .5F);
            }
            return 1;
        }
        age++;
        if (robbed && remaining() == 0) return -2;
        double distance = player.getDistance(thief);
        if (allowChunkReturn && (!thief.isAddedToWorld() || thief.isDead)) {
            if (robbed) mark(player, distance);
            else if (age >= 200) return -1;
            return 0;
        }
        if (!robbed) {
            if (distance > 1.9 || !thief.canEntityBeSeen(player)) {
                if (age >= 200) return -1;
                if (age % 5 == 1) thief.getNavigator().tryMoveToEntityLiving(player, 1.4);
                return 0;
            }
            robbed = true;
            robbedAt = age;
            thief.getEntityData().removeTag(RUNNING);
            thief.perform(EntityGoblin.CHEER);
            sound(NecroSounds.RUNE, .8F, .78F);
            sound(NecroSounds.GOBLIN_MINE_CHAIN, 1.8F, 1.1F);
            tell(player, "snatched");
            taunt = age + 24;
            lastX = thief.posX;
            lastZ = thief.posZ;
            trail.add(new BlockPos(thief));
            return 0;
        }
        mark(player, distance);
        if (thief.isAddedToWorld()) {
            if (home) hide(player);
            else flee(player, distance);
        }
        return 0;
    }

    private void mark(EntityPlayerMP player, double distance) {
        boolean loaded = thief.isAddedToWorld() && (!allowChunkReturn || !thief.isDead);
        if (age % 8 == 0 && loaded) {
            BlockPos point = new BlockPos(thief);
            if (!point.equals(trail.peekLast())) trail.addLast(point);
            if (trail.size() > 40) trail.removeFirst();
        }
        boolean seen = loaded && distance <= 32 && player.canEntityBeSeen(thief);
        if (seen) {
            lostSight = 0;
            if (age % 10 == 0)
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.challenge.robbery." + (home ? "den" : "chase"),
                        arrow(player, thief.posX, thief.posZ), (int) distance), true);
            return;
        }
        if (++lostSight < 20 || age % 10 != 0) return;
        BlockPos first = trail.peekLast();
        // Advance along the actual path once a point has been reached. Keep the final point
        // if the thief's chunk is unloaded; no chunk is force-loaded by the hint.
        while (trail.size() > 1 && player.getDistanceSqToCenter(trail.peekFirst()) <= 16) trail.removeFirst();
        if (!trail.isEmpty()) first = trail.peekFirst();
        if (first == null) return;
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.challenge.robbery.trail",
                arrow(player, first.getX() + .5, first.getZ() + .5), (int) Math.sqrt(player.getDistanceSqToCenter(first))), true);
        List<VoidGuardianFx.Burst> sparks = new ArrayList<>();
        int i = 0;
        for (BlockPos at : trail) if (i++ % 2 == 0 && world.isBlockLoaded(at) && player.getDistanceSqToCenter(at) < 52 * 52)
            sparks.add(new VoidGuardianFx.Burst(5, 2, at.getX() + .5, at.getY() + .16, at.getZ() + .5, .08F));
        VoidGuardianFx.sendPlayer(player, sparks);
    }

    private void flee(EntityPlayerMP player, double distance) {
        if (flat(thief, den) < 5) {
            home = true;
            thief.getNavigator().clearPath();
            thief.perform(EntityGoblin.CHEER);
            tell(player, "home");
            for (Entity one : cast)
                if (one instanceof EntityGoblin && one != thief) ((EntityGoblin) one).setAttackTarget(player);
            return;
        }
        if (age < taunt) return;
        // Too far ahead: it stops to jeer until the player is nearer.
        if (distance > 30) {
            thief.getNavigator().clearPath();
            thief.faceEntity(player, 180, 40);
            thief.getLookHelper().setLookPositionWithEntity(player, 40, 40);
            if (age % 50 == 0) {
                thief.perform(EntityGoblin.CHEER);
                sound(NecroSounds.GOBLIN_MINE_CHAIN, 3F, 1F);
            }
            lastX = thief.posX;
            lastZ = thief.posZ;
            return;
        }
        double speed = distance < 8 ? 1.3 : distance < 18 ? 1.1 : .8;
        double dx = den.getX() + .5 - thief.posX, dz = den.getZ() + .5 - thief.posZ, far = Math.sqrt(dx * dx + dz * dz);
        double heading = Math.atan2(dz, dx);
        if (age % 10 == 0 || thief.getNavigator().noPath()) walk(heading, Math.min(12, far), speed);
        thief.getNavigator().setSpeed(speed);
        // Stuck among trees, against a cliff or in a lake: a goblin's leap carries it on.
        if (age % 40 == 0) {
            if ((thief.posX - lastX) * (thief.posX - lastX) + (thief.posZ - lastZ) * (thief.posZ - lastZ) < 6) leap(heading, far);
            lastX = thief.posX;
            lastZ = thief.posZ;
        }
        if (traps < 4 && distance < 14 && age % 60 == 30 && thief.onGround) {
            traps++;
            add(new EntityGoblinTrap(world), new BlockPos(thief));
            sound(NecroSounds.BLOW, .55F, 1.55F);
        }
        // Half way home it whistles for friends.
        if (!ambushed && far < way / 2) {
            ambushed = true;
            sound(NecroSounds.WAKE, 1.8F, 1.23F);
            for (EntityGoblin friend : new EntityGoblin[]{new EntityGoblinWarrior(world), new EntityGoblinTrapper(world)}) {
                BlockPos at = ring(player.posX, player.posY, player.posZ, 7, 11);
                if (at != null && add(friend, at)) friend.setAttackTarget(player);
            }
            tell(player, "friends");
        }
    }

    /** Sets off towards the den, going round to one side or the other where the straight way is shut. */
    private void walk(double heading, double reach, double speed) {
        for (double turn : new double[]{0, .6, -.6, 1.2, -1.2}) {
            int x = MathHelper.floor(thief.posX + Math.cos(heading + turn) * reach), z = MathHelper.floor(thief.posZ + Math.sin(heading + turn) * reach);
            BlockPos next = footing(x, MathHelper.floor(thief.posY), z);
            if (next != null && thief.getNavigator().tryMoveToXYZ(next.getX() + .5, next.getY(), next.getZ() + .5, speed)) return;
        }
    }

    private void leap(double heading, double far) {
        BlockPos over = null;
        for (double turn : new double[]{0, .4, -.4, .9, -.9}) {
            for (double reach = 7; over == null && reach <= 19; reach += 3) {
                int x = MathHelper.floor(thief.posX + Math.cos(heading + turn) * Math.min(reach, far));
                int z = MathHelper.floor(thief.posZ + Math.sin(heading + turn) * Math.min(reach, far));
                if (world.isBlockLoaded(new BlockPos(x, 64, z))) over = footing(x, ground(x, z), z);
            }
            if (over != null) break;
        }
        if (over == null) return;
        VoidGuardianFx.emit(world, 6, thief.posX, thief.posY + .5, thief.posZ, 8, .28);
        sound(NecroSounds.STEP, .75F, 1.5F);
        thief.getNavigator().clearPath();
        thief.setPositionAndUpdate(over.getX() + .5, over.getY(), over.getZ() + .5);
    }

    /** At home it dodges about behind the others, staying by the loot. */
    private void hide(EntityPlayerMP player) {
        if (player.getDistance(thief) < 6 && thief.getNavigator().noPath()) {
            BlockPos spot = ring(den.getX() + .5, den.getY(), den.getZ() + .5, 3, 8);
            if (spot != null && player.getDistanceSqToCenter(spot) > 20)
                thief.getNavigator().tryMoveToXYZ(spot.getX() + .5, spot.getY(), spot.getZ() + .5, 1.05);
        }
    }

    @SubscribeEvent
    public static void recovered(LivingDeathEvent event) {
        Entity victim = event.getEntityLiving(), killer = event.getSource().getTrueSource();
        if (victim.world.isRemote || !victim.getEntityData().hasUniqueId(OWNER)
                || victim.getEntityData().getBoolean(RUNNING) || killer == null) return;
        java.util.UUID owner = victim.getEntityData().getUniqueId(OWNER);
        if (owner.equals(killer.getUniqueID()) || owner.equals(Servants.ownerOf(killer)))
            victim.getEntityData().setBoolean(RECOVERED, true);
    }

    @SubscribeEvent
    public static void slippery(LivingAttackEvent event) {
        if (event.getEntityLiving().world.isRemote || !event.getEntityLiving().getEntityData().getBoolean(RUNNING)
                || event.getSource().canHarmInCreative()) return;
        event.setCanceled(true);
    }
}
