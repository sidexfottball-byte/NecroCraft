package studio.osx2.necrocraft;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/** Operator-only, no-reward fight on an empty test field; never affects tower bosses. */
final class NecromancerPreviewCommand extends CommandBase {
    private static final String PREFIX = "necrocraft.necromancer_preview.";
    private static final String[] ACTIONS = {"spawn", "fight", "attack", "remove"};
    private static final String[] MOVES = {"cleave", "slam", "spin", "cast", "beam", "blink",
            "summon", "flight", "echo", "ritual", "roar", "stun", "death", "crownrift", "crownshadow", "crownseal"};
    private static final String OWNER = "necrocraft.necromancer_preview_owner";

    @Override public String getName() { return "necro_necromancer"; }
    @Override public String getUsage(ICommandSender s) { return PREFIX + "usage"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0 || !Arrays.asList(ACTIONS).contains(args[0])) throw new CommandException(getUsage(sender));
        if (args.length != (args[0].equals("attack") ? 2 : 1)) throw new CommandException(getUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        WorldServer world = player.getServerWorld();
        String id = player.getUniqueID().toString();
        List<EntityNecromancer> nearby = world.getEntitiesWithinAABB(EntityNecromancer.class,
                player.getEntityBoundingBox().grow(64), e -> e.isEntityAlive() && e.isPreview() && id.equals(e.getEntityData().getString(OWNER)));
        EntityNecromancer boss = nearby.isEmpty() ? null : nearby.get(0);
        if ("spawn".equals(args[0])) {
            if (boss != null) throw new CommandException(PREFIX + "already");
            Vec3d look = player.getLookVec();
            Vec3d facing = new Vec3d(look.x, 0, look.z).normalize();
            double x = player.posX + facing.x * 6, y = player.posY, z = player.posZ + facing.z * 6;
            AxisAlignedBB box = new AxisAlignedBB(x - .72, y, z - .72, x + .72, y + 3.4, z + .72);
            if (!world.getCollisionBoxes(player, box).isEmpty()
                    || !world.getBlockState(new BlockPos(x, y - .12, z)).getMaterial().blocksMovement())
                throw new CommandException(PREFIX + "space");
            boss = new EntityNecromancer(world);
            boss.setLocationAndAngles(x, y, z, player.rotationYaw + 180F, 0F);
            boss.getEntityData().setBoolean(EntityNecromancer.PREVIEW, true);
            boss.getEntityData().setBoolean(EntityNecromancer.PREVIEW_MANUAL, true);
            boss.getEntityData().setString(OWNER, id);
            if (!world.spawnEntity(boss)) throw new CommandException(PREFIX + "space");
            player.sendMessage(new TextComponentTranslation(PREFIX + "spawned"));
            return;
        }
        if (boss == null) throw new CommandException(PREFIX + "missing");
        if ("remove".equals(args[0])) {
            boss.removePreview(world);
            player.sendMessage(new TextComponentTranslation(PREFIX + "removed"));
        } else if ("fight".equals(args[0])) {
            boss.getEntityData().setBoolean(EntityNecromancer.PREVIEW_MANUAL, false);
            player.sendMessage(new TextComponentTranslation(PREFIX + "fighting"));
        } else {
            if (!Arrays.asList(MOVES).contains(args[1])) throw new CommandException(PREFIX + "moves", String.join(", ", MOVES));
            boss.playPreview(world, player, args[1]);
            player.sendMessage(new TextComponentTranslation(PREFIX + "played", args[1]));
        }
    }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] args, @Nullable BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, ACTIONS);
        if (args.length == 2 && "attack".equals(args[0])) return getListOfStringsMatchingLastWord(args, MOVES);
        return Collections.emptyList();
    }
}
