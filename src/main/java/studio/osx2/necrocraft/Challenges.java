package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The quests that need a stage of their own: a duel without servants, a fallen star, the night's mark, a crystal to hold
 * and a thief to run down (see Robbery). Nothing here is saved: leaving, dying or running out of time ends the attempt, and it may be
 * begun again the same day.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class Challenges {
    /** Marks everything a challenge brings into the world. */
    private static final String TAG = "NecroCraftChallenge";
    private static final String DUELIST = "NecroCraftDuelist";
    private static final int[] WAVES = {4, 5, 6};

    private static final class Run {
        SystemQuests.Quest quest;
        WorldServer world;
        BossInfoServer bar;
        final List<Entity> cast = new ArrayList<>();
        BlockPos point;
        EntityArmorStand crystal;
        Robbery robbery;
        boolean standalone;
        int age, limit, wave, health = 100;
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static boolean casting;

    private Challenges() {}

    static boolean running(EntityPlayerMP player, SystemQuests.Quest quest) {
        Run run = RUNS.get(player.getUniqueID());
        return run != null && run.quest == quest;
    }

    private static void say(EntityPlayerMP player, String key, Object... values) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.challenge." + key, values), true);
    }

    private static TextComponentTranslation name(SystemQuests.Quest quest) {
        return new TextComponentTranslation("necrocraft.system.quest." + quest.id + ".name");
    }

    /** Begins the stage of a quest the player holds. */
    static boolean start(EntityPlayerMP player, SystemQuests.Quest quest) {
        return start(player, quest, false);
    }

    static boolean robberyRunning() {
        for(Run run : RUNS.values())if(run.quest==SystemQuests.Quest.MANHUNT)return true;
        return false;
    }

    private static void setNext(EntityPlayerMP player, BestiaryProgress progress) {
        progress.system.setLong("RobberyNext",player.getServerWorld().getTotalWorldTime()
                + 24000L*(6+player.getRNG().nextInt(3)));
    }

    static boolean startRobbery(EntityPlayerMP player) {
        BestiaryProgress progress=BestiaryProgress.get(player);
        if(progress==null || !player.isEntityAlive() || GoblinInvasion.running() ||
                RUNS.containsKey(player.getUniqueID()))return false;
        if(!start(player,SystemQuests.Quest.MANHUNT,true))return false;
        setNext(player,progress);
        return true;
    }


    // One world day here and in the raid scheduler is 24,000 simulation ticks.
    private static void robberyClock(EntityPlayerMP p) {
        if(p.dimension!=0 || p.ticksExisted<100 || p.ticksExisted%100!=0 || p.isCreative()
                || p.isSpectator() || !p.isEntityAlive())return;
        BestiaryProgress progress=BestiaryProgress.get(p);
        if(progress==null)return; // Virtual token belongs to this profile; a loss forfeits only the chase loot.
        long due=progress.system.getLong("RobberyNext");
        if(due<=0){setNext(p,progress);return;}
        WorldServer w=p.getServerWorld();
        if(w.getTotalWorldTime()<due || w.getDifficulty()==EnumDifficulty.PEACEFUL ||
                progress.system.getInteger("ZoneTicks")>0 || RUNS.containsKey(p.getUniqueID()) ||
                GoblinInvasion.running() || GateSystem.lair(w,p.getPosition()) ||
                GateSystem.lair(w,p.getPosition().down()) || !w.canSeeSky(p.getPosition()))return;
        // A missing hideout should neither burn the date nor keep trying every tick.
        if(w.getTotalWorldTime()<progress.system.getLong("RobberyRetry"))return;
        if(!startRobbery(p))progress.system.setLong("RobberyRetry",w.getTotalWorldTime()+1200);
        else progress.system.removeTag("RobberyRetry");
    }

    private static boolean start(EntityPlayerMP player, SystemQuests.Quest quest, boolean standalone) {
        WorldServer world = player.getServerWorld();
        if (RUNS.containsKey(player.getUniqueID())) {
            say(player, "busy");
            return false;
        }
        if (player.isCreative() || player.isSpectator() || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            say(player, "survival");
            return false;
        }
        if (world.provider.getDimension() != 0 || GateSystem.lair(world, player.getPosition())
                || GateSystem.lair(world, player.getPosition().down())) {
            say(player, "open_sky");
            return false;
        }
        Run run = new Run();
        run.quest = quest;
        run.standalone = standalone;
        run.world = world;
        run.point = player.getPosition();
        casting = true;
        try {
            if (!set(player, run)) {
                clear(run);
                say(player, "no_room");
                return false;
            }
        } finally {
            casting = false;
        }
        run.bar = new BossInfoServer(name(quest), quest == SystemQuests.Quest.BASTION ? BossInfo.Color.BLUE : BossInfo.Color.PURPLE,
                BossInfo.Overlay.PROGRESS);
        run.bar.addPlayer(player);
        // Teammates standing by see the bar and are told what has begun.
        for (EntityPlayerMP mate : HunterTeam.nearMates(player)) {
            run.bar.addPlayer(mate);
            BestiaryProgressNetwork.sendNotice(mate, 1, name(quest),
                    new TextComponentTranslation("necrocraft.team.helping", player.getName()));
        }
        RUNS.put(player.getUniqueID(), run);
        BestiaryProgressNetwork.sendNotice(player, 1, name(quest),
                new TextComponentTranslation("necrocraft.challenge." + quest.id + ".begin"));
        world.playSound(null, player.getPosition(), quest == SystemQuests.Quest.MANHUNT ? NecroSounds.GOBLIN_MINE_CHAIN : SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, .35F, 1.5F);
        return true;
    }

    private static boolean set(EntityPlayerMP player, Run run) {
        WorldServer world = run.world;
        switch (run.quest) {
            case DUEL: {
                run.limit = 3600;
                EntityLiving hunter = hunter(world, 70, 6, .3);
                hunter.getEntityData().setBoolean(DUELIST, true);
                hunter.setGlowing(true);
                if (!put(world, hunter, player, 8, 14)) return false;
                run.cast.add(hunter);
                hunter.setAttackTarget(player);
                return true;
            }
            case FALLING_STAR: {
                run.limit = 6000;
                if (!SoulMeteor.fall(world, player)) return false;
                run.point = SoulMeteor.lastCore;
                run.cast.addAll(SoulMeteor.lastGuards);
                return true;
            }
            case MARK:
                run.limit = 3600;
                return true;
            case BASTION: {
                run.limit = 7200;
                BlockPos at = footing(world, player, 4, 7);
                if (at == null) return false;
                run.point = at;
                EntityArmorStand crystal = new EntityArmorStand(world, at.getX() + .5, at.getY(), at.getZ() + .5);
                NBTTagCompound look = crystal.writeToNBT(new NBTTagCompound());
                look.setBoolean("Invisible", true);
                look.setBoolean("Marker", true);
                look.setBoolean("NoGravity", true);
                crystal.readFromNBT(look);
                crystal.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(LairDecor.NECRO_CRYSTAL));
                crystal.getEntityData().setBoolean(TAG, true);
                if (!world.spawnEntity(crystal)) return false;
                run.crystal = crystal;
                return true;
            }
            case MANHUNT:
                run.limit = Robbery.TIME;
                run.robbery = Robbery.begin(world, player, run.cast, TAG);
                return run.robbery != null;
            default:
                return false;
        }
    }

    private static void clearTasks(EntityAITasks tasks) {
        for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(tasks.taskEntries)) tasks.removeTask(entry.action);
    }

    private static void prepare(EntityLiving mob, double health, double damage, double speed) {
        mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(health);
        if (damage > 0) mob.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(damage);
        mob.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(speed);
        mob.setHealth((float) health);
        mob.enablePersistence();
        mob.getEntityData().setBoolean(TAG, true);
    }

    private static EntityLiving hunter(WorldServer world, double health, double damage, double speed) {
        EntityWitherSkeleton hunter = new EntityWitherSkeleton(world);
        hunter.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hunter.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        prepare(hunter, health, damage, speed);
        hunter.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        return hunter;
    }

    /** A free spot on solid ground in a ring around the player. */
    private static BlockPos footing(WorldServer world, EntityPlayer player, int from, int to) {
        for (int attempt = 0; attempt < 30; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = from + world.rand.nextDouble() * (to - from);
            BlockPos column = new BlockPos(player.posX + Math.cos(angle) * range, player.posY, player.posZ + Math.sin(angle) * range);
            if (!world.isBlockLoaded(column)) continue;
            for (int dy = 8; dy >= -8; dy--) {
                BlockPos pos = column.up(dy);
                if (!world.getBlockState(pos.down()).getMaterial().isSolid()) continue;
                boolean room = true;
                for (int y = 0; y < 3; y++) room &= world.isAirBlock(pos.up(y));
                if (room) return pos;
            }
        }
        return null;
    }

    private static boolean put(WorldServer world, EntityLiving mob, EntityPlayer player, int from, int to) {
        BlockPos pos = footing(world, player, from, to);
        if (pos == null) return false;
        mob.setLocationAndAngles(pos.getX() + .5, pos.getY(), pos.getZ() + .5, world.rand.nextFloat() * 360, 0);
        if (!world.spawnEntity(mob)) return false;
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, mob.posX, mob.posY + 1, mob.posZ, 25, .3, .7, .3, .02);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ the run

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        robberyClock(player);
        if (player.ticksExisted % 20 == 0) arrive(player);
        Run run = RUNS.get(player.getUniqueID());
        if (run == null) return;
        if (!player.isEntityAlive() || player.world != run.world || player.isSpectator()
                || run.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            fail(player, "lost");
            return;
        }
        run.age++;
        casting = true;
        try {
            step(player, run);
        } finally {
            casting = false;
        }
    }

    private static void step(EntityPlayerMP player, Run run) {
        WorldServer world = run.world;
        run.cast.removeIf(entity -> entity.isDead);
        switch (run.quest) {
            case DUEL: {
                if (run.cast.isEmpty()) {
                    win(player);
                    return;
                }
                EntityLiving hunter = (EntityLiving) run.cast.get(0);
                hunter.setAttackTarget(player);
                run.bar.setPercent(hunter.getHealth() / hunter.getMaxHealth());
                if (player.getDistanceSq(hunter) > 40 * 40) {
                    fail(player, "fled");
                    return;
                }
                break;
            }
            case FALLING_STAR: {
                run.bar.setPercent(1 - run.age / (float) run.limit);
                boolean there = player.getDistanceSqToCenter(run.point) < 14 * 14;
                if (run.cast.isEmpty() && there) {
                    win(player);
                    return;
                }
                if (run.age % 40 == 0) {
                    say(player, "star", (int) Math.sqrt(player.getDistanceSqToCenter(run.point)), run.cast.size());
                    world.spawnParticle(player, EnumParticleTypes.END_ROD, true, run.point.getX() + .5, run.point.getY() + 9,
                            run.point.getZ() + .5, 40, .2, 6, .2, .01);
                }
                break;
            }
            case MARK: {
                run.bar.setPercent(1 - run.age / (float) run.limit);
                if (run.age % 160 == 20 && run.cast.size() < 8) {
                    for (int i = 0; i < 2; i++) {
                        EntityLiving mob = world.rand.nextInt(3) == 0 ? hunter(world, 20, 4, .27) : new EntityHusk(world);
                        if (mob instanceof EntityHusk) prepare(mob, 22, 3, .26);
                        mob.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
                        if (put(world, mob, player, 9, 16)) run.cast.add(mob);
                    }
                }
                for (Entity entity : run.cast) ((EntityLiving) entity).setAttackTarget(player);
                world.spawnParticle(EnumParticleTypes.REDSTONE, player.posX, player.posY + 2.5, player.posZ, 3, .1, .1, .1, 0);
                if (run.age >= run.limit) {
                    win(player);
                    return;
                }
                break;
            }
            case BASTION: {
                if (!hold(player, run)) return;
                break;
            }
            case MANHUNT: {
                int outcome = run.robbery.step(player, true);
                run.bar.setPercent(run.robbery.remaining() / (float) run.limit);
                if (outcome > 0) {
                    win(player);
                    return;
                }
                if (outcome < 0) {
                    fail(player, outcome == -2 ? "time" : "escaped");
                    return;
                }
                return;
            }
            default:
                break;
        }
        if (run.age >= run.limit) fail(player, "time");
    }

    private static boolean hold(EntityPlayerMP player, Run run) {
        WorldServer world = run.world;
        double x = run.point.getX() + .5, y = run.point.getY(), z = run.point.getZ() + .5;
        if (player.getDistanceSq(x, y, z) > 45 * 45) {
            fail(player, "fled");
            return false;
        }
        if (run.cast.isEmpty() && run.age > 40) {
            if (run.wave == WAVES.length) {
                win(player);
                return false;
            }
            for (int i = 0; i < WAVES[run.wave]; i++) {
                EntityHusk husk = new EntityHusk(world);
                prepare(husk, 18, 3, .23);
                // Their eyes are on the crystal; only someone standing in the way is struck.
                clearTasks(husk.targetTasks);
                BlockPos at = footing(world, player, 11, 17);
                if (at == null) continue;
                husk.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                if (world.spawnEntity(husk)) run.cast.add(husk);
            }
            run.wave++;
            say(player, "wave", run.wave, WAVES.length);
        }
        for (Entity entity : run.cast) {
            EntityLiving mob = (EntityLiving) entity;
            if (mob.getDistanceSq(player) < 12) mob.setAttackTarget(player);
            else {
                mob.setAttackTarget(null);
                if (run.age % 20 == 0) mob.getNavigator().tryMoveToXYZ(x, y, z, 1);
            }
            if (run.age % 20 == 0 && mob.getDistanceSq(x, y, z) < 6.5) {
                run.health -= 3;
                world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, x, y + 1.2, z, 20, .3, .3, .3, .1);
                world.playSound(null, run.point, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, .8F, 1.4F);
            }
        }
        if (run.age % 5 == 0) world.spawnParticle(EnumParticleTypes.END_ROD, x, y + 1.6, z, 2, .25, .5, .25, .01);
        run.bar.setPercent(Math.max(0, run.health) / 100F);
        if (run.health <= 0) {
            fail(player, "crystal");
            return false;
        }
        return true;
    }

    private static void win(EntityPlayerMP player) {
        Run run = RUNS.remove(player.getUniqueID());
        if (run == null) return;
        SystemQuests.Kind kind = run.quest.kind;
        clear(run);
        if (run.standalone)
            BestiaryProgressNetwork.sendNotice(player, 0, name(run.quest), new TextComponentTranslation("necrocraft.challenge.robbery.recovered"));
        else SystemQuests.event(player, kind, 1);
        BestiaryProgressNetwork.sendSystem(player);
    }

    private static void fail(EntityPlayerMP player, String why) {
        Run run = RUNS.remove(player.getUniqueID());
        if (run == null) return;
        clear(run);
        BestiaryProgressNetwork.sendNotice(player, 1, new TextComponentTranslation("necrocraft.challenge.failed"),
                new TextComponentTranslation("necrocraft.challenge.failed." + why));
        BestiaryProgressNetwork.sendSystem(player);
    }

    private static void clear(Run run) {
        // A fallen star's guards belong to the crater and stay there.
        if (run.quest != SystemQuests.Quest.FALLING_STAR) for (Entity entity : run.cast) if (!entity.isDead) {
            if (run.quest == SystemQuests.Quest.MANHUNT)
                VoidGuardianFx.emit(run.world, 6, entity.posX, entity.posY + .5, entity.posZ, 4, .18);
            else run.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, entity.posX, entity.posY + 1, entity.posZ, 15, .3, .6, .3, .02);
            entity.setDead();
        }
        if (run.crystal != null) run.crystal.setDead();
        if (run.bar != null) for (EntityPlayerMP viewer : new ArrayList<>(run.bar.getPlayers())) run.bar.removePlayer(viewer);
    }

    static void clearSession() { RUNS.clear(); }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        Run run = RUNS.remove(event.player.getUniqueID());
        if (run != null) clear(run);
    }

    /** Whatever was saved with a chunk belongs to an attempt that is over. */
    @SubscribeEvent
    public static void join(EntityJoinWorldEvent event) {
        if (!event.getWorld().isRemote && !casting && event.getEntity().getEntityData().getBoolean(TAG)) event.setCanceled(true);
    }

    /** A duel is fought alone: no servant's blow reaches the duellist. */
    @SubscribeEvent
    public static void alone(LivingAttackEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (source != null && event.getEntityLiving().getEntityData().getBoolean(DUELIST) && Servants.ownerOf(source) != null)
            event.setCanceled(true);
    }

    // ------------------------------------------------------------------------------------------------ the parrot

    /** While the parrot is flown, it notes the first gate or nest it comes upon. */
    static void scout(EntityPlayerMP owner, EntityParrot parrot) {
        if (!SystemQuests.wants(owner, SystemQuests.Quest.SKY_EYES)) return;
        BestiaryProgress progress = BestiaryProgress.get(owner);
        long day = SystemQuests.day(owner);
        if (progress == null || progress.system.getLong("ScoutDay") == day + 1) return;
        BlockPos found = null;
        for (EntityGate gate : parrot.world.getEntitiesWithinAABB(EntityGate.class, parrot.getEntityBoundingBox().grow(24)))
            found = gate.getPosition();
        if (found == null) for (SpiderNests.Nest nest : SpiderNests.get(parrot.world).nests)
            if (!nest.cleared && parrot.getDistanceSqToCenter(nest.chest) < 28 * 28) found = nest.chest;
        if (found == null) return;
        progress.system.setLong("ScoutDay", day + 1);
        progress.system.setLong("ScoutPos", found.toLong());
        BestiaryProgressNetwork.sendNotice(owner, 0, name(SystemQuests.Quest.SKY_EYES),
                new TextComponentTranslation("necrocraft.challenge.spotted", found.getX(), found.getZ()));
    }

    private static void arrive(EntityPlayerMP player) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || progress.system.getLong("ScoutDay") != SystemQuests.day(player) + 1
                || !SystemQuests.wants(player, SystemQuests.Quest.SKY_EYES)) return;
        BlockPos pos = BlockPos.fromLong(progress.system.getLong("ScoutPos"));
        double dx = player.posX - pos.getX(), dz = player.posZ - pos.getZ();
        if (player.dimension == 0 && dx * dx + dz * dz < 12 * 12) SystemQuests.event(player, SystemQuests.Kind.SCOUT, 1);
    }
}
