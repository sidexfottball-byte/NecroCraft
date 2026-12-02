package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderQueenEvents {
    private static final String QUEEN = "necrocraft.queen_brood";
    private static final String EXPIRES = "necrocraft.queen_brood_until";
    private static final String THEMED_BROOD = "necrocraft.queen_variant_brood";

    private SpiderQueenEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlacement(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getWorld() instanceof WorldServer) || !(event.getEntity() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntity();
        List<EntitySpiderQueen> queens = event.getWorld().getEntitiesWithinAABB(EntitySpiderQueen.class,
                player.getEntityBoundingBox().grow(2 * EntitySpiderQueen.CONFIG.encounterRange));
        if (queens.isEmpty()) return;

        List<BlockSnapshot> placements;
        if (event instanceof BlockEvent.MultiPlaceEvent) {
            placements = ((BlockEvent.MultiPlaceEvent) event).getReplacedBlockSnapshots();
        } else if (event instanceof BlockEvent.EntityMultiPlaceEvent) {
            placements = ((BlockEvent.EntityMultiPlaceEvent) event).getReplacedBlockSnapshots();
        } else {
            placements = Collections.singletonList(event.getBlockSnapshot());
        }
        EntitySpiderQueen queen = queens.stream().filter(candidate -> candidate.canCounterPlacement(player))
                .min(Comparator.comparing(EntitySpiderQueen::isQaBoss).thenComparingDouble(player::getDistanceSq)).orElse(null);
        for (BlockSnapshot placement : placements) {
            BlockPos pos = placement.getPos();
            for (EntitySpiderQueen candidate : queens) candidate.forgetAcidTarget(pos);
            IBlockState state = placement.getCurrentBlock();
            IBlockState previous = placement.getReplacedBlock();
            if (queen != null && placement.getNbt() == null && state.getBlock() != Blocks.AIR
                    && !state.getBlock().hasTileEntity(state) && !state.equals(previous)) {
                queen.markAcidTarget(pos, state, previous);
            }
        }
    }

    @SubscribeEvent
    public static void summonInArena(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)
                || event.world.getTotalWorldTime() % 20 != 0
                || event.world.playerEntities.isEmpty()) return;
        WorldServer world = (WorldServer) event.world;
        LairEntranceData data = LairEntranceData.get(world);
        if (data.entrance == null) return;
        if (!data.arenaGateInstalled && installArenaGate(world, data)) {
            data.arenaGateInstalled = true;
            data.markDirty();
        }
        if (data.queenDefeated) {
            markRematchSpot(world, data);
            return;
        }
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) return;
        if (data.queen != null && world.getEntityFromUuid(data.queen) != null) return;
        boolean entered = world.playerEntities.stream().anyMatch(player -> player.isEntityAlive() && !player.isSpectator()
                && data.layout.insideArena(data, player));
        if (entered) spawnArenaQueen(world, data);
    }

    private static boolean spawnArenaQueen(WorldServer world, LairEntranceData data) {
        BlockPos home = data.layout.bossHome(data);
        if (!world.isAreaLoaded(home.add(-3, 0, -3), home.add(3, 3, 3))) return false;
        if (data.queen != null && world.getEntityFromUuid(data.queen) != null) return false;
        EntitySpiderQueen queen = new EntitySpiderQueen(world);
        queen.setArenaHome(home);
        if (!ServantAi.safeGround(world, home) || !Servants.hasRoom(queen, world, queen.getEntityBoundingBox())
                || !world.spawnEntity(queen)) return false;
        data.queen = queen.getUniqueID();
        data.queenDefeated = false;
        data.markDirty();
        return true;
    }

    private static BlockPos rematchSpot(LairEntranceData data) {
        return SpiderLairLayout.at(data, -3, -1, data.layout.arena.start + 6);
    }

    private static void markRematchSpot(WorldServer world, LairEntranceData data) {
        BlockPos pos = rematchSpot(data);
        if (!world.isBlockLoaded(pos) || world.getBlockState(pos).getBlock() != Blocks.GLOWSTONE) return;
        world.spawnParticle(EnumParticleTypes.SPELL_WITCH, pos.getX() + .5, pos.getY() + 1.25, pos.getZ() + .5,
                9, .28, .25, .28, .025);
        for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, new AxisAlignedBB(pos).grow(2.5))) {
            if (player.isEntityAlive() && !player.isSpectator() && !player.isCreative()) tell(player, "prompt", true);
        }
    }

    @SubscribeEvent
    public static void onRematch(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || !(event.getEntityPlayer() instanceof EntityPlayerMP)
                || event.getHand() != EnumHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        WorldServer world = (WorldServer) event.getWorld();
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        LairEntranceData data = LairEntranceData.get(world);
        if (!data.queenDefeated || data.entrance == null || !event.getPos().equals(rematchSpot(data))
                || world.getBlockState(event.getPos()).getBlock() != Blocks.GLOWSTONE
                || player.posY < event.getPos().getY() + .8 || !player.isEntityAlive() || player.isSpectator()) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (player.isCreative() || world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            tell(player, "survival", true);
            return;
        }
        if (!spawnArenaQueen(world, data)) {
            tell(player, "blocked", true);
            return;
        }
        BlockPos pos = event.getPos();
        world.spawnParticle(EnumParticleTypes.SPELL_WITCH, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5,
                24, .45, .35, .45, .05);
        world.playSound(null, pos, SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.BLOCKS, 1, .8F);
        tell(player, "started", true);
    }

    private static void tell(EntityPlayerMP player, String message, boolean actionBar) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.queen.rematch." + message), actionBar);
    }

    private static boolean installArenaGate(WorldServer world, LairEntranceData data) {
        EnumFacing forward = data.forward;
        EnumFacing right = forward.rotateY();
        boolean grand = data.layout.grand;
        int width = grand ? SpiderGate.BOSS_WIDTH : SpiderGate.WIDTH;
        int height = grand ? SpiderGate.BOSS_HEIGHT : SpiderGate.HEIGHT;
        BlockPos root = data.layout.arenaGateRoot(data);
        List<BlockPos> cells = SpiderGate.cells(root, forward, grand);
        for (BlockPos cell : cells) {
            if (!world.isBlockLoaded(cell)) return false;
        }
        SpiderGateTile existing = SpiderGate.tile(world, root);
        if (existing != null && existing.isMaster() && existing.forward() == forward && existing.grand() == grand) return true;

        BlockPos leftJamb = root.offset(right.getOpposite());
        BlockPos rightJamb = root.offset(right, width);
        if (!world.isBlockLoaded(leftJamb) || !world.isBlockLoaded(rightJamb)) return false;
        for (int row = 0; row < height; row++) {
            if (!world.isSideSolid(leftJamb.up(row), right)
                    || !world.isSideSolid(rightJamb.up(row), right.getOpposite())) return false;
        }
        List<BlockPos> beam = new ArrayList<>(width);
        for (int column = 0; column < width; column++) {
            BlockPos bottom = root.offset(right, column);
            BlockPos cap = bottom.up(height);
            if (!world.isSideSolid(bottom.down(), EnumFacing.UP) || !world.isBlockLoaded(cap)) return false;
            if (world.isAirBlock(cap)) beam.add(cap);
        }
        for (BlockPos cell : cells) {
            if (!world.isAirBlock(cell) || !world.checkNoEntityCollision(new AxisAlignedBB(cell))) return false;
        }
        for (BlockPos cap : beam) {
            if (!world.checkNoEntityCollision(new AxisAlignedBB(cap))) return false;
        }

        List<BlockPos> placed = new ArrayList<>(cells.size());
        for (BlockPos cell : cells) {
            if (world.setBlockState(cell, SpiderGate.BLOCK.getDefaultState(), 2)) placed.add(cell);
            if (SpiderGate.tile(world, cell) == null) {
                for (BlockPos pos : placed) world.setBlockToAir(pos);
                return false;
            }
        }
        for (BlockPos cap : beam) world.setBlockState(cap, Blocks.STONEBRICK.getDefaultState(), 2);
        for (BlockPos cell : cells) SpiderGate.tile(world, cell).link(root, forward, SpiderLairLayout.QUEEN_STAGE, grand);
        for (BlockPos cell : cells) SpiderGate.tile(world, cell).sync();
        return true;
    }

    static boolean defeated(WorldServer world, UUID queen) {
        LairEntranceData data = LairEntranceData.get(world);
        if (queen.equals(data.queen)) {
            data.queenDefeated = true;
            data.markDirty();
            return true;
        }
        return false;
    }

    static void explainRematch(EntityPlayerMP player) { tell(player, "hint", false); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void capPhaseDamage(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntitySpiderQueen) || event.getEntity().world.isRemote
                || event.getSource() == DamageSource.OUT_OF_WORLD) return;
        EntitySpiderQueen queen = (EntitySpiderQueen) event.getEntityLiving();
        float threshold = queen.phaseThreshold();
        if (event.getSource().getTrueSource() instanceof EntityPlayerMP) threshold = Math.max(threshold, queen.tamingThreshold());
        if (threshold > 0) {
            event.setAmount(Math.min(event.getAmount(), Math.max(0, queen.getHealth() - threshold)));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mountDizzyQueen(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getTarget() instanceof EntitySpiderQueen)) return;
        EntitySpiderQueen queen = (EntitySpiderQueen) event.getTarget();
        if (!queen.tamingInteraction() || event.getEntityPlayer().isSpectator()) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getEntityPlayer() instanceof EntityPlayerMP) queen.tryTameMount((EntityPlayerMP) event.getEntityPlayer());
    }

    static void markHelper(EntityLiving spider, UUID queen, long until, boolean themed) {
        spider.getEntityData().setUniqueId(QUEEN, queen);
        spider.getEntityData().setLong(EXPIRES, until);
        if (themed) spider.getEntityData().setBoolean(THEMED_BROOD, true);
    }

    static boolean isHelper(Entity entity) { return entity instanceof EntityLiving && entity.getEntityData().hasUniqueId(QUEEN); }

    static boolean isHelperOf(Entity entity, EntitySpiderQueen queen) {
        return isHelper(entity) && queen.getUniqueID().equals(entity.getEntityData().getUniqueId(QUEEN));
    }

    @Nullable
    private static EntitySpiderQueen owner(EntityLivingBase helper) {
        if (!(helper.world instanceof WorldServer) || !isHelper(helper)) return null;
        Entity owner = ((WorldServer) helper.world).getEntityFromUuid(helper.getEntityData().getUniqueId(QUEEN));
        return owner instanceof EntitySpiderQueen ? (EntitySpiderQueen) owner : null;
    }

    @SubscribeEvent
    public static void expireBrood(LivingUpdateEvent event) {
        EntityLivingBase spider = event.getEntityLiving();
        if (spider.world.isRemote || !isHelper(spider)) return;
        EntitySpiderQueen queen = owner(spider);
        if (queen == null || !queen.isEntityAlive() || (!queen.isSummonedQueen() && (!queen.fighting() || !queen.canFightAt(spider)))
                || (queen.isQaBoss() && !queen.qaOwnsHelper(spider))
                || (queen.pose() != QueenPose.COCOON && spider.world.getTotalWorldTime() >= spider.getEntityData().getLong(EXPIRES))) {
            if (queen != null) queen.removeHelper(spider.getUniqueID());
            spider.setDead();
        } else if (queen.isSummonedQueen()) {
            EntityLivingBase target = queen.getAttackTarget();
            ((EntityLiving) spider).setAttackTarget(target != null && ServantAi.isAttackable(target) ? target : null);
        } else if (spider instanceof EntityCaveSpider && spider.getEntityData().getBoolean(THEMED_BROOD)) {
            QueenVariantCombat.tickBrood((EntityCaveSpider) spider, queen);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase helper = event.getEntityLiving();
        EntitySpiderQueen queen = owner(helper);
        if (queen != null) {
            queen.removeHelper(helper.getUniqueID());
            if (helper.getEntityData().getBoolean(THEMED_BROOD)) queen.variantBroodDied(helper);
        }
    }

    @SubscribeEvent
    public static void stopVoidWebTeleport(EnderTeleportEvent event) {
        EntityLivingBase traveler = event.getEntityLiving();
        if (!traveler.world.isRemote && QueenVariantCombat.teleportLocked(traveler)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void preventDrops(LivingDropsEvent event) {
        if (isHelper(event.getEntityLiving()) || isQaQueen(event.getEntityLiving())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void preventExperience(LivingExperienceDropEvent event) {
        if (isHelper(event.getEntityLiving()) || isQaQueen(event.getEntityLiving())) event.setDroppedExperience(0);
    }

    private static boolean isQaQueen(EntityLivingBase entity) {
        return entity instanceof EntitySpiderQueen && ((EntitySpiderQueen) entity).isQaBoss();
    }
}
