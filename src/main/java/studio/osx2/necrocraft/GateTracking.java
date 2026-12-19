package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

/** Stateless authorization for gate navigation; a selected entrance lives only in the client session. */
final class GateTracking {
    private GateTracking() {}

    static boolean open(GateData.Gate gate, long now) {
        return gate != null && gate.pos != null && !gate.cleared && !gate.broken && now < gate.deadline
                && gate.rank >= 0 && gate.rank < GateRules.COUNT;
    }

    static boolean privateAccess(EntityPlayerMP player, GateData.Gate gate) {
        if (!gate.private_()) return true;
        if (gate.owner == null) return false;
        if (gate.owner.equals(player.getUniqueID())) return true;
        for (EntityPlayerMP mate : HunterTeam.mates(player))
            if (gate.owner.equals(mate.getUniqueID())) return true;
        return false;
    }

    static boolean eligible(EntityPlayerMP player, int rank, boolean ignoreRank) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        return progress != null && player.isEntityAlive() && !player.isSpectator()
                && progress.system.getInteger("ZoneTicks") <= 0
                && (ignoreRank || player.isCreative()
                    || PlayerExperience.levelAt(progress.playerExperience()) >= GateRules.LEVELS[rank]);
    }

    static boolean lairOpen(EntityLairPortal portal) {
        return !portal.back() && !portal.isHomeward() && portal.templeMode() == 0 && portal.linked() && portal.available();
    }

    static Target validate(EntityPlayerMP player, int kind, int id) {
        if (id <= 0 || (kind != 0 && kind != 1)) return null;
        WorldServer world = player.getServer().getWorld(0);
        if (world == null) return null;
        if (kind == 0) {
            GateData.Gate gate = GateData.get(world).gates.get(id);
            if (!open(gate,world.getTotalWorldTime()) || !privateAccess(player,gate)
                    || !eligible(player,gate.rank,gate.private_())) return null;
            return new Target(gate.rank,gate.pos.getX()+.5,gate.pos.getY(),gate.pos.getZ()+.5);
        }
        Entity entity = world.getEntityByID(id);
        if (!(entity instanceof EntityLairPortal)) return null;
        EntityLairPortal portal = (EntityLairPortal)entity;
        int rank = GateRules.clamp(portal.kind().rank());
        if (!lairOpen(portal) || !eligible(player,rank,!NecroCraftConfig.GATES.lairsNeedRank)) return null;
        return new Target(rank,portal.posX,portal.posY,portal.posZ);
    }

    static final class Target {
        final int rank;
        final double x,y,z;
        Target(int rank,double x,double y,double z) {
            this.rank=rank;this.x=x;this.y=y;this.z=z;
        }
    }
}
