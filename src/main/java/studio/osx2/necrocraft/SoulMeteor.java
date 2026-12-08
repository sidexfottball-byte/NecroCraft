package studio.osx2.necrocraft;

import net.minecraft.block.BlockChest;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Soul Star: on some nights a star of souls falls near a player. It leaves a crater of scorched stone with soul
 * crystals and a chest of loot, guarded by the dead. Everyone on the server is told where it came down. Nothing about
 * it is saved apart from the blocks and the guards themselves.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SoulMeteor {
    static final int RADIUS = 3;
    private static long lastRollDay = -1;
    /** Where the last star fell and who guards it, for the quest that calls one down. */
    static BlockPos lastCore = BlockPos.ORIGIN;
    static final List<EntityLiving> lastGuards = new ArrayList<>();

    private SoulMeteor() {}

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer) || event.world.provider.getDimension() != 0
                || event.world.getTotalWorldTime() % 40 != 0 || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        long time = world.getWorldTime();
        long day = time / 24000;
        if (time % 24000 < 14000 || day == lastRollDay || world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        lastRollDay = day;
        int chance = NecroCraftConfig.METEORS.nightChance;
        if (chance <= 0 || world.rand.nextInt(100) >= chance) return;
        List<EntityPlayer> players = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) if (player.isEntityAlive() && !player.isSpectator()) players.add(player);
        if (!players.isEmpty()) fall(world, players.get(world.rand.nextInt(players.size())));
    }

    /** The shape of the crater: 0 is the middle. Returns the block for a distance, or null outside. */
    static net.minecraft.block.state.IBlockState crater(double distance, Random random) {
        if (distance > RADIUS + .5) return null;
        if (distance < 1.5) return Blocks.OBSIDIAN.getDefaultState();
        if (distance < 2.5) return random.nextInt(3) == 0 ? Blocks.MAGMA.getDefaultState() : Blocks.COAL_BLOCK.getDefaultState();
        return random.nextInt(3) == 0 ? Blocks.COBBLESTONE.getDefaultState() : Blocks.GRAVEL.getDefaultState();
    }

    static boolean fall(WorldServer world, EntityPlayer player) {
        Random random = world.rand;
        // Never on a lair: neither at someone inside one or on its roof, nor into its roof from outside.
        if (GateSystem.lair(world, player.getPosition()) || GateSystem.lair(world, player.getPosition().down())) return false;
        for (int attempt = 0; attempt < 14; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, range = 45 + random.nextDouble() * 35;
            BlockPos column = new BlockPos(player.posX + Math.cos(angle) * range, 0, player.posZ + Math.sin(angle) * range);
            if (!world.isAreaLoaded(column.add(-6, 0, -6), column.add(6, 0, 6)) || !world.getWorldBorder().contains(column)) continue;
            BlockPos top = world.getTopSolidOrLiquidBlock(column);
            if (world.getBlockState(top.down()).getMaterial().isLiquid() || Math.abs(top.getY() - player.posY) > 18) continue;
            if (onLair(world, top)) continue;
            build(world, top);
            return true;
        }
        return false;
    }

    /** The crater and its guards reach six blocks around the middle. */
    private static boolean onLair(WorldServer world, BlockPos centre) {
        for (int dx = -6; dx <= 6; dx += 3)
            for (int dz = -6; dz <= 6; dz += 3)
                if (GateSystem.lair(world, world.getTopSolidOrLiquidBlock(centre.add(dx, 0, dz)).down())) return true;
        return false;
    }

    private static void build(WorldServer world, BlockPos centre) {
        Random random = world.rand;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                net.minecraft.block.state.IBlockState state = crater(Math.sqrt(dx * dx + dz * dz), random);
                if (state == null) continue;
                BlockPos ground = world.getTopSolidOrLiquidBlock(centre.add(dx, 0, dz)).down();
                if (world.getBlockState(ground).getMaterial().isLiquid()) continue;
                world.setBlockState(ground, state, 2);
                for (int up = 1; up <= 3; up++) {
                    BlockPos air = ground.up(up);
                    if (!world.isAirBlock(air) && world.getBlockState(air).getBlock().isReplaceable(world, air)) world.setBlockToAir(air);
                }
            }
        }
        BlockPos core = world.getTopSolidOrLiquidBlock(centre);
        world.setBlockState(core, LairDecor.NECRO_CRYSTAL.getDefaultState(), 2);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + .6;
            BlockPos at = world.getTopSolidOrLiquidBlock(centre.add(Math.round(Math.cos(a) * 2), 0, Math.round(Math.sin(a) * 2)));
            if (i == 0) {
                world.setBlockState(at, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.HORIZONTALS[random.nextInt(4)]), 2);
                TileEntity tile = world.getTileEntity(at);
                if (tile instanceof TileEntityChest) fill((TileEntityChest) tile, random);
            } else if (random.nextBoolean()) {
                world.setBlockState(at, LairDecor.NECRO_CRYSTAL.getDefaultState(), 2);
            } else {
                world.setBlockState(at, LairDecor.NECRO_BRAZIER.getDefaultState(), 2);
            }
        }
        lastCore = core;
        lastGuards.clear();
        for (int i = 0; i < 5; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            BlockPos at = world.getTopSolidOrLiquidBlock(centre.add(Math.round(Math.cos(a) * 5), 0, Math.round(Math.sin(a) * 5)));
            EntityLiving guard = i % 3 == 2 ? new EntitySkeleton(world) : new EntityZombie(world);
            guard.setPosition(at.getX() + .5, at.getY(), at.getZ() + .5);
            guard.enablePersistence();
            if (guard instanceof EntityZombie) {
                guard.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                guard.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                guard.setDropChance(EntityEquipmentSlot.HEAD, 0);
                guard.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
            } else guard.onInitialSpawn(world.getDifficultyForLocation(at), null);
            if (world.spawnEntity(guard)) lastGuards.add(guard);
        }
        world.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, core.getX() + .5, core.getY() + 1, core.getZ() + .5, 3, 1.5, .5, 1.5, 0);
        world.playSound(null, core, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.AMBIENT, 4F, .7F);
        for (EntityPlayer player : world.playerEntities)
            player.sendMessage(new TextComponentTranslation("necrocraft.meteor.fall", core.getX(), core.getZ(), (int) Math.sqrt(player.getDistanceSq(core))));
    }

    private static void fill(TileEntityChest chest, Random random) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(SpiderQueenLoot.Items.ESSENCE, 1 + random.nextInt(3)));
        loot.add(new ItemStack(Items.DIAMOND, 1 + random.nextInt(3)));
        loot.add(new ItemStack(Items.EMERALD, 2 + random.nextInt(4)));
        loot.add(new ItemStack(Items.GOLD_INGOT, 4 + random.nextInt(8)));
        loot.add(new ItemStack(Items.IRON_INGOT, 6 + random.nextInt(8)));
        loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + random.nextInt(12)));
        if (random.nextInt(4) == 0) loot.add(new ItemStack(SpiderQueenLoot.Items.WOVEN_SILK, 1 + random.nextInt(2)));
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < chest.getSizeInventory(); i++) slots.add(i);
        java.util.Collections.shuffle(slots, random);
        for (int i = 0; i < loot.size(); i++) chest.setInventorySlotContents(slots.get(i), loot.get(i));
    }
}