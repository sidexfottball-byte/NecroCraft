package studio.osx2.necrocraft;

import net.minecraft.block.material.Material;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.PlayerNotFoundException;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class NecroQaCommand extends CommandBase {
    private static final String MOB_OWNER = "NecroQaMobOwner";
    private static final int SEARCH_RADIUS = 48;
    private static final String[] ROOMS = {"arena", "gates", "range"};
    private static final String[] BOSS_COMMANDS = {"spawn", "act", "phase", "mode", "status", "reset", "remove"};
    private static final String ACT_USAGE = "/necro_qa boss act <action> [player]";
    private static final String[] ATTACKS = {"scream", "bite", "sweep", "toss", "leap", "web", "web_shot",
            "venom", "harpoon", "brood", "grab", "blink", "cocoon", "claw_strike", "ruin_slam",
            "special", "variant_bite", "variant_brood",
            "acid_spit", "toxic_fog", "infected_web", "acid_rain", "epidemic",
            "shadow_step", "void_web", "rift", "illusions", "swap", "collapse", "shadow_hunt", "dark_web", "darkness"};
    private static final String[] GATES = {"status", "open", "close"};
    private static final String[] MODES = {"manual", "auto"};
    private static final String[] MOB_COMMANDS = {"spawn", "clear"};
    private static final String[] ROOT = {"help", "room", "boss", "gate", "mob", "heal", "skills"};

    @Override
    public String getName() { return "necro_qa"; }

    @Override
    public String getUsage(ICommandSender sender) { return "/necro_qa <room|boss|gate|mob|heal|skills> ... (help lists them; skills <max|now>)"; }

    @Override
    public int getRequiredPermissionLevel() { return 2; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0 || args.length == 1 && args[0].equals("help")) {
            reply(sender, "/necro_qa room <arena|gates|range> | gate <status|open|close>");
            reply(sender, "/necro_qa boss spawn [crimson|plague|void|abyss] [x y z] | status | reset | remove");
            reply(sender, "/necro_qa boss phase <1|2|3> | mode <manual|auto>");
            reply(sender, ACT_USAGE + " — Tab lists the attacks; special runs the current phase's signature move.");
            reply(sender, "/necro_qa mob spawn <id> [count] | mob clear | heal [player]");
            reply(sender, "/necro_qa skills max (all servant skills to top rank, no cooldowns) | skills now (every ready skill goes off)");
            return;
        }
        switch (args[0]) {
            case "room": {
                require(args.length == 2 && matches(args[1], ROOMS), "/necro_qa room <arena|gates|range>");
                EntityPlayerMP player = player(sender);
                BlockPos entry = QaRooms.build(player, args[1]);
                player.connection.setPlayerLocation(entry.getX() + .5, entry.getY(), entry.getZ() + .5, player.rotationYaw, 0);
                reply(sender, "Built " + args[1] + " at " + coordinates(entry) + ".");
                return;
            }
            case "boss":
                boss(server, sender, player(sender), args);
                return;
            case "gate":
                require(args.length == 2 && matches(args[1], GATES), "/necro_qa gate <status|open|close>");
                reply(sender, QaRooms.gate(player(sender), args[1]));
                return;
            case "mob":
                mob(player(sender), args);
                return;
            case "skills": {
                skills(sender, args[1 < args.length ? 1 : 0]);
                return;
            }
            case "heal": {
                require(args.length <= 2, "/necro_qa heal [player]");
                EntityPlayerMP player = args.length == 2 ? getPlayer(server, sender, args[1]) : player(sender);
                player.setHealth(player.getMaxHealth());
                player.getFoodStats().addStats(20, 1F);
                reply(sender, "Restored health and food for " + player.getName() + ".");
                return;
            }
            default: throw new WrongUsageException(getUsage(sender));
        }
    }

    private static void boss(MinecraftServer server, ICommandSender sender, EntityPlayerMP actor, String[] args)
            throws CommandException {
        require(args.length >= 2 && matches(args[1], BOSS_COMMANDS), "/necro_qa boss <" + String.join("|", BOSS_COMMANDS) + ">");
        WorldServer world = actor.getServerWorld();
        EntitySpiderQueen boss = nearestBoss(actor);
        if (args[1].equals("spawn")) {
            QueenVariant requestedVariant = args.length > 2 ? QueenVariant.byId(args[2]) : null;
            int coordinatesAt = requestedVariant == null ? 2 : 3;
            require(args.length == coordinatesAt || args.length == coordinatesAt + 3,
                    "/necro_qa boss spawn [crimson|plague|void|abyss] [x y z]");
            if (boss != null) throw new CommandException("A test Spider Queen is already nearby. Use /necro_qa boss remove first.");
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL) throw new CommandException("Set a non-Peaceful difficulty to test the Spider Queen.");
            boss = new EntitySpiderQueen(world);
            if (requestedVariant != null) boss.setVariant(requestedVariant);
            if (args.length == coordinatesAt + 3) {
                BlockPos requested = parseBlockPos(sender, args, coordinatesAt, false);
                boss.setLocationAndAngles(requested.getX() + .5, requested.getY(), requested.getZ() + .5, actor.rotationYaw + 180, 0);
            } else {
                // Leave room in front of the fangs without making the first grab depend on pathfinding.
                EnumFacing forward = actor.getHorizontalFacing();
                boss.setLocationAndAngles(actor.posX + 3.4 * forward.getFrontOffsetX(), actor.getPosition().getY(),
                        actor.posZ + 3.4 * forward.getFrontOffsetZ(), actor.rotationYaw + 180, 0);
            }
            if (actor.getDistanceSq(boss) > 32 * 32 || !fits(world, actor, boss, false)) {
                throw new CommandException("The Queen needs a clear, level position within 32 blocks (5.5 wide, 3.2 high). Try /necro_qa room arena.");
            }
            boss.prepareQa();
            boss.setCustomNameTag("QA " + boss.variant().id);
            if (!world.spawnEntity(boss)) throw new CommandException("The server refused the test boss spawn.");
            reply(sender, "Spawned test Spider Queen at " + coordinates(boss.getPosition()) + ". " + boss.qaStatus());
            return;
        }
        if (boss == null) throw new CommandException("No test Spider Queen within 48 blocks. Use /necro_qa boss spawn.");
        switch (args[1]) {
            case "act":
                require((args.length == 3 || args.length == 4) && matches(args[2], ATTACKS), ACT_USAGE);
                EntityPlayerMP target = args.length == 4 ? getPlayer(server, sender, args[3]) : actor;
                boss.qaAttack(args[2], target);
                reply(sender, "Started " + args[2] + " against " + target.getName() + ". " + boss.qaStatus());
                return;
            case "phase":
                require(args.length == 3, "/necro_qa boss phase <1|2|3>");
                boss.qaPhase(parseInt(args[2], 1, 3));
                break;
            case "mode":
                require(args.length == 3 && matches(args[2], MODES), "/necro_qa boss mode <manual|auto>");
                boss.qaAutomatic(args[2].equals("auto"));
                break;
            case "remove":
                require(args.length == 2, "/necro_qa boss remove");
                boss.qaRemove();
                reply(sender, "Removed the test Spider Queen.");
                return;
            case "reset":
                require(args.length == 2, "/necro_qa boss reset");
                boss.qaReset();
                break;
            default: require(args.length == 2, "/necro_qa boss status");
        }
        reply(sender, boss.qaStatus());
    }

    @Nullable
    private static EntitySpiderQueen nearestBoss(EntityPlayerMP actor) {
        EntitySpiderQueen nearest = null;
        double distance = SEARCH_RADIUS * SEARCH_RADIUS;
        for (EntitySpiderQueen queen : actor.getServerWorld().getEntitiesWithinAABB(EntitySpiderQueen.class,
                searchBounds(actor), entity -> entity.isQaBoss() && entity.isEntityAlive())) {
            double to = actor.getDistanceSq(queen);
            if (to <= distance) {
                distance = to;
                nearest = queen;
            }
        }
        return nearest;
    }

    private static void mob(EntityPlayerMP actor, String[] args) throws CommandException {
        require(args.length >= 2 && matches(args[1], MOB_COMMANDS), "/necro_qa mob <spawn|clear>");
        WorldServer world = actor.getServerWorld();
        if (args[1].equals("clear")) {
            require(args.length == 2, "/necro_qa mob clear");
            List<EntityLiving> testMobs = world.getEntitiesWithinAABB(EntityLiving.class, searchBounds(actor),
                    entity -> entity.getEntityData().hasUniqueId(MOB_OWNER)
                            && actor.getUniqueID().equals(entity.getEntityData().getUniqueId(MOB_OWNER)));
            for (EntityLiving entity : testMobs) entity.setDead();
            reply(actor, "Removed " + testMobs.size() + " of your nearby test mobs.");
            return;
        }
        require(args.length == 3 || args.length == 4, "/necro_qa mob spawn <id> [1-8]");
        ServantType type = ServantType.byId(new ResourceLocation(args[2]));
        if (type == null || type.category == ServantType.Category.BOSS || !type.isEnabled()) {
            throw new CommandException("Use the ID of an enabled non-boss mob from the bestiary (Tab lists IDs).");
        }
        if (type.hostile && world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            throw new CommandException("Set a non-Peaceful difficulty for hostile mobs.");
        }
        int count = args.length == 4 ? parseInt(args[3], 1, 8) : 1;
        boolean aquatic = type == ServantType.SQUID || type == ServantType.GUARDIAN;
        EnumFacing forward = actor.getHorizontalFacing();
        Vec3d eyes = actor.getPositionEyes(1);
        RayTraceResult aim = world.rayTraceBlocks(eyes, eyes.add(actor.getLook(1).scale(16)), aquatic, true, false);
        BlockPos center = actor.getPosition().offset(forward, 5);
        if (aim != null && aim.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockPos hit = aim.getBlockPos();
            center = aquatic && world.getBlockState(hit).getMaterial() == Material.WATER ? hit : hit.offset(aim.sideHit);
        }
        List<EntityLiving> prepared = new ArrayList<>(count);
        EntityLiving next = type.create(world);
        int spacing = Math.max(2, MathHelper.ceil(next.width));
        for (int depth : new int[]{0, 1, -1}) {
            for (int lane : new int[]{0, 1, -1, 2, -2}) {
                BlockPos cell = center.offset(forward, depth * spacing).offset(forward.rotateY(), lane * spacing);
                for (int height : new int[]{0, 1, -1}) {
                    next.setLocationAndAngles(cell.getX() + .5, cell.getY() + height, cell.getZ() + .5, actor.rotationYaw + 180, 0);
                    if (!fits(world, actor, next, aquatic)) continue;
                    boolean overlap = false;
                    for (EntityLiving placed : prepared) {
                        if (placed.getEntityBoundingBox().intersects(next.getEntityBoundingBox())) {
                            overlap = true;
                            break;
                        }
                    }
                    if (overlap) continue;
                    prepared.add(next);
                    if (prepared.size() == count) {
                        spawnMobs(actor, type, prepared);
                        return;
                    }
                    next = type.create(world);
                    break;
                }
            }
        }
        throw new CommandException(aquatic ? "Aim at clear water with enough room for the group."
                : "Aim at a clear floor with enough room for the group.");
    }

    private static void spawnMobs(EntityPlayerMP actor, ServantType type, List<EntityLiving> prepared) throws CommandException {
        WorldServer world = actor.getServerWorld();
        for (int i = 0; i < prepared.size(); i++) {
            EntityLiving mob = prepared.get(i);
            mob.getEntityData().setUniqueId(MOB_OWNER, actor.getUniqueID());
            mob.enablePersistence();
            if (!world.spawnEntity(mob)) {
                for (int undo = 0; undo < i; undo++) prepared.get(undo).setDead();
                throw new CommandException("The server refused the test mob spawn.");
            }
        }
        reply(actor, "Spawned " + prepared.size() + " × " + type.id + ".");
    }

    private static boolean fits(WorldServer world, EntityPlayerMP actor, EntityLiving entity, boolean aquatic) {
        BlockPos pos = entity.getPosition();
        AxisAlignedBB body = entity.getEntityBoundingBox();
        BlockPos min = new BlockPos(body.minX, body.minY - 1, body.minZ);
        BlockPos max = new BlockPos(body.maxX, body.maxY, body.maxZ);
        if (min.getY() < 0 || max.getY() >= world.getHeight() || !world.isAreaLoaded(min, max)
                || !world.getWorldBorder().contains(min) || !world.getWorldBorder().contains(max)
                || QueenDungeons.intersectsExisting(world, body)) return false;
        for (BlockPos cell : BlockPos.getAllInBoxMutable(min, max)) {
            if (!world.isBlockModifiable(actor, cell)) return false;
        }
        boolean surface = aquatic ? world.getBlockState(pos).getMaterial() == Material.WATER
                : world.isSideSolid(pos.down(), EnumFacing.UP) && !world.containsAnyLiquid(body);
        return surface && world.getCollisionBoxes(entity, body).isEmpty() && world.checkNoEntityCollision(body, entity);
    }

    private static AxisAlignedBB searchBounds(EntityPlayerMP actor) {
        return actor.getEntityBoundingBox().grow(SEARCH_RADIUS);
    }

    private static EntityPlayerMP player(ICommandSender sender) throws PlayerNotFoundException {
        Entity entity = sender.getCommandSenderEntity();
        if (entity instanceof EntityPlayerMP) return (EntityPlayerMP) entity;
        throw new PlayerNotFoundException("commands.generic.player.unspecified");
    }

    private static String coordinates(BlockPos pos) { return pos.getX() + " " + pos.getY() + " " + pos.getZ(); }

    /** Shared with /necro_skills, which exists even when the QA commands are switched off. */
    static void skills(ICommandSender sender, String mode) throws CommandException {
        require(mode.equals("max") || mode.equals("now"), "/necro_skills <max|now>");
        EntityPlayerMP player = player(sender);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) throw new CommandException("No bestiary progress for this player yet.");
        if (mode.equals("now")) {
            reply(sender, "Started " + AutoSkills.force(player, progress) + " skills.");
            return;
        }
        int types = 0;
        for (ServantType type : ServantType.values()) {
            if (!type.hasSkills()) continue;
            progress.extract(type.id);
            progress.gainSoulExperience(type.id, Integer.MAX_VALUE / 2);
            boolean raised;
            do {
                raised = false;
                for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++) raised |= progress.raiseRank(type.id, skill);
            } while (raised);
            for (int slot = 0; slot < SoulProgress.NODE_COUNT; slot++) progress.setSkillReadyAt(type, slot, 0);
            types++;
        }
        BestiaryProgressNetwork.sendProgress(player);
        reply(sender, "Raised the skills of " + types + " mobs to the top rank.");
    }

    private static void require(boolean condition, String usage) throws WrongUsageException {
        if (!condition) throw new WrongUsageException(usage);
    }

    private static boolean matches(String arg, String[] options) {
        for (String option : options) if (option.equals(arg)) return true;
        return false;
    }

    private static void reply(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString("[Necro QA] " + message));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
        switch (args.length) {
            case 1: return getListOfStringsMatchingLastWord(args, ROOT);
            case 2:
                switch (args[0]) {
                    case "room": return getListOfStringsMatchingLastWord(args, ROOMS);
                    case "gate": return getListOfStringsMatchingLastWord(args, GATES);
                    case "boss": return getListOfStringsMatchingLastWord(args, BOSS_COMMANDS);
                    case "mob": return getListOfStringsMatchingLastWord(args, MOB_COMMANDS);
                    case "heal": return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
                    default: break;
                }
                break;
            case 3:
                if (args[0].equals("boss")) {
                    switch (args[1]) {
                        case "spawn": return getListOfStringsMatchingLastWord(args, QueenVariant.ids());
                        case "act": return getListOfStringsMatchingLastWord(args, ATTACKS);
                        case "phase": return getListOfStringsMatchingLastWord(args, "1", "2", "3");
                        case "mode": return getListOfStringsMatchingLastWord(args, MODES);
                        default: break;
                    }
                }
                if (args[0].equals("mob") && args[1].equals("spawn")) {
                    List<String> ids = new ArrayList<>();
                    for (ServantType type : ServantType.values()) {
                        if (type.category != ServantType.Category.BOSS && type.isEnabled()) {
                            ids.add(args[2].indexOf(':') < 0 ? type.id.getResourcePath() : type.id.toString());
                        }
                    }
                    return getListOfStringsMatchingLastWord(args, ids);
                }
                break;
            case 4:
                if (args[0].equals("boss") && args[1].equals("act")) {
                    return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
                }
                break;
            default: break;
        }
        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        return index == 1 && args[0].equals("heal")
                || index == 3 && args[0].equals("boss") && args[1].equals("act");
    }
}
