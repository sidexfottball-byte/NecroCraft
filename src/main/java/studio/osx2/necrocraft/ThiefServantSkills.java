package studio.osx2.necrocraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * The skills of a vagrant who serves a necromancer.
 * Slot 0, the shadow veil: with the owner at low health and enemies near (or on the Use button) he runs to the owner and
 * throws a smoke pellet; for five seconds the hostile creatures around lose their target.
 * Slot 1, lockpicking: needed for locked chests; the button sends him to the nearest chest at once.
 * Slot 2, loot collection: he picks up items left lying near the owner; the button sends him now.
 * Slot 3, nimble hands: higher ranks open chests faster. Slot 4, shadow scouting, is not made yet.
 */
final class ThiefServantSkills {
    private static final float LOW_HEALTH = .35F;
    private static final int PAUSE = 1200, RUSH = 80, VEIL = 100;
    /** Per owner: veil until, rushing until (world time). */
    private static final Map<UUID, long[]> STATE = new HashMap<>();

    private ThiefServantSkills() {}

    private static EntityThief find(EntityPlayerMP player) {
        for (EntityLiving servant : Servants.servantsOf(player)) {
            if (servant instanceof EntityThief && servant.isEntityAlive()) return (EntityThief) servant;
        }
        return null;
    }

    private static void status(EntityPlayerMP player, String key, Object... values) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.thief.skill." + key, values), true);
    }

    /** The Use button and the automatic trigger share this. */
    static void command(EntityPlayerMP player, int slot) {
        if (!player.isEntityAlive() || player.isSpectator()) return;
        EntityThief thief = find(player);
        if (thief == null) {
            status(player, "absent");
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        if (slot > 2) {
            status(player, "passive");
            return;
        }
        if (progress.soul(ServantType.THIEF.id).thiefRank(slot) == 0) {
            status(player, "locked");
            return;
        }
        long now = Servants.worldTime(player);
        long remaining = progress.skillReadyAt(ServantType.THIEF, slot) - now;
        if (remaining > 0) {
            status(player, "cooldown", (remaining + 19) / 20);
            return;
        }
        if (slot == 0) {
            long[] state = STATE.computeIfAbsent(player.getUniqueID(), key -> new long[2]);
            state[1] = now + RUSH;
            thief.setAttackTarget(null);
            progress.setSkillReadyAt(ServantType.THIEF, slot, now + PAUSE);
        } else {
            if (slot == 1) thief.forceScan = true;
            else thief.forceGather = true;
            progress.setSkillReadyAt(ServantType.THIEF, slot, now + 100);
        }
        BestiaryProgressNetwork.sendProgress(player);
    }

    /** Every five ticks: the automatic veil, the rush towards the owner and the veil itself. */
    static void tick(EntityPlayerMP player, long now, boolean enemy) {
        EntityThief thief = find(player);
        if (thief == null) return;
        long[] state = STATE.computeIfAbsent(player.getUniqueID(), key -> new long[2]);
        if (now < state[0]) {
            for (EntityLiving mob : player.world.getEntitiesWithinAABB(EntityLiving.class, thief.getEntityBoundingBox().grow(12))) {
                if (mob.getAttackTarget() != null && mob != thief && Servants.ownerOf(mob) == null
                        && (mob.getAttackTarget() == player || Servants.ownerOf(mob.getAttackTarget()) != null)) {
                    mob.setAttackTarget(null);
                    mob.getNavigator().clearPath();
                }
            }
            return;
        }
        if (enemy && now >= state[1] && player.getHealth() <= player.getMaxHealth() * LOW_HEALTH) command(player, 0);
        if (now < state[1]) {
            if (thief.getDistanceSq(player) > 16) {
                thief.getNavigator().tryMoveToEntityLiving(player, 1.7);
            } else {
                thief.smoke(false);
                state[0] = now + VEIL;
                state[1] = 0;
            }
        }
    }
}