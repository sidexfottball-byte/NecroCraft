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
    private static final int SPAWN_RANGE = 8;
    private static final int DEATH_COOLDOWN = 0;
    private static final Map<UUID, Map<UUID, EntityLiving>> ARMY = new HashMap<>();
    /** While the army follows its master through a gate: nothing is paid and no cooldown is asked. */
    private static boolean carrying;

    private Servants() {}

    static void summon(EntityPlayerMP player, ServantType type) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (!player.isEntityAlive() || player.isSpectator() || progress == null) {
            return;
        }
        String problem = raise(player, progress, type, false);
        status(player, problem == null ? "summoned" : problem, type.requiredPlayerLevel);
    }

    /** A summon beside the player instead of at the crosshair; null when the servant rose, else the status key. */
    @Nullable
    static String raiseAround(EntityPlayerMP player, ServantType type) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (!player.isEntityAlive() || player.isSpectator() || progress == null) return "locked";
        return raise(player, progress, type, true);
    }

    private static boolean placeAround(EntityPlayerMP player, WorldServer world, Entity entity) {
        if (entity instanceof EntitySquid) return placeAtAim(player, world, entity, SPAWN_RANGE);
        for (double radius = 2.5; radius <= 7; radius += 1.5) {
            for (int step = 0; step < 12; step++) {
                double angle = Math.toRadians(player.rotationYaw) + step * Math.PI / 6;
                double x = player.posX - Math.sin(angle) * radius, z = player.posZ + Math.cos(angle) * radius;
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos pos = new BlockPos(x, player.posY + dy, z);
                    if (!world.isBlockLoaded(pos) || !world.getBlockState(pos.down()).getMaterial().blocksMovement()) continue;
                    entity.setLocationAndAngles(pos.getX() + .5, pos.getY(), pos.getZ() + .5, player.rotationYaw, 0);
                    // Never behind a wall: a servant must not slip past a shut gate.
                    if (hasRoom(entity, world, entity.getEntityBoundingBox())
                            && world.rayTraceBlocks(player.getPositionEyes(1), new Vec3d(entity.posX, entity.posY + .5, entity.posZ),
                            false, true, false) == null) return true;
                }
            }
        }
        return false;
    }

    @Nullable
    private static String raise(EntityPlayerMP player, BestiaryProgress progress, ServantType type, boolean around) {
        UUID owner = player.getUniqueID();
        WorldServer world = player.getServerWorld();
        String problem = summonProblem(player, progress, world, type);
        if (problem != null) return problem;

        EntityLiving servant = type.create(world);
        if (!type.legacyAi && !type.isNamed()) {
            ServantVariant.apply(servant, progress.variant(type));
            VanillaServantBehavior.configure(servant);
        }
        if (servant instanceof EntitySpiderQueen) ((EntitySpiderQueen) servant).prepareServant();
        // A bad aim is no reason to fail: the servant then rises beside the player.
        if ((around || !placeAtAim(player, world, servant, SPAWN_RANGE)) && !placeAround(player, world, servant)) return "no_room";

        servant.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, owner);
        servant.setCanPickUpLoot(false);
        servant.enablePersistence();
        if (type.isBossCompanion()) {
            servant.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MAX_HEALTH)
                    .setBaseValue(type == ServantType.GOBLIN_KING ? 140 : 160);
        }
        PetTraining.attributes(servant,progress.soul(type.id),ShadowMonarch.is(progress.system));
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
            return "bad_position";
        }
        if (!carrying) progress.changeMana(-ShadowMonarch.cost(ShadowMonarch.is(progress.system), type.manaCost));
        ShadowArmy.rise(world, servant);
        BestiaryProgressNetwork.sendProgress(player);
        return null;
    }

    @Nullable
    private static String summonProblem(EntityPlayerMP player, BestiaryProgress progress, WorldServer world,
                                        ServantType type) {
        if (world.provider.getDimension() == PenaltyZone.ID) {
            return "penalty_zone";
        }
        if (!type.isEnabled()) {
            return "disabled";
        }
        if (!progress.hasUnlocked(type.id)) {
            return "locked";
        }
        // Several goblins and thieves can be out at once; only the gatherer held in its old tribe's cage keeps the kind away.
        if (type == ServantType.GOBLIN && Desertion.held(progress)) return "goblin_away";
        if (type.isQueen() && !progress.hasTamedQueen(type.queenVariant)) return "queen_untamed";
        if (type.isQueen() && QueenArmyData.get(world).active(player.getUniqueID())) return "queen_active";
        if (type.hostile && world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return "peaceful";
        }
        if (!carrying && !progress.canSummon(type, worldTime(player))) {
            return "cooldown";
        }
        if (SoulProgress.levelAt(progress.playerExperience()) < type.requiredPlayerLevel) {
            return "low_level";
        }
        if (activeCount(player) >= SquadRules.limit(ShadowMonarch.is(progress.system))) {
            return "army_full";
        }
        // no more of one creature in the field than shadows taken of it
        if (!carrying && !player.isCreative() && !type.isQueen()) {
            int out = 0;
            for (EntityLiving servant : servantsOf(player)) if (servant.isEntityAlive() && ServantType.of(servant) == type) out++;
            if (out >= progress.copies(type.id)) return "no_copies";
        }
        return !carrying && progress.mana() < ShadowMonarch.cost(ShadowMonarch.is(progress.system), type.manaCost) ? "low_mana" : null;
    }

    /** A raider walks back to its owner, at no cost; null when there is no place or no room for it. */
    @Nullable
    static EntityLiving returnRaider(EntityPlayerMP player, ServantType type) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        WorldServer world = player.getServerWorld();
        if (progress == null || activeCount(player) >= SquadRules.limit(ShadowMonarch.is(progress.system))) return null;
        EntityLiving servant = type.create(world);
        VanillaServantBehavior.configure(servant);
        if (!placeAround(player, world, servant)) return null;
        UUID owner = player.getUniqueID();
        servant.getEntityData().setUniqueId(BestiaryKills.SERVANT_OWNER_TAG, owner);
        servant.setCanPickUpLoot(false);
        servant.enablePersistence();
        PetTraining.attributes(servant, progress.soul(type.id), ShadowMonarch.is(progress.system));
        servant.setHealth(servant.getMaxHealth());
        ARMY.computeIfAbsent(owner, id -> new HashMap<>()).put(servant.getUniqueID(), servant);
        if (!world.spawnEntity(servant)) {
            untrack(owner, servant);
            return null;
        }
        BestiaryProgressNetwork.sendProgress(player);
        return servant;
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
        for (EntityLiving old : new java.util.ArrayList<>(servantsOf(player))) fetch(player.getUniqueID(), old.getUniqueID());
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
        for (EntityLiving old : new java.util.ArrayList<>(servantsOf(player))) {
            EntityLiving loaded = fetch(owner, old.getUniqueID());
            EntityLiving pet = loaded != null ? loaded : old;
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
                
                || !servantsOf(player).contains(target)) return null;
        return (EntityLiving) target;
    }

    /**
     * The servant as a living part of its world. One left behind in an unloaded chunk is brought in by loading that
     * chunk, so that recalling or calling it never works on a stale copy (which could hand out its gear twice).
     */
    @Nullable
    private static EntityLiving fetch(UUID owner, UUID id) {
        Map<UUID, EntityLiving> army = ARMY.get(owner);
        EntityLiving servant = army == null ? null : army.get(id);
        if (servant == null || servant.isDead && servant.getHealth() <= 0 || !(servant.world instanceof WorldServer)) return null;
        WorldServer world = (WorldServer) servant.world;
        if (world.getEntityFromUuid(id) == servant) return servant;
        world.getChunkProvider().loadChunk(servant.chunkCoordX, servant.chunkCoordZ);
        army = ARMY.get(owner);
        EntityLiving fresh = army == null ? null : army.get(id);
        return fresh != null && world.getEntityFromUuid(id) == fresh ? fresh : null;
    }

    /** Brings one servant to the player, wherever it was left. */
    static void callOne(EntityPlayerMP player, UUID id) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        EntityLiving servant = fetch(player.getUniqueID(), id);
        boolean moved = servant != null && servant.world == player.world
                && ServantAi.callNearOwner(player.getServerWorld(), servant, player);
        if (moved && servant instanceof EntitySpiderQueen)
            QueenArmyData.get(player).update(player.getUniqueID(), (EntitySpiderQueen) servant);
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.squad.call_result", moved ? 1 : 0, moved ? 0 : 1), true);
    }

    static void recallOne(EntityPlayerMP player, UUID id) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        UUID owner = player.getUniqueID();
        EntityLiving servant = fetch(owner, id);
        if (servant == null) {
            // Nothing to be found: free the place. A copy that turns up later is removed on joining and returns its gear.
            Map<UUID, EntityLiving> army = ARMY.get(owner);
            boolean tracked = army != null && army.remove(id) != null;
            QueenArmyData queens = QueenArmyData.get(player);
            if (id.equals(queens.activeId(owner))) finishRecall(player, Math.max(0, queens.recall(owner)), "recalled_one");
            else if (tracked) finishRecall(player, 0, "recalled_one");
            else status(player, "recall_unavailable");
            return;
        }
        if (!untrack(owner, servant)) {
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
        if (progress != null && player.ticksExisted % 5 == 0) AutoSkills.tick(player, progress);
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
            AutoSkills.forget(event.player.getUniqueID());
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerChangedDimensionEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        // The servants cannot cross over on their own: they are recalled and raised again beside the master on the other side.
        java.util.List<ServantType> follow = new java.util.ArrayList<>();
        for (EntityLiving servant : servantsOf(player)) {
            ServantType type = ServantType.of(servant);
            if (type != null && !type.isQueen() && servant.isEntityAlive()) follow.add(type);
        }
        dismissArmy(player.getUniqueID(), false);
        AutoSkills.forget(player.getUniqueID());
        if (follow.isEmpty() || event.fromDim == PenaltyZone.ID || event.toDim == PenaltyZone.ID) return;
        carrying = true;
        try {
            for (ServantType type : follow) raiseAround(player, type);
        } finally {
            carrying = false;
        }
        BestiaryProgressNetwork.sendProgress(player);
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
        if (EntityRoyalHerald.isEscort(entity)) {
            EntityLiving knight = (EntityLiving) entity;
            if (EntityRoyalHerald.linked(knight)) ServantAi.install(knight);
            else { knight.setDead(); event.setCanceled(true); }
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
            if (ServantType.of(servant) == ServantType.ZOMBIE) {
                ZombieSkills.restoreOnJoin((EntityZombie) servant);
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
        AutoSkills.clear();
        ARMY.clear();
    }
}
