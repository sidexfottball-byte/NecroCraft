package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/**
 * One fight for all of a player's servants. They split between the enemies around instead of crowding one: the marked
 * enemy gets half of them, what the owner struck gets an even share, and with a single enemy everyone takes it.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SquadCombat {
    public static final int MARK_RANGE = 32;
    private static final int RANGE = 24, FIGHT_TICKS = 160, MARK_TICKS = 1200;
    private static final double NOTICE_SQ = 12 * 12;
    private static final Map<EntityPlayerMP, Combat> ACTIVE = new WeakHashMap<>();
    private static SimpleNetworkWrapper channel;
    /** Client side: the entity number of the marked enemy, or -1. */
    public static volatile int shownMark = -1;

    private SquadCombat() {}

    private static final class Combat {
        UUID focus, mark;
        final Set<UUID> threats = new LinkedHashSet<>();
        long until, markUntil;
        int range = RANGE;
    }

    static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_mark");
        channel.registerMessage(AskHandler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(ShowHandler.class, Show.class, 1, Side.CLIENT);
    }

    private static Combat fight(EntityPlayerMP owner) {
        Combat fight = ACTIVE.computeIfAbsent(owner, p -> new Combat());
        fight.until = Math.max(fight.until, owner.world.getTotalWorldTime() + FIGHT_TICKS);
        return fight;
    }

    /** The owner struck something. */
    static void struck(EntityPlayerMP owner, EntityLivingBase enemy, int echoRange) {
        Combat fight = fight(owner);
        fight.focus = enemy.getUniqueID();
        fight.range = Math.max(RANGE, echoRange);
        assign(owner, fight);
    }

    /** Something struck the owner or one of the servants. */
    static void alarmed(EntityPlayerMP owner, EntityLivingBase enemy) {
        Combat fight = fight(owner);
        if (fight.threats.add(enemy.getUniqueID())) assign(owner, fight);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 5 != 0) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.player;
        Combat fight = ACTIVE.get(owner);
        if (fight == null) return;
        long now = owner.world.getTotalWorldTime();
        if (fight.mark != null) {
            EntityLivingBase marked = find(owner, fight.mark);
            if (now >= fight.markUntil || marked == null || !marked.isEntityAlive()) {
                fight.mark = null;
                show(owner, -1);
            }
        }
        if (!owner.isEntityAlive() || owner.isSpectator() || now >= fight.until && fight.mark == null) {
            if (fight.mark != null) show(owner, -1);
            ACTIVE.remove(owner);
            return;
        }
        assign(owner, fight);
    }

    @Nullable
    private static EntityLivingBase find(EntityPlayerMP owner, @Nullable UUID id) {
        if (id == null) return null;
        Entity found = owner.getServerWorld().getEntityFromUuid(id);
        return found instanceof EntityLivingBase ? (EntityLivingBase) found : null;
    }

    private static boolean valid(EntityPlayerMP owner, @Nullable EntityLivingBase enemy, int range) {
        return enemy != null && enemy.world == owner.world && ServantAi.isAttackable(enemy)
                && owner.getDistanceSq(enemy) <= range * range;
    }

    /** Left alone until they start it themselves: neutral creatures and the great ones who wait to be woken. */
    private static boolean calm(EntityLivingBase enemy) {
        return !enemy.isNonBoss() || enemy instanceof EntityEnderman || enemy instanceof EntityPigZombie
                || enemy instanceof EntityGoblin || enemy instanceof EntitySpiderQueen || enemy instanceof EntityIgris
                || enemy instanceof EntityBellion;
    }

    private static boolean engaged(EntityPlayerMP owner, EntityLivingBase enemy) {
        EntityLivingBase prey = enemy instanceof EntityLiving ? ((EntityLiving) enemy).getAttackTarget() : null;
        EntityLivingBase hurtBy = enemy.getRevengeTarget();
        return prey == owner || hurtBy == owner || prey != null && owner.getUniqueID().equals(Servants.ownerOf(prey))
                || hurtBy != null && owner.getUniqueID().equals(Servants.ownerOf(hurtBy));
    }

    private static boolean noticed(EntityPlayerMP owner, EntityLivingBase enemy, List<EntityLiving> fighters) {
        boolean byOwner = owner.getDistanceSq(enemy) <= NOTICE_SQ;
        for (EntityLiving fighter : fighters)
            if ((byOwner || fighter.getDistanceSq(enemy) <= NOTICE_SQ) && fighter.canEntityBeSeen(enemy)) return true;
        return false;
    }

    private static boolean canFight(EntityLiving fighter, EntityLivingBase enemy) {
        // The spiders of the field guide only ever bite monsters.
        return enemy instanceof IMob || SpiderFieldGuide.of(net.minecraft.entity.EntityList.getKey(fighter)) == null;
    }

    private static void assign(EntityPlayerMP owner, Combat fight) {
        WorldServer world = owner.getServerWorld();
        EntityLivingBase marked = find(owner, fight.mark);
        if (!valid(owner, marked, MARK_RANGE)) marked = null;
        int range = marked != null ? Math.max(fight.range, MARK_RANGE) : fight.range;
        List<EntityLiving> fighters = new ArrayList<>();
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if (ServantAi.canOrder(world, servant, ServantType.of(servant)) && servant.getDistanceSq(owner) <= range * range)
                fighters.add(servant);
        }
        if (fighters.isEmpty()) return;

        Set<EntityLivingBase> enemies = new LinkedHashSet<>();
        if (marked != null) enemies.add(marked);
        EntityLivingBase struck = find(owner, fight.focus);
        if (valid(owner, struck, range)) enemies.add(struck);
        else struck = null;
        for (UUID id : fight.threats) {
            EntityLivingBase threat = find(owner, id);
            if (valid(owner, threat, range)) enemies.add(threat);
        }
        boolean raging = false;
        for (EntityLivingBase enemy : world.getEntitiesWithinAABB(EntityLivingBase.class,
                owner.getEntityBoundingBox().grow(range, 8, range), e -> e instanceof IMob && valid(owner, e, range))) {
            if (engaged(owner, enemy)) {
                enemies.add(enemy);
                raging = true;
            } else if (!calm(enemy) && noticed(owner, enemy, fighters)) enemies.add(enemy);
        }
        // The fight lasts as long as somebody is still after the owner or a servant.
        if (raging) fight.until = Math.max(fight.until, world.getTotalWorldTime() + 60);
        if (enemies.isEmpty()) return;

        EntityLivingBase first = marked != null ? marked : struck;
        Map<EntityLiving, EntityLivingBase> orders = new HashMap<>();
        Map<EntityLivingBase, Integer> taken = new HashMap<>();
        List<EntityLiving> free = new ArrayList<>(fighters);
        free.sort(Comparator.comparing(Entity::getUniqueID));
        int even = (fighters.size() + enemies.size() - 1) / enemies.size();
        if (first != null) {
            EntityLivingBase head = first;
            int share = marked != null ? Math.max(even, (fighters.size() + 1) / 2) : even;
            free.sort(Comparator.<EntityLiving>comparingInt(f -> f.getAttackTarget() == head ? 0 : 1)
                    .thenComparingDouble(f -> f.getDistanceSq(head)).thenComparing(Entity::getUniqueID));
            for (EntityLiving fighter : new ArrayList<>(free)) {
                if (taken.getOrDefault(head, 0) >= share) break;
                if (!canFight(fighter, head)) continue;
                give(orders, taken, fighter, head);
                free.remove(fighter);
            }
        }
        List<EntityLivingBase> rest = new ArrayList<>(enemies);
        if (first != null && rest.size() > 1) rest.remove(first);
        int share = (free.size() + rest.size() - 1) / rest.size();
        // Whoever is already busy with one of them stays with it, so that nobody runs to and fro.
        for (EntityLiving fighter : new ArrayList<>(free)) {
            EntityLivingBase now = fighter.getAttackTarget();
            if (now == null || !rest.contains(now) || taken.getOrDefault(now, 0) >= share) continue;
            give(orders, taken, fighter, now);
            free.remove(fighter);
        }
        for (EntityLiving fighter : free) {
            EntityLivingBase best = rest.stream().filter(e -> canFight(fighter, e)).min(Comparator
                    .<EntityLivingBase>comparingInt(e -> taken.getOrDefault(e, 0))
                    .thenComparingDouble(fighter::getDistanceSq).thenComparing(Entity::getUniqueID)).orElse(null);
            if (best != null) give(orders, taken, fighter, best);
        }
        int orderRange = range > RANGE ? range : 0;
        orders.forEach((fighter, enemy) -> {
            ParrotSkills.setOrderRange(fighter, orderRange);
            ServantAi.orderCombat(fighter, ServantType.of(fighter), enemy);
        });
    }

    private static void give(Map<EntityLiving, EntityLivingBase> orders, Map<EntityLivingBase, Integer> taken,
                             EntityLiving fighter, EntityLivingBase enemy) {
        orders.put(fighter, enemy);
        taken.merge(enemy, 1, Integer::sum);
    }

    /** The mark key: an enemy under the crosshair, or nothing to take the mark off. */
    private static void mark(EntityPlayerMP owner, int entityId) {
        if (!owner.isEntityAlive() || owner.isSpectator()) return;
        Entity found = entityId < 0 ? null : owner.world.getEntityByID(entityId);
        EntityLivingBase enemy = found instanceof EntityLivingBase ? (EntityLivingBase) found : null;
        Combat fight = ACTIVE.get(owner);
        if (!valid(owner, enemy, MARK_RANGE) || fight != null && enemy.getUniqueID().equals(fight.mark)) {
            if (fight != null && fight.mark != null) {
                fight.mark = null;
                show(owner, -1);
                owner.sendStatusMessage(new TextComponentTranslation("necrocraft.mark.off"), true);
            }
            return;
        }
        if (Servants.activeCount(owner) == 0) {
            owner.sendStatusMessage(new TextComponentTranslation("necrocraft.mark.nobody"), true);
            return;
        }
        fight = fight(owner);
        fight.mark = enemy.getUniqueID();
        fight.markUntil = owner.world.getTotalWorldTime() + MARK_TICKS;
        show(owner, enemy.getEntityId());
        owner.sendStatusMessage(new TextComponentTranslation("necrocraft.mark.on",
                new TextComponentString(enemy.getName())), true);
        assign(owner, fight);
    }

    private static void show(EntityPlayerMP owner, int entityId) {
        if (owner.connection != null) channel.sendTo(new Show(entityId), owner);
    }

    public static void request(int entityId) { channel.sendToServer(new Ask(entityId)); }

    public static final class Ask implements IMessage {
        private int id;
        public Ask() {}
        private Ask(int id) { this.id = id; }
        @Override public void fromBytes(ByteBuf buffer) { id = buffer.readInt(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeInt(id); }
    }

    public static final class AskHandler implements IMessageHandler<Ask, IMessage> {
        @Override public IMessage onMessage(Ask message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mark(player, message.id));
            return null;
        }
    }

    public static final class Show implements IMessage {
        private int id;
        public Show() {}
        private Show(int id) { this.id = id; }
        @Override public void fromBytes(ByteBuf buffer) { id = buffer.readInt(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeInt(id); }
    }

    public static final class ShowHandler implements IMessageHandler<Show, IMessage> {
        @Override public IMessage onMessage(Show message, MessageContext context) {
            shownMark = message.id;
            return null;
        }
    }
}
