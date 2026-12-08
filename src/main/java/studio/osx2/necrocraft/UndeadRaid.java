package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Undead Raid: on some nights a band of the dead, led by a commander, walks to a player in three waves. No spiders
 * are involved. The raid is not saved: if the server stops, the dead of the raid are removed when they next load.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class UndeadRaid {
    static final String TAG = "necrocraft.undead_raid";
    static final int WAVES = 3, PAUSE = 100, TIMEOUT = 7200, ABANDON = 600;

    private static Raid current;
    private static long lastRollDay = -1;

    private UndeadRaid() {}

    static final class Raid {
        final UUID target;
        final BlockPos center;
        final Set<UUID> mobs = new LinkedHashSet<>();
        final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("necrocraft.raid.title", 1, WAVES),
                BossInfo.Color.RED, BossInfo.Overlay.NOTCHED_10);
        int wave, waveSize;
        boolean commanderSpawned;
        long started, pauseUntil, lastNear;
        @Nullable UUID commander;

        Raid(UUID target, BlockPos center, long now) {
            this.target = target;
            this.center = center;
            this.started = now;
            this.lastNear = now;
            this.bar.setDarkenSky(true);
        }
    }

    private static void clearBar(BossInfoServer bar) {
        for (EntityPlayerMP p : new ArrayList<>(bar.getPlayers())) bar.removePlayer(p);
    }

    static boolean active() { return current != null; }

    /** The mobs of a wave: how many, and of what kind. Wave 1 is plain, the last carries the commander. */
    static int waveSize(int wave) { return 5 + wave * 2; }

    static boolean start(WorldServer world, EntityPlayer player) {
        if (current != null || world.getDifficulty() == EnumDifficulty.PEACEFUL) return false;
        // The army does not come to someone inside a lair or standing on its roof.
        if (GateSystem.lair(world, player.getPosition()) || GateSystem.lair(world, player.getPosition().down())) return false;
        current = new Raid(player.getUniqueID(), player.getPosition(), world.getTotalWorldTime());
        for (EntityPlayer p : world.playerEntities)
            p.sendMessage(new TextComponentTranslation("necrocraft.raid.start", player.getDisplayName()));
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, .6F, 1.4F);
        return true;
    }

    static void stop(WorldServer world, boolean silent) {
        if (current == null) return;
        for (UUID id : current.mobs) {
            Entity mob = world.getEntityFromUuid(id);
            if (mob != null) mob.setDead();
        }
        if (current.commander != null) {
            Entity lord = world.getEntityFromUuid(current.commander);
            if (lord != null) lord.setDead();
        }
        clearBar(current.bar);
        current.bar.setVisible(false);
        current = null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer) || event.world.provider.getDimension() != 0) return;
        WorldServer world = (WorldServer) event.world;
        long now = world.getTotalWorldTime();
        if (current == null) {
            roll(world);
            return;
        }
        if (now % 10 != 0) return;
        update(world, current, now);
    }

    private static void roll(WorldServer world) {
        long time = world.getWorldTime();
        long day = time / 24000;
        if (time % 24000 < 13000 || day == lastRollDay || world.playerEntities.isEmpty()) return;
        lastRollDay = day;
        int chance = NecroCraftConfig.RAIDS.nightChance;
        if (chance <= 0 || world.rand.nextInt(100) >= chance) return;
        List<EntityPlayer> candidates = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities)
            if (player.isEntityAlive() && !player.isSpectator() && !player.isCreative() && world.canSeeSky(player.getPosition())) candidates.add(player);
        if (!candidates.isEmpty()) start(world, candidates.get(world.rand.nextInt(candidates.size())));
    }

    private static void update(WorldServer world, Raid raid, long now) {
        EntityPlayer target = world.getPlayerEntityByUUID(raid.target);
        boolean near = target != null && target.isEntityAlive() && target.getDistanceSq(raid.center) < 120 * 120;
        if (near) {
            raid.lastNear = now;
        }
        // The bar follows players near the target.
        List<EntityPlayerMP> shown = new ArrayList<>(raid.bar.getPlayers());
        for (EntityPlayerMP p : shown) if (p.getDistanceSq(target == null ? raid.center : target.getPosition()) > 100 * 100) raid.bar.removePlayer(p);
        for (EntityPlayer p : world.playerEntities)
            if (p instanceof EntityPlayerMP && p.isEntityAlive() && p.getDistanceSq(target == null ? raid.center : target.getPosition()) < 80 * 80) raid.bar.addPlayer((EntityPlayerMP) p);
        if (now - raid.started > TIMEOUT || now - raid.lastNear > ABANDON || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            for (EntityPlayer p : world.playerEntities) if (raid.bar.getPlayers().contains(p)) p.sendMessage(new TextComponentTranslation("necrocraft.raid.fail"));
            stop(world, false);
            return;
        }
        int alive = 0;
        Iterator<UUID> it = raid.mobs.iterator();
        while (it.hasNext()) {
            Entity mob = world.getEntityFromUuid(it.next());
            if (mob != null && mob.isEntityAlive()) {
                alive++;
                if (mob instanceof EntityLiving && ((EntityLiving) mob).getAttackTarget() == null && target != null && near)
                    ((EntityLiving) mob).setAttackTarget(target);
            } else if (mob != null) it.remove();
            else if (!world.isBlockLoaded(raid.center)) alive++;
            else it.remove();
        }
        Entity lord = raid.commander == null ? null : world.getEntityFromUuid(raid.commander);
        boolean lordAlive = lord != null && lord.isEntityAlive();
        if (raid.commander != null && lord == null && !world.isBlockLoaded(raid.center)) lordAlive = true;
        if (lordAlive) alive++;
        raid.bar.setPercent(raid.waveSize <= 0 ? 1F : Math.max(0F, Math.min(1F, alive / (float) raid.waveSize)));
        if (alive > 0) return;
        if (raid.commanderSpawned) {
            victory(world, raid);
            return;
        }
        if (raid.pauseUntil == 0) {
            raid.pauseUntil = now + PAUSE;
            return;
        }
        if (now < raid.pauseUntil || target == null) return;
        raid.pauseUntil = 0;
        spawnWave(world, raid, target);
    }

    private static void spawnWave(WorldServer world, Raid raid, EntityPlayer target) {
        raid.wave++;
        boolean last = raid.wave >= WAVES;
        int count = waveSize(raid.wave);
        raid.waveSize = count + (last ? 1 : 0);
        raid.bar.setName(new TextComponentTranslation("necrocraft.raid.title", raid.wave, WAVES));
        raid.bar.setPercent(1F);
        for (int i = 0; i < count; i++) {
            EntityLiving mob = soldier(world, raid.wave, i);
            if (place(world, mob, target)) {
                mob.getEntityData().setBoolean(TAG, true);
                mob.enablePersistence();
                mob.setAttackTarget(target);
                if (world.spawnEntity(mob)) raid.mobs.add(mob.getUniqueID());
            }
        }
        if (last) {
            EntityZombie commander = commander(world);
            if (place(world, commander, target)) {
                commander.getEntityData().setBoolean(TAG, true);
                commander.enablePersistence();
                commander.setAttackTarget(target);
                if (world.spawnEntity(commander)) raid.commander = commander.getUniqueID();
            }
            raid.commanderSpawned = true;
        }
        for (EntityPlayerMP p : raid.bar.getPlayers())
            p.sendStatusMessage(new TextComponentTranslation(last ? "necrocraft.raid.last" : "necrocraft.raid.wave", raid.wave, WAVES), true);
        world.playSound(null, target.getPosition(), SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 1.2F, .5F);
    }

    private static boolean place(WorldServer world, EntityLiving mob, EntityPlayer target) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, radius = 20 + world.rand.nextDouble() * 9;
            BlockPos column = new BlockPos(target.posX + Math.cos(angle) * radius, 0, target.posZ + Math.sin(angle) * radius);
            if (!world.isBlockLoaded(column)) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            // Under a lair hanging in the sky the ground is looked for next to the player, not on its roof.
            if (top.getY() - target.posY > 64) top = GateSystem.ground(world, column.getX(), column.getZ(), (int) target.posY);
            if (top == null || world.getBlockState(top.down()).getMaterial().isLiquid() || Math.abs(top.getY() - target.posY) > 14
                    || GateSystem.lair(world, top.down())) continue;
            mob.setPosition(top.getX() + .5, top.getY(), top.getZ() + .5);
            return true;
        }
        return false;
    }

    private static EntityLiving soldier(WorldServer world, int wave, int slot) {
        EntityLiving mob;
        if (wave == 1 || slot % 3 == 0) {
            EntityZombie zombie = new EntityZombie(world);
            zombie.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(wave >= 3 ? Items.IRON_SWORD : Items.STONE_SWORD));
            mob = zombie;
        } else if (wave == 3 && slot % 3 == 1) {
            mob = new EntityStray(world);
        } else {
            mob = new EntitySkeleton(world);
            mob.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }
        mob.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        if (wave >= 2) mob.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        mob.setDropChance(EntityEquipmentSlot.HEAD, 0);
        mob.setDropChance(EntityEquipmentSlot.CHEST, 0);
        mob.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        return mob;
    }

    private static EntityZombie commander(WorldServer world) {
        EntityZombie lord = new EntityZombie(world);
        lord.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        lord.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        lord.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        lord.setItemStackToSlot(EntityEquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        lord.setItemStackToSlot(EntityEquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) lord.setDropChance(slot, 0);
        lord.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(80);
        lord.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
        lord.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.6);
        lord.setHealth(80);
        lord.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 1000000, 0, false, false));
        return lord;
    }

    private static void victory(WorldServer world, Raid raid) {
        List<EntityPlayerMP> winners = new ArrayList<>(raid.bar.getPlayers());
        for (EntityPlayerMP player : winners) {
            player.sendMessage(new TextComponentTranslation("necrocraft.raid.victory"));
            SystemQuests.event(player, SystemQuests.Kind.RAID, 1);
            player.addExperience(60);
            ItemStack essence = new ItemStack(SpiderQueenLoot.Items.ESSENCE, 1 + world.rand.nextInt(2));
            ItemStack gold = new ItemStack(Items.GOLD_INGOT, 6 + world.rand.nextInt(6));
            for (ItemStack reward : new ItemStack[]{essence, gold}) {
                if (!player.addItemStackToInventory(reward)) world.spawnEntity(new EntityItem(world, player.posX, player.posY + .5, player.posZ, reward));
            }
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.PLAYERS, 1, 1.2F);
        }
        clearBar(raid.bar);
        raid.bar.setVisible(false);
        current = null;
    }

    /** Fallen raiders whose raid is gone (a restart) simply disappear. */
    @SubscribeEvent
    public static void orphans(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (entity.world.isRemote || !entity.getEntityData().getBoolean(TAG)) return;
        if (current == null) event.setCanceled(true);
    }
}
