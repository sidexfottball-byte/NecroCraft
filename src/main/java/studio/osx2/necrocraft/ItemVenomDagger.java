package studio.osx2.necrocraft;

import com.google.common.collect.Multimap;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Twin venom daggers. With one in each hand the left button strikes with the right dagger and the right button with
 * the left one; blows that follow each other quickly build a chain whose fifth is a crossing cut. With anything else
 * in a hand, the right button does what it always did.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ItemVenomDagger extends ItemSword {
    /** The movements: the main hand's two, the off hand's two, and the finisher with both. */
    public static final int CUT = 1, OFF_CUT = 2, BACKHAND = 3, OFF_BACKHAND = 4, CROSS = 5;
    public static final ItemVenomDagger ITEM = new ItemVenomDagger();
    private static final int OFF_REST = 7, CHAIN_WINDOW = 30, FINISHER = 5;
    private static final Map<EntityPlayer, Chain> CHAINS = new WeakHashMap<>();
    private static SimpleNetworkWrapper channel;

    private static final class Chain {
        long last = -100, offLast = -100;
        int hits, main, off;
    }

    private ItemVenomDagger() {
        // ItemSword adds 3 to the material and the hand adds 1 more: 7 in all.
        super(EnumHelper.addToolMaterial("NECRO_VENOM", 3, 1800, 8F, 3F, 15));
        setRegistryName(NecroCraft.ID, "venom_dagger");
        setUnlocalizedName(NecroCraft.ID + ".venom_dagger");
        setCreativeTab(CreativeTabs.COMBAT);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) { event.getRegistry().register(ITEM); }

    public static boolean dual(EntityLivingBase holder) {
        return holder.getHeldItemMainhand().getItem() == ITEM && holder.getHeldItemOffhand().getItem() == ITEM;
    }

    /** Daggers are quicker than swords. */
    @Override public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
        Multimap<String, AttributeModifier> modifiers = super.getItemAttributeModifiers(slot);
        String speed = SharedMonsterAttributes.ATTACK_SPEED.getName();
        if (slot == EntityEquipmentSlot.MAINHAND) {
            modifiers.removeAll(speed);
            modifiers.put(speed, new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -1.4, 0));
        }
        return modifiers;
    }

    /**
     * Reached only after the game has had its say: chests, levers and traders still answer the right button first.
     * FAIL keeps the main dagger from dipping as a used item does.
     */
    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!dual(player)) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (hand == EnumHand.MAIN_HAND && !world.isRemote) offStrike(player);
        return new ActionResult<>(EnumActionResult.FAIL, stack);
    }

    private static Chain chain(EntityPlayer player) {
        Chain chain = CHAINS.computeIfAbsent(player, key -> new Chain());
        long now = player.world.getTotalWorldTime();
        if (now - chain.last > CHAIN_WINDOW || now < chain.last) chain.hits = 0;
        return chain;
    }

    // ------------------------------------------------------------------------------------------------ the blows

    private static EntityLivingBase aimed(EntityPlayer player, double reach) {
        Vec3d eyes = player.getPositionEyes(1), end = eyes.add(player.getLookVec().scale(reach));
        EntityLivingBase best = null;
        double nearest = Double.MAX_VALUE;
        for (EntityLivingBase each : player.world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(eyes.x, eyes.y, eyes.z, end.x, end.y, end.z).grow(1))) {
            if (each == player || !each.isEntityAlive() || !each.canBeCollidedWith() || player.getUniqueID().equals(Servants.ownerOf(each))) continue;
            AxisAlignedBB box = each.getEntityBoundingBox().grow(.3);
            RayTraceResult hit = box.calculateIntercept(eyes, end);
            double far = box.contains(eyes) ? 0 : hit == null ? -1 : eyes.squareDistanceTo(hit.hitVec);
            if (far >= 0 && far < nearest && player.canEntityBeSeen(each)) {
                best = each;
                nearest = far;
            }
        }
        return best;
    }

    private static float damage(EntityPlayer player, ItemStack blade, EntityLivingBase target) {
        return (float) player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()
                + EnchantmentHelper.getModifierForCreature(blade, target.getCreatureAttribute());
    }

    private static boolean wound(EntityPlayer player, EntityLivingBase target, float amount) {
        // The other hand's blow must not be swallowed by the pause after this one, nor this one by the last.
        target.hurtResistantTime = 0;
        boolean hurt = target.attackEntityFrom(DamageSource.causePlayerDamage(player), amount);
        if (hurt) target.hurtResistantTime = 0;
        return hurt;
    }

    private static void offStrike(EntityPlayer player) {
        Chain chain = chain(player);
        long now = player.world.getTotalWorldTime();
        if (now >= chain.offLast && now - chain.offLast < OFF_REST) return;
        chain.offLast = now;
        ItemStack blade = player.getHeldItemOffhand();
        EntityLivingBase target = aimed(player, 3.5);
        int move = chain.off++ % 2 == 0 ? OFF_CUT : OFF_BACKHAND;
        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, .6F, 1.5F);
        if (target != null && wound(player, target, damage(player, blade, target))) {
            target.knockBack(player, .2F, player.posX - target.posX, player.posZ - target.posZ);
            blade.damageItem(1, player);
            player.addExhaustion(.1F);
            if (landed(player, chain, target)) return;
        }
        show(player, move);
    }

    /** A blow of the main hand, the ordinary attack: the game has already dealt its damage. */
    @Override public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        super.hitEntity(stack, target, attacker);
        if (attacker instanceof EntityPlayer && !attacker.world.isRemote && dual(attacker)) {
            EntityPlayer player = (EntityPlayer) attacker;
            Chain chain = chain(player);
            int move = chain.main++ % 2 == 0 ? CUT : BACKHAND;
            if (!landed(player, chain, target)) show(player, move);
        }
        return true;
    }

    /** Counts the blow; true when it was the one that sets off the crossing cut. */
    private static boolean landed(EntityPlayer player, Chain chain, EntityLivingBase target) {
        chain.last = player.world.getTotalWorldTime();
        chain.hits++;
        if (chain.hits % 2 == 0) target.addPotionEffect(new PotionEffect(MobEffects.POISON, 60, 0));
        WorldServer world = (WorldServer) player.world;
        world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, target.posX, target.posY + target.height * .6, target.posZ, 6, .25, .25, .25, 0D);
        if (chain.hits < FINISHER) return false;
        chain.hits = 0;
        cross(player);
        return true;
    }

    /** Both blades at once: everything close in front of the player. */
    private static void cross(EntityPlayer player) {
        Vec3d ahead = Vec3d.fromPitchYaw(0, player.rotationYaw);
        for (EntityLivingBase each : player.world.getEntitiesWithinAABB(EntityLivingBase.class, player.getEntityBoundingBox().grow(3.2, 1, 3.2))) {
            Vec3d to = new Vec3d(each.posX - player.posX, 0, each.posZ - player.posZ);
            if (each == player || !each.isEntityAlive() || player.getUniqueID().equals(Servants.ownerOf(each))
                    || each instanceof EntityPlayer || to.lengthVector() > 3.8 || to.normalize().dotProduct(ahead) < .2
                    || !player.canEntityBeSeen(each)) continue;
            if (!wound(player, each, damage(player, player.getHeldItemMainhand(), each) * 1.4F)) continue;
            each.addPotionEffect(new PotionEffect(MobEffects.POISON, 100, 1));
            each.knockBack(player, .7F, -to.x, -to.z);
        }
        WorldServer world = (WorldServer) player.world;
        for (int i = -6; i <= 6; i++) {
            double x = player.posX + ahead.x * 1.8 - ahead.z * i * .2, z = player.posZ + ahead.z * 1.8 + ahead.x * i * .2;
            world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, x, player.posY + 1.1 + i * .13, z, 2, .03, .03, .03, 0D);
            world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, x, player.posY + 1.1 - i * .13, z, 2, .03, .03, .03, 0D);
        }
        world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, player.posX + ahead.x * 1.8, player.posY + 1.1, player.posZ + ahead.z * 1.8, 1, 0, 0, 0, 0D);
        player.world.playSound(null, player.getPosition(), NecroSounds.SLASH, SoundCategory.PLAYERS, 1F, .8F);
        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1F, .8F);
        show(player, CROSS);
    }

    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GREEN + I18n.format("necrocraft.dagger.pair"));
        tooltip.add(TextFormatting.GRAY + I18n.format("necrocraft.dagger.chain"));
    }

    // ------------------------------------------------------------------------------------------------ the wire

    static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_dagger");
        channel.registerMessage(MoveHandler.class, Move.class, 0, Side.CLIENT);
    }

    private static void show(EntityPlayer player, int move) {
        if (player instanceof EntityPlayerMP)
            channel.sendToAllAround(new Move(player.getEntityId(), move),
                    new NetworkRegistry.TargetPoint(player.dimension, player.posX, player.posY, player.posZ, 64));
    }

    public static final class Move implements IMessage {
        private int entity, move;

        public Move() {}

        private Move(int entity, int move) {
            this.entity = entity;
            this.move = move;
        }

        @Override public void fromBytes(ByteBuf buffer) {
            entity = buffer.readInt();
            move = buffer.readByte();
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeInt(entity);
            buffer.writeByte(move);
        }
    }

    /** What the client has been told: for every player the movement and when it was heard of (system time). */
    public static final Map<Integer, long[]> MOVES = new java.util.concurrent.ConcurrentHashMap<>();

    public static final class MoveHandler implements IMessageHandler<Move, IMessage> {
        @Override public IMessage onMessage(Move message, MessageContext context) {
            MOVES.put(message.entity, new long[]{message.move, System.currentTimeMillis()});
            return null;
        }
    }
}
