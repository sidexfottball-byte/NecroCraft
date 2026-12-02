package studio.osx2.necrocraft;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class Servants {
    public static final int ARMY_LIMIT = SquadRules.LIMIT;
    private static final int SPAWN_RANGE = 8;
    private static final int DEATH_COOLDOWN = 15 * 20;
    private static final Map<UUID, Map<UUID, EntityLiving>> ARMY = new HashMap<>();

    private Servants() {}

    static void summon(EntityPlayerMP player, ServantType type) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (!player.isEntityAlive() || player.isSpectator() || progress == null) {
            return;
        }
        UUID owner = player.getUniqueID();
        WorldServer world = player.getServerWorld();
        String problem = summonProblem(player, progress, world, type);
        if (problem != null) {
            status(player, problem, type.requiredPlayerLevel);
            return;
        }

        EntityLiving servant = type.create(world);
        if (!type.legacyAi) {
            ServantVariant.apply(servant, progress.variant(type));
            VanillaServantBehavior.configure(servant);
        }
        if (servant instanceof EntitySpiderQueen) ((EntitySpiderQueen) servant).prepareServant();
        if (!placeAtAim(player, world, servant, SPAWN_RANGE)) {
            status(player, "bad_position");
            return;
        }

        servant.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, owner);
        servant.setCanPickUpLoot(false);
        servant.enablePersistence();
        PetTraining.attributes(servant,progress.soul(type.id));
        servant.setHealth(servant.getMaxHealth());
        if (servant instanceof EntityZombie) {
            servant.getAttributeMap().getAttributeInstanceByName("zombie.spawnReinforcements").setBaseValue(0);
        }

        Map<UUID, EntityLiving> servants = ARMY.computeIfAbsent(owner, id -> new HashMap<>());
        servants.put(servant.getUniqueID(), servant);
        if (servant instanceof EntitySpiderQueen) QueenArmyData.get(world).summon(owner, (EntitySpiderQueen) servant);
        if (!world.spawnEntity(servant)) {
            if (servant instanceof EntitySpiderQueen) QueenArmyData.get(world).recall(owner);
            untrack(owner, servant);
            status(player, "bad_position");
            return;
        }
        progress.changeMana(-type.manaCost);
        BestiaryProgressNetwork.sendProgress(player);
        status(player, "summoned");
    }

    @Nullable
    private static String summonProblem(EntityPlayerMP player, BestiaryProgress progress, WorldServer world,
                                        ServantType type) {
        if (!type.isEnabled()) {
            return "disabled";
        }
        if (!progress.hasUnlocked(type.id)) {
            return "locked";
        }
        if (type.isQueen() && !progress.hasTamedQueen(type.queenVariant)) return "queen_untamed";
        if (type.isQueen() && QueenArmyData.get(world).active(player.getUniqueID())) return "queen_active";
        if (type.hostile && world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return "peaceful";
        }
        if (!progress.canSummon(type, worldTime(player))) {
            return "cooldown";
        }
        if (SoulProgress.levelAt(progress.playerExperience()) < type.requiredPlayerLevel) {
            return "low_level";
        }
        if (activeCount(player) >= ARMY_LIMIT) {
            return "army_full";
        }
        return progress.mana() < type.manaCost ? "low_mana" : null;
    }

    static boolean placeAtAim(EntityPlayerMP player, WorldServer world, Entity entity, int range) {
        Vec3d eye = player.getPositionEyes(1);
        Vec3d end = eye.add(player.getLook(1).scale(range));
        boolean aquatic = entity instanceof EntitySquid;
        RayTraceResult hit = world.rayTraceBlocks(eye, end, aquatic, !aquatic, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return false;
        }
        BlockPos pos = aquatic ? hit.getBlockPos() : hit.getBlockPos().up();
        if (aquatic && world.getBlockState(pos).getMaterial() != Material.WATER) {
            pos = pos.offset(hit.sideHit);
        }
        if (aquatic && world.getBlockState(pos).getMaterial() != Material.WATER) {
            return false;
        }
        if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, EnumFacing.UP, ItemStack.EMPTY)) {
            return false;
        }
        entity.setLocationAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.rotationYaw, 0);
        return hasRoom(entity, world, entity.getEntityBoundingBox(), aquatic);
    }

    static boolean hasRoom(Entity entity, WorldServer world, AxisAlignedBB bounds) {
        return hasRoom(entity, world, bounds, false);
    }

    static boolean hasRoom(Entity entity, WorldServer world, AxisAlignedBB bounds, boolean allowLiquid) {
        WorldBorder border = world.getWorldBorder();
        BlockPos min = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        BlockPos max = new BlockPos(bounds.maxX - 0.0001, bounds.maxY - 0.0001, bounds.maxZ - 0.0001);
        return bounds.minY >= 0 && bounds.maxY <= world.getHeight()
                && bounds.minX >= border.minX() && bounds.maxX <= border.maxX()
                && bounds.minZ >= border.minZ() && bounds.maxZ <= border.maxZ()
                && world.isAreaLoaded(min, max, false)
                && world.getCollisionBoxes(entity, bounds).isEmpty()
                && world.checkNoEntityCollision(bounds, entity) && (allowLiquid || !world.containsAnyLiquid(bounds));
    }

    static void recall(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator()) {
            return;
        }
        QueenArmyData queens = QueenArmyData.get(player);
        boolean liveQueen = false;
        for (EntityLiving servant : servantsOf(player)) {
            if (servant instanceof EntitySpiderQueen && servant.isEntityAlive()) {
                queens.update(player.getUniqueID(), (EntitySpiderQueen) servant);
                liveQueen = true;
            }
        }
        int refund = dismissArmy(player.getUniqueID(), true);
        int queenRefund = queens.recall(player.getUniqueID());
        if (queenRefund >= 0 && !liveQueen) refund = Math.max(0, refund) + queenRefund;
        if (refund < 0) {
            status(player, "empty_army");
            return;
        }
        finishRecall(player, refund, "recalled");
    }

    static void callArmy(EntityPlayerMP player) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        long now=worldTime(player);
        net.minecraft.nbt.NBTTagCompound data=player.getEntityData();
        String timer="NecroCallArmyUntil";
        if (data.hasKey(timer) && now<data.getLong(timer)) return;
        data.setLong(timer,now+20);
        WorldServer world=player.getServerWorld();
        QueenArmyData queens=QueenArmyData.get(player);
        UUID owner=player.getUniqueID(), queen=queens.activeId(owner);
        int moved=0, skipped=0;
        boolean queenSeen=false;
        for (EntityLiving pet : servantsOf(player)) {
            boolean isQueen=pet instanceof EntitySpiderQueen;
            if (!pet.isEntityAlive() || !owner.equals(ownerOf(pet)) || isQueen && !pet.getUniqueID().equals(queen)) continue;
            queenSeen|=isQueen;
            if (pet.world==world
                    && world.getEntityFromUuid(pet.getUniqueID())==pet && ServantAi.callNearOwner(world,pet,player)) {
                if (isQueen) queens.update(owner,(EntitySpiderQueen)pet);
                moved++;
            } else skipped++;
        }
        if (queen!=null && !queenSeen) skipped++;
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.squad.call_result",moved,skipped),true);
        SquadStatus.send(player);
    }

    @Nullable
    static EntityLiving recallTarget(EntityPlayerMP player, int entityId) {
        Entity target = player.world.getEntityByID(entityId);
        if (!(target instanceof EntityLiving) || !target.isEntityAlive()
                || player.getDistanceSq(target) > 36 || !player.canEntityBeSeen(target)
                || !servantsOf(player).contains(target)) return null;
        return (EntityLiving) target;
    }

    static void recallOne(EntityPlayerMP player, UUID id) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        Map<UUID, EntityLiving> army = ARMY.get(player.getUniqueID());
        EntityLiving servant = army == null ? null : army.get(id);
        if (servant == null || servant.world != player.world || !servant.isEntityAlive()
                || player.world.getEntityByID(servant.getEntityId()) != servant
                || !untrack(player.getUniqueID(), servant)) {
            status(player, "recall_unavailable");
            return;
        }
        int refund = refundFor(servant);
        if (servant instanceof EntitySpiderQueen) QueenArmyData.get(player).recall(player.getUniqueID());
        PetGear.release(servant,player);
        servant.setDead();
        finishRecall(player, refund, "recalled_one");
    }

    private static void finishRecall(EntityPlayerMP player, int refund, String message) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress != null) {
            progress.changeMana(refund);
        }
        BestiaryProgressNetwork.sendProgress(player);
        status(player, message);
    }

    private static int dismissArmy(UUID owner, boolean includeQueen) {
        Map<UUID, EntityLiving> servants = ARMY.get(owner);
        if (servants == null) {
            return -1;
        }
        int refund = 0;
        java.util.Iterator<EntityLiving> iterator = servants.values().iterator();
        while (iterator.hasNext()) {
            EntityLiving servant = iterator.next();
            if (!includeQueen && servant instanceof EntitySpiderQueen) continue;
            iterator.remove();
            if (servant.isEntityAlive()) {
                refund += refundFor(servant);
                PetGear.release(servant,servant.getServer().getPlayerList().getPlayerByUUID(owner));
                servant.setDead();
            }
        }
        if (servants.isEmpty()) ARMY.remove(owner);
        return refund;
    }

    private static int refundFor(EntityLiving servant) {
        ServantType type = ServantType.of(servant);
        return type == null ? 0 : (int) (type.manaCost * 0.5F * servant.getHealth() / servant.getMaxHealth());
    }

    static int activeCount(EntityPlayerMP player) {
        int occupied = QueenArmyData.get(player).active(player.getUniqueID()) ? 1 : 0;
        for (EntityLiving servant : servantsOf(player)) {
            ServantType type = ServantType.of(servant);
            if (type != null && !type.isQueen() && servant.isEntityAlive()) occupied++;
        }
        return occupied;
    }

    static Collection<EntityLiving> servantsOf(EntityPlayerMP player) {
        Map<UUID, EntityLiving> servants = ARMY.get(player.getUniqueID());
        return servants == null ? Collections.emptyList() : servants.values();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if(player.ticksExisted%8==0) SquadStatus.send(player);
        if (!player.isEntityAlive()) {
            return;
        }
        UUID owner = player.getUniqueID();
        Map<UUID, EntityLiving> servants = ARMY.get(owner);
        boolean armyChanged = player.ticksExisted % 20 == 0 && servants != null && servants.values().removeIf(servant -> {
            if(!servant.isDead) return false;
            PetGear.release(servant,player);
            return true;
        });
        if (armyChanged && servants.isEmpty()) {
            ARMY.remove(owner);
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        boolean regenerate = progress != null && progress.mana() < progress.maxMana()
                && player.ticksExisted % PlayerUpgrade.FLOW.regenerationTicks(progress.upgradeRank(PlayerUpgrade.FLOW)) == 0;
        if (regenerate) {
            progress.changeMana(1);
        }
        if (progress != null) RestorationCircle.tick(player, progress);
        if (progress != null && player.ticksExisted % 10 == 0) PersonalSkills.tick(player, progress);
        if (progress != null && player.ticksExisted % 10 == 0)
            for(EntityLiving pet:servantsOf(player)) PetTraining.tick(player,pet,progress);
        if (regenerate || armyChanged) {
            BestiaryProgressNetwork.sendProgress(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        Entity entity = event.getEntityLiving();
        if (entity.world.isRemote) {
            return;
        }
        if (entity instanceof EntityPlayerMP) {
            dismissArmy(entity.getUniqueID(), false);
            return;
        }
        UUID owner = ownerOf(entity);
        if (owner == null) return;
        ServantVariant.preventSplit(entity);
        if (entity instanceof EntitySpiderQueen && entity.world instanceof WorldServer) {
            QueenArmyData queens = QueenArmyData.get((WorldServer) entity.world);
            if (queens.matches(owner, entity.getUniqueID())) queens.recall(owner);
        }
        if (!untrack(owner, entity)) {
            return;
        }
        EntityPlayerMP player = entity.getServer().getPlayerList().getPlayerByUUID(owner);
        PetGear.release((EntityLiving)entity,player);
        if (player != null) {
            BestiaryProgress progress = BestiaryProgress.get(player);
            ServantType type = ServantType.of(entity);
            if (progress != null && type != null) {
                progress.delaySummon(type, worldTime(player) + DEATH_COOLDOWN);
            }
            BestiaryProgressNetwork.sendProgress(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            dismissArmy(event.player.getUniqueID(), false);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            dismissArmy(event.player.getUniqueID(), false);
        }
    }

    @SubscribeEvent
    public static void onClone(Clone event) {
        if (event.getOriginal() instanceof EntityPlayerMP) {
            dismissArmy(event.getOriginal().getUniqueID(), false);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (event.getWorld().isRemote) {
            return;
        }
        UUID owner = ownerOf(entity);
        if (owner == null) {
            return;
        }
        Map<UUID, EntityLiving> servants = ARMY.get(owner);
        EntityLiving tracked = servants == null ? null : servants.get(entity.getUniqueID());
        if (entity instanceof EntitySpiderQueen && event.getWorld() instanceof WorldServer
                && QueenArmyData.get((WorldServer) event.getWorld()).matches(owner, entity.getUniqueID())) {
            ServantAi.install((EntitySpiderQueen) entity);
            ARMY.computeIfAbsent(owner, id -> new HashMap<>()).put(entity.getUniqueID(), (EntitySpiderQueen) entity);
        } else if (tracked == null || tracked.world != event.getWorld() || entity instanceof EntitySpiderQueen) {
            // A recalled servant saved in an unloaded chunk must not reappear, and must not eat the gear it was given.
            if (entity instanceof EntityLiving && !(entity instanceof EntitySpiderQueen) && event.getWorld().getMinecraftServer() != null)
                PetGear.release((EntityLiving) entity, event.getWorld().getMinecraftServer().getPlayerList().getPlayerByUUID(owner));
            entity.setDead();
            event.setCanceled(true);
        } else {
            EntityLiving servant = (EntityLiving) entity;
            if (servant instanceof EntityChicken) {
                // The egg-laying skill will control egg production for summoned chickens.
                ((EntityChicken) servant).timeUntilNextEgg = Integer.MAX_VALUE;
            } else if (ServantType.of(servant) == ServantType.ZOMBIE) {
                ZombieSkills.restoreOnJoin((EntityZombie) servant);
            } else if (servant instanceof EntityPig) {
                PigRollSkill.restoreOnJoin((EntityPig) servant);
            } else if (servant instanceof EntityCreeper) {
                CreeperMineSkill.restore((EntityCreeper) servant);
            }
            ServantAi.install(servant);
            servants.put(servant.getUniqueID(), servant);
        }
    }

    @SubscribeEvent
    public static void onServantBreeding(PlayerInteractEvent.EntityInteract event) {
        if ((event.getTarget() instanceof EntityChicken || event.getTarget() instanceof EntityCow
                || event.getTarget() instanceof EntitySheep || event.getTarget() instanceof EntityPig)
                && ownerOf(event.getTarget()) != null && ((EntityAnimal) event.getTarget()).isBreedingItem(event.getItemStack())) {
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (ownerOf(event.getEntityLiving()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (ownerOf(event.getEntityLiving()) != null) {
            event.setDroppedExperience(0);
        }
    }

    @Nullable
    static UUID ownerOf(Entity entity) {
        return entity instanceof EntityLiving && entity.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && ServantType.of(entity) != null
                ? entity.getEntityData().getUniqueId(BestiaryKills.SERVANT_OWNER_TAG) : null;
    }

    private static boolean untrack(UUID owner, Entity entity) {
        Map<UUID, EntityLiving> servants = ARMY.get(owner);
        if (servants == null || !servants.remove(entity.getUniqueID(), entity)) {
            return false;
        }
        if (servants.isEmpty()) {
            ARMY.remove(owner);
        }
        return true;
    }

    static long worldTime(EntityPlayerMP player) {
        return player.getServer().getWorld(0).getTotalWorldTime();
    }

    private static void status(EntityPlayerMP player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.summoning." + key, args), true);
    }

    static void returnIssuedEquipment(net.minecraft.server.MinecraftServer server) {
        for(EntityPlayerMP player:server.getPlayerList().getPlayers())
            for(EntityLiving pet:servantsOf(player)) PetGear.release(pet,player);
    }

    static void clearSession() {
        ARMY.clear();
    }
}
