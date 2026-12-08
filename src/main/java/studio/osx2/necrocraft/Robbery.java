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
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * "The robbery of the System": a goblin snatches the player's System token and runs home to its tribe, glowing, dropping
 * traps and calling friends, and waiting up if it gets too far ahead, so that the player follows it in. It cannot be
 * stopped on the way; among its own it can. No block of the world is touched and nothing is taken from the inventory.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
final class Robbery {
    /** On a thief who is still on the way: blows do not stop it. */
    private static final String RUNNING = "NecroCraftRobber", STRUCK = "NecroCraftRobberStruck";

    private final WorldServer world;
    private final List<Entity> cast;
    private final String mark;
    private final ArrayDeque<double[]> trail = new ArrayDeque<>();
    private EntityGoblinGatherer thief;
    private BlockPos den;
    private int age, traps, taunt, struck;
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
        // A gold name that is always shown, besides the glow: it has to be seen from afar.
        thief.setCustomNameTag("\u00a7e\u00a7l\u25bc " + new TextComponentTranslation("necrocraft.challenge.runner").getUnformattedText() + " \u25bc");
        thief.setAlwaysRenderNameTag(true);
        thief.setGlowing(true);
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
    private static String arrow(EntityPlayerMP player, Entity to) {
        float wanted = (float) Math.toDegrees(Math.atan2(to.posZ - player.posZ, to.posX - player.posX)) - 90;
        int index = Math.floorMod(Math.round(MathHelper.wrapDegrees(wanted - player.rotationYaw) / 45), 8);
        return "↑↗→↘↓↙←↖".substring(index, index + 1);
    }

    /** 0 while it goes on, 1 when the token is won back, -1 when the thief is lost. */
    int step(EntityPlayerMP player) {
        if (thief.getHealth() <= 0 || thief.isDead && thief.deathTime > 0) {
            // The thief's own sack goes to the winner.
            thief.entityDropItem(new net.minecraft.item.ItemStack(Items.EMERALD, 3 + world.rand.nextInt(4)), .5F);
            thief.entityDropItem(new net.minecraft.item.ItemStack(Items.GOLD_INGOT, 2 + world.rand.nextInt(3)), .5F);
            return 1;
        }
        if (!thief.isAddedToWorld() || player.getDistanceSq(thief) > 150 * 150) return -1;
        age++;
        double distance = player.getDistance(thief);
        if (!robbed) {
            if (distance > 1.9 && age < 100) {
                if (age % 5 == 1) thief.getNavigator().tryMoveToEntityLiving(player, 1.4);
                return 0;
            }
            robbed = true;
            thief.perform(EntityGoblin.CHEER);
            sound(SoundEvents.ENTITY_ITEM_PICKUP, 1.5F, .6F);
            sound(NecroSounds.GOBLIN_LAUGH, 1.8F, 1.1F);
            tell(player, "snatched");
            taunt = age + 24;
            lastX = thief.posX;
            lastZ = thief.posZ;
            return 0;
        }
        if (age % 10 == 0)
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.challenge.robbery." + (home ? "den" : "chase"),
                    arrow(player, thief), (int) distance), true);
        mark(player);
        if (home) hide(player);
        else flee(player, distance);
        return 0;
    }

    /** Gold sparks along the way it went, and a pillar of light over its head. */
    private void mark(EntityPlayerMP player) {
        if (age % 8 == 0 && !home) {
            trail.addLast(new double[]{thief.posX, thief.posY, thief.posZ});
            if (trail.size() > 40) trail.removeFirst();
        }
        if (age % 5 != 0) return;
        if (age % 10 == 0) for (double[] at : trail)
            world.spawnParticle(player, EnumParticleTypes.FIREWORKS_SPARK, true, at[0], at[1] + .25, at[2], 4, .15, .12, .15, .01);
        for (int up = 3; up < 22; up++)
            world.spawnParticle(player, EnumParticleTypes.FLAME, true, thief.posX, thief.posY + up, thief.posZ, 3, .08, .35, .08, 0);
    }

    private void flee(EntityPlayerMP player, double distance) {
        if (flat(thief, den) < 5) {
            home = true;
            thief.getEntityData().removeTag(RUNNING);
            thief.getNavigator().clearPath();
            thief.perform(EntityGoblin.CHEER);
            trail.clear();
            tell(player, "home");
            for (Entity one : cast)
                if (one instanceof EntityGoblin && one != thief) ((EntityGoblin) one).setAttackTarget(player);
            return;
        }
        if (thief.getEntityData().getBoolean(STRUCK)) {
            thief.getEntityData().removeTag(STRUCK);
            if (age >= struck) {
                struck = age + 60;
                thief.addPotionEffect(new PotionEffect(MobEffects.SPEED, 30, 1));
                sound(NecroSounds.GOBLIN_HURT, 1.4F, 1.1F);
                world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, thief.posX, thief.posY + 1, thief.posZ, 20, .4, .5, .4, 0);
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.challenge.robbery.slippery"), true);
            }
        }
        if (age < taunt) return;
        // Too far ahead: it stops to jeer until the player is nearer.
        if (distance > 30) {
            thief.getNavigator().clearPath();
            thief.faceEntity(player, 180, 40);
            thief.getLookHelper().setLookPositionWithEntity(player, 40, 40);
            if (age % 50 == 0) {
                thief.perform(EntityGoblin.CHEER);
                sound(NecroSounds.GOBLIN_LAUGH, 3F, 1F);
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
            sound(SoundEvents.BLOCK_ANVIL_PLACE, .4F, 1.9F);
        }
        // Half way home it whistles for friends.
        if (!ambushed && far < way / 2) {
            ambushed = true;
            sound(SoundEvents.BLOCK_NOTE_FLUTE, 3F, 1.8F);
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
                over = footing(x, ground(x, z), z);
            }
            if (over != null) break;
        }
        // Nowhere to land that looks right: it scrambles through all the same.
        if (over == null) {
            int x = MathHelper.floor(thief.posX + Math.cos(heading) * Math.min(10, far)), z = MathHelper.floor(thief.posZ + Math.sin(heading) * Math.min(10, far));
            over = new BlockPos(x, ground(x, z), z);
        }
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, thief.posX, thief.posY + .6, thief.posZ, 20, .3, .5, .3, .02);
        sound(SoundEvents.ENTITY_SLIME_JUMP, 1.5F, 1.4F);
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
        if (age % 100 == 0) thief.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 120, 0, true, false));
    }

    @SubscribeEvent
    public static void slippery(LivingAttackEvent event) {
        if (event.getEntityLiving().world.isRemote || !event.getEntityLiving().getEntityData().getBoolean(RUNNING)
                || event.getSource().canHarmInCreative()) return;
        event.getEntityLiving().getEntityData().setBoolean(STRUCK, true);
        event.setCanceled(true);
    }
}
