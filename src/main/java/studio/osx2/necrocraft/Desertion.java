package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The deserter: a tamed goblin sent to rob its own tribe. Mostly it comes back with their goods; sometimes it is caught,
 * caged and guarded, and its owner has ten minutes to kill the guards and open the cage. Too late, and it crawls home on
 * its own, hurt and with empty hands. The goblin is never lost for good.
 *
 * <p>Cage, prisoner and guards stand only while the owner is near. What is remembered is the place, the time left and
 * how many guards still live; each time they are set out anew, and any left over from before are removed.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class Desertion {
    static final int CHANCE = 35, TIME = 600, AWAY = 150, GUARDS = 4;
    private static final String KEY = "Desertion", OWNER = "NecroCraftDesertionOwner", SCENE = "NecroCraftDesertionScene",
            GUARD = "NecroCraftDesertionGuard";
    /** A camp this near is where they take it; failing that, to a halt of their own not far from the owner. */
    private static final int CAMP_REACH = 600, SET_OUT = 64, PUT_AWAY = 110;

    private Desertion() {}

    static boolean held(BestiaryProgress progress) { return progress.system.hasKey(KEY); }

    /** Their goods, when it gets away with them. */
    static List<ItemStack> loot(WorldServer world) {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(Items.EMERALD, 4 + world.rand.nextInt(6)));
        out.add(new ItemStack(Items.GOLD_INGOT, 3 + world.rand.nextInt(5)));
        out.add(new ItemStack(Items.IRON_INGOT, 3 + world.rand.nextInt(6)));
        out.add(new ItemStack(Items.LEATHER, 2 + world.rand.nextInt(6)));
        out.add(new ItemStack(GoblinDecor.PROP, 1, world.rand.nextInt(EntityGoblinProp.KINDS.length - 1)));
        if (world.rand.nextInt(3) == 0) out.add(new ItemStack(Items.DIAMOND, 1 + world.rand.nextInt(2)));
        return out;
    }

    /** Caught with the loot in its arms. */
    static void caught(EntityPlayerMP owner) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null || held(progress)) return;
        WorldServer world = owner.getServer().getWorld(0);
        BlockPos at = prison(owner, world);
        NBTTagCompound quest = new NBTTagCompound();
        quest.setInteger("X", at.getX());
        quest.setInteger("Z", at.getZ());
        quest.setInteger("Left", TIME);
        quest.setInteger("Guards", GUARDS);
        NBTTagList bag = new NBTTagList();
        for (ItemStack stack : loot(world)) bag.appendTag(stack.writeToNBT(new NBTTagCompound()));
        quest.setTag("Loot", bag);
        // never the number of an earlier time, whose leftovers may still lie in some chunk
        quest.setInteger("Scene", -1);
        progress.system.setTag(KEY, quest);
        int far = (int) Math.sqrt(owner.getDistanceSq(at.getX(), owner.posY, at.getZ()));
        PenaltySystem.announce(owner, "necrocraft.deserter.caught", at.getX(), at.getZ(), far, TIME / 60);
        owner.world.playSound(null, owner.posX, owner.posY, owner.posZ, NecroSounds.GOBLIN_HURT, SoundCategory.PLAYERS, 1F, .8F);
    }

    private static BlockPos prison(EntityPlayerMP owner, WorldServer world) {
        BlockPos best = null;
        for (BlockPos camp : GoblinCamps.get(world).standing()) {
            // a little before the fire, where the ground of every camp is open
            BlockPos spot = new BlockPos(camp.getX(), 0, camp.getZ() - 9);
            double far = flat(owner, spot);
            if (far < CAMP_REACH && (best == null || far < flat(owner, best))) best = spot;
        }
        if (best != null) return best;
        BlockPos spot = null;
        // dry land if there is any about
        for (int i = 0; i < 40; i++) {
            double angle = world.rand.nextDouble() * Math.PI * 2, range = 90 + world.rand.nextInt(40);
            spot = new BlockPos(owner.posX + Math.cos(angle) * range, 0, owner.posZ + Math.sin(angle) * range);
            Biome biome = world.getBiomeProvider().getBiome(spot);
            if (!BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN) && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)) break;
        }
        return spot;
    }

    /** Where there is nothing but water they tie a few planks together. */
    private static BlockPos raft(WorldServer world, int x, int z) {
        BlockPos top = world.getHeight(new BlockPos(x, 0, z));
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos at = top.add(dx, -1, dz);
                if (world.getBlockState(at).getMaterial().isLiquid() || world.isAirBlock(at))
                    world.setBlockState(at, Blocks.PLANKS.getStateFromMeta(1));
            }
        return top;
    }

    private static double flat(Entity from, BlockPos to) {
        double dx = to.getX() + .5 - from.posX, dz = to.getZ() + .5 - from.posZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @SubscribeEvent
    public static void second(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 20 != 0) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(owner);
        // The time stands still behind gates and in the penalty zone.
        if (progress == null || !held(progress) || !owner.isEntityAlive() || owner.dimension != 0 || owner.isSpectator()) return;
        NBTTagCompound quest = progress.system.getCompoundTag(KEY);
        int left = quest.getInteger("Left") - 1;
        quest.setInteger("Left", left);
        WorldServer world = owner.getServerWorld();
        if (left <= 0) {
            end(owner, progress, false);
            return;
        }
        BlockPos at = new BlockPos(quest.getInteger("X"), 0, quest.getInteger("Z"));
        double far = flat(owner, at);
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.deserter." + (quest.getInteger("Guards") > 0 ? "way" : "open"),
                arrow(owner, at), (int) far, String.format("%d:%02d", left / 60, left % 60)), true);
        boolean out = quest.getBoolean("Out");
        if (!out && far < SET_OUT && world.isBlockLoaded(new BlockPos(at.getX(), 64, at.getZ()))) setOut(owner, world, progress, quest);
        else if (out && far > PUT_AWAY) {
            putAway(world, owner);
            forget(quest);
        } else if (out && owner.ticksExisted % 200 == 0 && find(world, owner, quest.getInteger("Scene")).isEmpty()) {
            // lost with an unloaded chunk or a restart: set it out again
            forget(quest);
        }
    }

    /** Nothing stands any more; what an unloaded chunk still holds must not come back beside the next setting out. */
    private static void forget(NBTTagCompound quest) {
        quest.setBoolean("Out", false);
        quest.setInteger("Scene", -1);
    }

    /** Which way to turn, as an arrow. */
    private static String arrow(EntityPlayerMP player, BlockPos to) {
        float wanted = (float) Math.toDegrees(Math.atan2(to.getZ() + .5 - player.posZ, to.getX() + .5 - player.posX)) - 90;
        int index = Math.floorMod(Math.round(MathHelper.wrapDegrees(wanted - player.rotationYaw) / 45), 8);
        return "↑↗→↘↓↙←↖".substring(index, index + 1);
    }

    /** The ground at this column, under whatever trees and roofs of leaves; null on water. */
    private static BlockPos ground(WorldServer world, int x, int z) {
        BlockPos pos = world.getHeight(new BlockPos(x, 0, z));
        while (pos.getY() > 1) {
            Material material = world.getBlockState(pos.down()).getMaterial();
            if (material.isLiquid()) return null;
            if (material.blocksMovement() && material != Material.LEAVES && !world.getBlockState(pos.down()).getBlock().isWood(world, pos.down())) break;
            pos = pos.down();
        }
        return world.getBlockState(pos).getMaterial().blocksMovement() || world.getBlockState(pos.up()).getMaterial().blocksMovement() ? null : pos;
    }

    private static BlockPos near(WorldServer world, int x, int z, int reach) {
        for (int r = 0; r <= reach; r++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos found = ground(world, x + dx, z + dz);
                    if (found != null) return found;
                }
        return null;
    }

    private static void setOut(EntityPlayerMP owner, WorldServer world, BestiaryProgress progress, NBTTagCompound quest) {
        BlockPos cage = near(world, quest.getInteger("X"), quest.getInteger("Z"), 24);
        if (cage == null) cage = raft(world, quest.getInteger("X"), quest.getInteger("Z"));
        // anything still about from before goes first
        putAway(world, owner);
        quest.setInteger("X", cage.getX());
        quest.setInteger("Z", cage.getZ());
        int scene = progress.system.getInteger("DesertionScenes") + 1;
        progress.system.setInteger("DesertionScenes", scene);
        quest.setInteger("Scene", scene);
        quest.setBoolean("Out", true);

        EntityGoblinProp pen = new EntityGoblinProp(world, EntityGoblinProp.PEN, cage.getX() + .5, cage.getY(), cage.getZ() + .5, 180);
        add(world, pen, owner, scene);

        EntityGoblinGatherer prisoner = new EntityGoblinGatherer(world);
        prisoner.setLocationAndAngles(cage.getX() + .5, cage.getY() + .15, cage.getZ() + .5, 180, 0);
        prisoner.setNoAI(true);
        prisoner.setEntityInvulnerable(true);
        prisoner.enablePersistence();
        prisoner.setCustomNameTag("§e" + new TextComponentTranslation("necrocraft.deserter.name").getUnformattedText());
        prisoner.setAlwaysRenderNameTag(true);
        add(world, prisoner, owner, scene);

        EntityGoblin[] guards = {new EntityGoblinWarrior(world), new EntityGoblinDefender(world), new EntityGoblinWarrior(world),
                new EntityGoblinTrapper(world)};
        for (int i = 0; i < Math.min(guards.length, quest.getInteger("Guards")); i++) {
            double angle = i * Math.PI / 2 + .7;
            BlockPos spot = near(world, cage.getX() + (int) Math.round(Math.cos(angle) * 4), cage.getZ() + (int) Math.round(Math.sin(angle) * 4), 5);
            if (spot == null) spot = cage;
            EntityGoblin guard = guards[i];
            guard.setLocationAndAngles(spot.getX() + .5, spot.getY(), spot.getZ() + .5, world.rand.nextFloat() * 360, 0);
            guard.setHomePosAndDistance(cage, 8);
            guard.enablePersistence();
            guard.getEntityData().setBoolean(GUARD, true);
            guard.setGlowing(true);
            guard.setAlwaysRenderNameTag(false);
            guard.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
            add(world, guard, owner, scene);
        }
    }

    private static void add(WorldServer world, Entity entity, EntityPlayerMP owner, int scene) {
        entity.getEntityData().setString(OWNER, owner.getUniqueID().toString());
        entity.getEntityData().setInteger(SCENE, scene);
        world.spawnEntity(entity);
    }

    private static List<Entity> find(WorldServer world, EntityPlayerMP owner, int scene) {
        List<Entity> out = new ArrayList<>();
        String id = owner.getUniqueID().toString();
        for (Entity entity : world.loadedEntityList)
            if (!entity.isDead && id.equals(entity.getEntityData().getString(OWNER)) && entity.getEntityData().getInteger(SCENE) == scene) out.add(entity);
        return out;
    }

    private static void putAway(WorldServer world, EntityPlayerMP owner) {
        String id = owner.getUniqueID().toString();
        for (Entity entity : new ArrayList<>(world.loadedEntityList))
            if (id.equals(entity.getEntityData().getString(OWNER))) entity.setDead();
    }

    /** Leftovers of an earlier setting out, coming back with their chunk, are not let in. */
    @SubscribeEvent
    public static void leftover(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (event.getWorld().isRemote || !entity.getEntityData().hasKey(OWNER)) return;
        EntityPlayerMP owner = event.getWorld().getMinecraftServer().getPlayerList()
                .getPlayerByUUID(java.util.UUID.fromString(entity.getEntityData().getString(OWNER)));
        BestiaryProgress progress = owner == null ? null : BestiaryProgress.get(owner);
        if (progress != null && (!held(progress) || progress.system.getCompoundTag(KEY).getInteger("Scene") != entity.getEntityData().getInteger(SCENE)))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void guardDown(LivingDeathEvent event) {
        Entity dead = event.getEntityLiving();
        if (dead.world.isRemote || !dead.getEntityData().getBoolean(GUARD)) return;
        EntityPlayerMP owner = dead.world.getMinecraftServer().getPlayerList()
                .getPlayerByUUID(java.util.UUID.fromString(dead.getEntityData().getString(OWNER)));
        BestiaryProgress progress = owner == null ? null : BestiaryProgress.get(owner);
        if (progress == null || !held(progress)) return;
        NBTTagCompound quest = progress.system.getCompoundTag(KEY);
        if (quest.getInteger("Scene") != dead.getEntityData().getInteger(SCENE)) return;
        int guards = Math.max(0, quest.getInteger("Guards") - 1);
        quest.setInteger("Guards", guards);
        owner.sendMessage(new TextComponentTranslation(guards > 0 ? "necrocraft.deserter.guards" : "necrocraft.deserter.clear", guards));
    }

    /** Whether this furnishing is the prisoner's cage, which no blow simply takes down. */
    static boolean isPen(Entity prop) { return prop.getEntityData().hasKey(OWNER); }

    /** The owner reaches for the cage. */
    static void open(EntityPlayerMP player, Entity pen) {
        if (!player.getUniqueID().toString().equals(pen.getEntityData().getString(OWNER))) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        // a cage left behind by an earlier time is only rubbish
        if (!held(progress) || progress.system.getCompoundTag(KEY).getInteger("Scene") != pen.getEntityData().getInteger(SCENE)) {
            pen.setDead();
            return;
        }
        if (progress.system.getCompoundTag(KEY).getInteger("Guards") > 0) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.deserter.locked",
                    progress.system.getCompoundTag(KEY).getInteger("Guards")), true);
            pen.world.playSound(null, pen.posX, pen.posY, pen.posZ, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, .3F, 1.8F);
            return;
        }
        WorldServer world = player.getServerWorld();
        world.playSound(null, pen.posX, pen.posY, pen.posZ, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1.5F, .8F);
        world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, pen.posX, pen.posY + 1, pen.posZ, 30, .6, .7, .6, 0D);
        end(player, progress, true);
    }

    private static void end(EntityPlayerMP owner, BestiaryProgress progress, boolean saved) {
        NBTTagCompound quest = progress.system.getCompoundTag(KEY);
        progress.system.removeTag(KEY);
        putAway(owner.getServer().getWorld(0), owner);
        GoblinRaids.rest(progress);
        EntityLiving pet = Servants.returnRaider(owner, ServantType.GOBLIN);
        if (pet instanceof EntityGoblin) {
            if (saved) ((EntityGoblin) pet).perform(EntityGoblin.CHEER);
            else pet.setHealth(pet.getMaxHealth() * .3F);
        }
        if (saved) {
            NBTTagList bag = quest.getTagList("Loot", 10);
            for (int i = 0; i < bag.tagCount(); i++) {
                ItemStack stack = new ItemStack(bag.getCompoundTagAt(i));
                if (!owner.inventory.addItemStackToInventory(stack) && !stack.isEmpty()) owner.dropItem(stack, false);
            }
            owner.inventoryContainer.detectAndSendChanges();
        }
        PenaltySystem.announce(owner, saved ? "necrocraft.deserter.saved" : "necrocraft.deserter.escaped");
    }
}
