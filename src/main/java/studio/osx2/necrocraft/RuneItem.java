package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Runes: stones with a power of their own. A player wears up to four, one of each kind, in slots beside the
 * inventory. The server keeps them with the System's records, so they stay through death.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RuneItem extends Item {
    public static final int SLOTS = 4;
    public static final String[] KINDS = {"might", "life", "wind", "guard", "blood", "mana"};
    public static final int[] COLORS = {0xff9a3c, 0x55e07a, 0x7fe8ff, 0xffd84a, 0xff4a55, 0x5b7bff};
    public static final RuneItem ITEM = new RuneItem();
    private static final String RUNES = "Runes";
    private static final int MIGHT = 0, LIFE = 1, WIND = 2, GUARD = 3, BLOOD = 4, MANA = 5;
    private static SimpleNetworkWrapper channel;

    private RuneItem() {
        setRegistryName(NecroCraft.ID, "rune");
        setUnlocalizedName(NecroCraft.ID + ".rune");
        setCreativeTab(CreativeTabs.COMBAT);
        setHasSubtypes(true);
        setMaxStackSize(1);
    }

    public static int kind(ItemStack stack) {
        return stack.getItem() == ITEM ? Math.floorMod(stack.getMetadata(), KINDS.length) : -1;
    }

    @Override public String getUnlocalizedName(ItemStack stack) {
        return "item." + NecroCraft.ID + ".rune_" + KINDS[Math.floorMod(stack.getMetadata(), KINDS.length)];
    }

    @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) for (int i = 0; i < KINDS.length; i++) items.add(new ItemStack(this, 1, i));
    }

    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format("necrocraft.rune." + KINDS[kind(stack)]));
        tooltip.add(TextFormatting.GRAY + I18n.format("necrocraft.rune.how"));
    }

    /** A right click sets the rune into the first free slot: the only way in creative, a quick one elsewhere. */
    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(player instanceof EntityPlayerMP)) return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return new ActionResult<>(EnumActionResult.FAIL, stack);
        int[] worn = worn(progress);
        int kind = kind(stack), free = -1;
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (worn[i] == kind) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.same"), true);
                return new ActionResult<>(EnumActionResult.FAIL, stack);
            }
            if (worn[i] < 0) free = i;
        }
        if (free < 0) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.full"), true);
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        worn[free] = kind;
        stack.shrink(1);
        keep((EntityPlayerMP) player, progress, worn);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    // ------------------------------------------------------------------------------------------------ what is worn

    /** The kind in every slot, -1 for an empty one. */
    static int[] worn(BestiaryProgress progress) {
        int[] saved = progress.system.getIntArray(RUNES), worn = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) worn[i] = i < saved.length && saved[i] > 0 && saved[i] <= KINDS.length ? saved[i] - 1 : -1;
        return worn;
    }

    private static void keep(EntityPlayerMP player, BestiaryProgress progress, int[] worn) {
        int[] saved = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) saved[i] = worn[i] + 1;
        progress.system.setIntArray(RUNES, saved);
        apply(player, worn);
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        player.world.playSound(null, player.getPosition(), NecroSounds.RUNE, SoundCategory.PLAYERS, 1F, 1F);
        send(player, worn);
    }

    /** A rune of a random kind, into the hands of whoever closed a gate: surer the higher its rank. */
    static void drop(EntityPlayerMP player, int rank) {
        if (rank < GateRules.COUNT - 1 && player.world.rand.nextInt(100) >= 15 * (rank + 1)) return;
        ItemStack rune = new ItemStack(ITEM, 1, player.world.rand.nextInt(KINDS.length));
        PenaltySystem.announce(player, "necrocraft.rune.found", new TextComponentTranslation(ITEM.getUnlocalizedName(rune) + ".name"));
        if (!player.inventory.addItemStackToInventory(rune) || !rune.isEmpty()) player.dropItem(rune, false);
        player.inventoryContainer.detectAndSendChanges();
    }

    // ------------------------------------------------------------------------------------------------ the powers

    private static void apply(EntityPlayer player, int[] worn) {
        boolean[] has = new boolean[KINDS.length];
        for (int kind : worn) if (kind >= 0) has[kind] = true;
        modify(player, SharedMonsterAttributes.ATTACK_DAMAGE, "7d0c4a10-0001-4f5a-9a2e-6b1d0f3a9c11", has[MIGHT] ? 4 : 0, 0);
        modify(player, SharedMonsterAttributes.MAX_HEALTH, "7d0c4a10-0002-4f5a-9a2e-6b1d0f3a9c11", has[LIFE] ? 10 : 0, 0);
        modify(player, SharedMonsterAttributes.MOVEMENT_SPEED, "7d0c4a10-0003-4f5a-9a2e-6b1d0f3a9c11", has[WIND] ? .2 : 0, 2);
        modify(player, SharedMonsterAttributes.ARMOR, "7d0c4a10-0004-4f5a-9a2e-6b1d0f3a9c11", has[GUARD] ? 6 : 0, 0);
        modify(player, SharedMonsterAttributes.ARMOR_TOUGHNESS, "7d0c4a10-0005-4f5a-9a2e-6b1d0f3a9c11", has[GUARD] ? 2 : 0, 0);
    }

    private static void modify(EntityPlayer player, IAttribute attribute, String id, double amount, int operation) {
        IAttributeInstance instance = player.getEntityAttribute(attribute);
        UUID uuid = UUID.fromString(id);
        AttributeModifier old = instance.getModifier(uuid);
        if (old != null && old.getAmount() == amount) return;
        if (old != null) instance.removeModifier(uuid);
        if (amount != 0) instance.applyModifier(new AttributeModifier(uuid, "NecroCraft rune", amount, operation).setSaved(false));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 20 != 0) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        int[] worn = worn(progress);
        apply(player, worn);
        for (int kind : worn)
            if (kind == MANA && progress.mana() < progress.maxMana()) {
                progress.changeMana(2);
                BestiaryProgressNetwork.sendProgress(player);
            }
    }

    /** The rune of blood gives back a part of every wound its wearer deals. */
    @SubscribeEvent
    public static void drink(LivingDamageEvent event) {
        if (!(event.getSource().getTrueSource() instanceof EntityPlayerMP) || event.getSource().getTrueSource() == event.getEntity()) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getSource().getTrueSource();
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !player.isEntityAlive()) return;
        for (int kind : worn(progress)) if (kind == BLOOD) player.heal(Math.min(4F, event.getAmount() * .15F));
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) { event.getRegistry().register(ITEM); }

    // ------------------------------------------------------------------------------------------------ the wire

    static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_rune");
        channel.registerMessage(Ask.Handler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
    }

    /** Client: a click on a slot of the panel; -1 only asks what is worn. */
    public static void ask(int slot) { channel.sendToServer(new Ask(slot)); }

    private static void send(EntityPlayerMP player, int[] worn) {
        if (player.connection != null) channel.sendTo(new State(worn), player);
    }

    /** Puts the rune on the cursor into the slot and takes what was there; with nothing on the cursor, only takes. */
    private static void click(EntityPlayerMP player, int slot) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null) return;
        int[] worn = worn(progress);
        if (slot < 0 || slot >= SLOTS || !player.isEntityAlive() || player.isSpectator() || player.openContainer != player.inventoryContainer) {
            send(player, worn);
            return;
        }
        ItemStack cursor = player.inventory.getItemStack();
        int kind = kind(cursor);
        if (!cursor.isEmpty() && kind < 0) return;
        for (int i = 0; i < SLOTS; i++)
            if (i != slot && kind >= 0 && worn[i] == kind) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.same"), true);
                return;
            }
        if (kind < 0 && worn[slot] < 0) return;
        player.inventory.setItemStack(worn[slot] < 0 ? ItemStack.EMPTY : new ItemStack(ITEM, 1, worn[slot]));
        player.updateHeldItem();
        worn[slot] = kind;
        keep(player, progress, worn);
    }

    public static final class Ask implements IMessage {
        private int slot;

        public Ask() {}

        private Ask(int slot) { this.slot = slot; }

        @Override public void fromBytes(ByteBuf buffer) { slot = buffer.readByte(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }

        public static final class Handler implements IMessageHandler<Ask, IMessage> {
            @Override public IMessage onMessage(Ask message, MessageContext context) {
                EntityPlayerMP player = context.getServerHandler().player;
                player.getServerWorld().addScheduledTask(() -> click(player, message.slot));
                return null;
            }
        }
    }

    public static final class State implements IMessage {
        private final int[] worn = {-1, -1, -1, -1};

        public State() {}

        private State(int[] worn) { System.arraycopy(worn, 0, this.worn, 0, SLOTS); }

        @Override public void fromBytes(ByteBuf buffer) { for (int i = 0; i < SLOTS; i++) worn[i] = buffer.readByte(); }
        @Override public void toBytes(ByteBuf buffer) { for (int kind : worn) buffer.writeByte(kind); }
    }

    /** What the client last heard; read by the panel beside the inventory. */
    public static volatile int[] shown = {-1, -1, -1, -1};

    public static final class StateHandler implements IMessageHandler<State, IMessage> {
        @Override public IMessage onMessage(State message, MessageContext context) {
            shown = message.worn.clone();
            return null;
        }
    }
}
