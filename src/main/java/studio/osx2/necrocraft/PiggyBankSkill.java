package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PiggyBankSkill implements PigSkill.Command {
    private static final DamageSource TRANSFER = new DamageSource("necrocraft.piggy_bank")
            .setDamageBypassesArmor().setDamageIsAbsolute();
    private static final Map<UUID, Bank> BANKS = new HashMap<>();

    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return PigSkills.CONFIG.bankCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityPig pig, int rank) {
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        float fraction = (float) (atRank(config.bankFirstPercent, config.bankLastPercent, rank) / 100);
        BANKS.put(owner.getUniqueID(), new Bank(pig, owner, fraction, pig.world.getTotalWorldTime() + ParrotSkills.scale(20L * config.bankSeconds)));
        pig.playSound(SoundEvents.ENTITY_PIG_AMBIENT, 1, 1.35F);
        PigSkills.status(owner, "bank_ready");
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void redirectDamage(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || event.getAmount() <= 0 || event.getSource() == TRANSFER) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.getEntityLiving();
        Bank bank = BANKS.get(owner.getUniqueID());
        if (bank == null || bank.owner != owner || !PigSkills.available(owner, bank.pig)
                || owner.world.getTotalWorldTime() >= bank.until) return;
        float moved = event.getAmount() * bank.fraction;
        int resistance = bank.pig.hurtResistantTime;
        bank.pig.hurtResistantTime = 0;
        try {
            if (bank.pig.attackEntityFrom(TRANSFER, moved)) event.setAmount(Math.max(0, event.getAmount() - moved));
        } finally {
            bank.pig.hurtResistantTime = Math.max(resistance, bank.pig.hurtResistantTime);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || BANKS.isEmpty()) return;
        Iterator<Bank> iterator = BANKS.values().iterator();
        while (iterator.hasNext()) {
            Bank bank = iterator.next();
            if (bank.world != event.world) continue;
            if (!PigSkills.available(bank.owner, bank.pig)) {
                iterator.remove();
            } else if (event.world.getTotalWorldTime() >= bank.until) {
                iterator.remove();
                squeal(bank.pig);
            }
        }
    }

    private static void squeal(EntityPig pig) {
        NecroCraftConfig.PigSkills config = PigSkills.CONFIG;
        double radius = config.bankRadius;
        pig.playSound(SoundEvents.ENTITY_PIG_HURT, 1.3F, 1.45F);
        ((WorldServer) pig.world).spawnParticle(EnumParticleTypes.CLOUD,
                pig.posX, pig.posY + .5, pig.posZ, 42, radius * .43, .4, radius * .43, .14);
        for (EntityLiving enemy : pig.world.getEntitiesWithinAABB(EntityLiving.class, pig.getEntityBoundingBox().grow(radius),
                target -> target.getDistanceSq(pig) <= radius * radius && ServantSkills.canControl(target))) {
            if (!pig.getEntitySenses().canSee(enemy)) continue;
            double x = pig.posX - enemy.posX;
            double z = pig.posZ - enemy.posZ;
            if (x * x + z * z < .0001) x = 1;
            enemy.knockBack(pig, (float) config.bankKnockback, x, z);
        }
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (!event.getEntity().world.isRemote) {
            BANKS.values().removeIf(bank -> bank.pig == event.getEntityLiving() || bank.owner == event.getEntityLiving());
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { BANKS.remove(event.player.getUniqueID()); }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { BANKS.remove(event.player.getUniqueID()); }

    static void clearSession() { BANKS.clear(); }

    private static final class Bank {
        final EntityPig pig;
        final EntityPlayerMP owner;
        final WorldServer world;
        final float fraction;
        final long until;

        Bank(EntityPig pig, EntityPlayerMP owner, float fraction, long until) {
            this.pig = pig;
            this.owner = owner;
            this.world = owner.getServerWorld();
            this.fraction = fraction;
            this.until = until;
        }
    }
}
