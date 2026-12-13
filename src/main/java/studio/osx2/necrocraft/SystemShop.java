package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** The System shop: coins earned in battle, from gates and quests, and what they buy. The server keeps the purse. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SystemShop {
    public static final int KILL = 2, BOSS = 30, GATE = 60, QUEST = 40, ZONE = 150, WORM = 200;
    private static final String COINS = "Coins";
    private static SimpleNetworkWrapper channel;

    public static final class Ware {
        public final ItemStack stack;
        public final int price, rank;
        /** What the workshop turns into the ware (smelted ingots), or empty for an ordinary purchase. */
        public final ItemStack material;

        private Ware(ItemStack stack, int price, int rank) { this(stack, price, rank, ItemStack.EMPTY); }

        private Ware(ItemStack stack, int price, int rank, ItemStack material) {
            this.stack = stack;
            this.price = price;
            this.rank = rank;
            this.material = material;
        }

        public boolean crafted() { return !material.isEmpty(); }
    }

    private static List<Ware> wares;

    private SystemShop() {}

    /** The same list in the same order on both sides, so that a purchase is only a number. */
    public static synchronized List<Ware> wares() {
        if (wares == null) {
            wares = new ArrayList<>();
            for (Relic relic : Relic.values()) wares.add(new Ware(new ItemStack(relic.item()), relic.price, relic.rank));
            wares.add(new Ware(new ItemStack(ItemVenomDagger.ITEM), 900, 1));
            for (Item item : SpiderQueenLoot.Items.all()) {
                String id = item.getRegistryName().getResourcePath();
                if (id.startsWith("queen") && id.endsWith("blade")) wares.add(new Ware(new ItemStack(item), 900, 2));
            }
            for (int rune = 0; rune < RuneItem.KINDS.length; rune++) wares.add(new Ware(new ItemStack(RuneItem.ITEM, 1, rune), 600, 1));
            for (ItemSuit.Suit suit : ItemSuit.Suit.values())
                for (int i = 0; i < 4; i++) wares.add(new Ware(new ItemStack(suit.piece(i)), suit.price, suit.rank));
            wares.add(new Ware(new ItemStack(Items.GOLDEN_APPLE), 80, 0));
            wares.add(new Ware(new ItemStack(Items.ENDER_PEARL, 4), 60, 0));
            wares.add(new Ware(new ItemStack(Items.EXPERIENCE_BOTTLE, 8), 90, 0));
            // The workshop: the System forges from the player's ingots, for coins, what no crafting table makes: the gear comes
            // enchanted and with the mark of the System. Ordinary crafting stays; this is the better make.
            workshop(Items.GOLD_INGOT, 1, 6, Items.GOLDEN_SWORD, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE,
                    Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);
            workshop(Items.IRON_INGOT, 1, 8, Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE,
                    Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
            workshop(Items.DIAMOND, 2, 20, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE,
                    Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
        }
        return wares;
    }

    /** Ingots in each piece, as in the ordinary recipes: sword, pickaxe, axe, shovel, hoe, helmet, chestplate, leggings, boots. */
    private static final int[] INGOTS = {2, 3, 3, 1, 2, 5, 8, 7, 4};

    private static void workshop(Item ingot, int rank, int feePerIngot, Item... pieces) {
        int tier = ingot == Items.DIAMOND ? 3 : ingot == Items.IRON_INGOT ? 2 : 1;
        for (int i = 0; i < pieces.length; i++)
            wares.add(new Ware(forged(pieces[i], i, tier), INGOTS[i] * feePerIngot, rank, new ItemStack(ingot, INGOTS[i])));
    }

    /** On gear forged by the System: its tier (1 gold, 2 iron, 3 diamond); the tooltip names the mark. */
    public static final String MARK = "NecroCraftSystemMark";

    /**
     * The better make: gold is lucky (Fortune or Looting II, Protection I), iron sharp and hard (II), diamond more so (III)
     * with Unbreaking II. The mark adds what no enchantment gives: blades +5% (iron) or +10% (diamond) to all their damage,
     * armour one more point (iron) or a point and a point of toughness (diamond).
     */
    private static ItemStack forged(Item item, int piece, int tier) {
        ItemStack stack = new ItemStack(item);
        boolean blade = piece == 0 || piece == 2, armour = piece >= 5;
        int level = tier == 1 ? 1 : tier;
        if (tier == 1) {
            if (piece == 0) stack.addEnchantment(net.minecraft.init.Enchantments.LOOTING, 2);
            else if (!armour) stack.addEnchantment(net.minecraft.init.Enchantments.FORTUNE, 2);
            else stack.addEnchantment(net.minecraft.init.Enchantments.PROTECTION, 1);
        } else {
            if (piece == 0) stack.addEnchantment(net.minecraft.init.Enchantments.SHARPNESS, level);
            else if (armour) stack.addEnchantment(net.minecraft.init.Enchantments.PROTECTION, level);
            else stack.addEnchantment(net.minecraft.init.Enchantments.EFFICIENCY, level);
            if (tier == 3) stack.addEnchantment(net.minecraft.init.Enchantments.UNBREAKING, 2);
        }
        if (tier >= 2 && (blade || armour)) {
            net.minecraft.inventory.EntityEquipmentSlot slot = armour ? ((net.minecraft.item.ItemArmor) item).armorType : net.minecraft.inventory.EntityEquipmentSlot.MAINHAND;
            // Any modifier written on a stack replaces the item's own, so those are written first.
            for (java.util.Map.Entry<String, net.minecraft.entity.ai.attributes.AttributeModifier> own : item.getAttributeModifiers(slot, stack).entries())
                stack.addAttributeModifier(own.getKey(), own.getValue(), slot);
            java.util.UUID id = java.util.UUID.nameUUIDFromBytes(("necrocraft-mark-" + item.getRegistryName()).getBytes());
            if (blade) stack.addAttributeModifier(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                    new net.minecraft.entity.ai.attributes.AttributeModifier(id, "System mark", tier == 3 ? .10 : .05, 2), slot);
            else {
                stack.addAttributeModifier(net.minecraft.entity.SharedMonsterAttributes.ARMOR.getName(),
                        new net.minecraft.entity.ai.attributes.AttributeModifier(id, "System mark", 1, 0), slot);
                if (tier == 3) stack.addAttributeModifier(net.minecraft.entity.SharedMonsterAttributes.ARMOR_TOUGHNESS.getName(),
                        new net.minecraft.entity.ai.attributes.AttributeModifier(java.util.UUID.nameUUIDFromBytes(("necrocraft-mark-t-" + item.getRegistryName()).getBytes()), "System mark", 1, 0), slot);
            }
        }
        stack.setTagInfo(MARK, new net.minecraft.nbt.NBTTagInt(tier));
        return stack;
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class MarkTooltip {
        @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
            net.minecraft.nbt.NBTTagCompound tag = event.getItemStack().getTagCompound();
            if (tag == null || !tag.hasKey(MARK)) return;
            event.getToolTip().add(1, "§b" + net.minecraft.client.resources.I18n.format("necrocraft.shop.mark." + tag.getInteger(MARK)));
        }
    }

    private static int count(EntityPlayerMP player, ItemStack material) {
        int have = 0;
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == material.getItem()) have += stack.getCount();
        return have;
    }

    private static void take(EntityPlayerMP player, ItemStack material) {
        int left = material.getCount();
        for (ItemStack stack : player.inventory.mainInventory) {
            if (left <= 0) break;
            if (stack.getItem() != material.getItem()) continue;
            int used = Math.min(left, stack.getCount());
            stack.shrink(used);
            left -= used;
        }
    }

    public static int coins(BestiaryProgress progress) { return progress.system.getInteger(COINS); }

    static void earn(EntityPlayerMP player, int amount) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || amount <= 0) return;
        progress.system.setInteger(COINS, Math.min(1_000_000, coins(progress) + amount));
        if (amount >= 20) player.sendStatusMessage(new TextComponentTranslation("necrocraft.shop.earned", amount), true);
    }

    /** True when the purchase went through. */
    static boolean buy(EntityPlayerMP player, int index) {
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || index < 0 || index >= wares().size() || !player.isEntityAlive() || player.isSpectator()) return false;
        Ware ware = wares().get(index);
        if (coins(progress) < ware.price) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.shop.poor", ware.price - coins(progress)), true);
            return false;
        }
        if (ware.crafted()) {
            if (SystemQuests.rank(progress.system) < ware.rank) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.shop.low_rank", new TextComponentTranslation("necrocraft.system.rank." + ware.rank)), true);
                return false;
            }
            if (count(player, ware.material) < ware.material.getCount()) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.shop.no_material", ware.material.getCount(), ware.material.getDisplayName()), true);
                return false;
            }
            take(player, ware.material);
        }
        progress.system.setInteger(COINS, coins(progress) - ware.price);
        ItemStack bought = ware.stack.copy();
        if (!player.inventory.addItemStackToInventory(bought) || !bought.isEmpty()) player.dropItem(bought, false);
        // Daggers are sold as a pair.
        if (ware.stack.getItem() == ItemVenomDagger.ITEM) {
            ItemStack second = ware.stack.copy();
            if (!player.inventory.addItemStackToInventory(second) || !second.isEmpty()) player.dropItem(second, false);
        }
        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1F, .7F);
        player.inventoryContainer.detectAndSendChanges();
        return true;
    }

    @SubscribeEvent
    public static void kill(LivingDeathEvent event) {
        Entity victim = event.getEntity();
        if (victim.world.isRemote || !(victim instanceof IMob)) return;
        Entity source = event.getSource().getTrueSource();
        Entity owner = source;
        // A kill by a servant pays its master.
        if (source != null && !(source instanceof EntityPlayerMP) && Servants.ownerOf(source) != null && victim.getServer() != null)
            owner = victim.getServer().getPlayerList().getPlayerByUUID(Servants.ownerOf(source));
        if (owner instanceof EntityPlayerMP)
            earn((EntityPlayerMP) owner, victim.getEntityData().hasKey("NecroCraftGateBoss") ? BOSS : KILL);
    }

    // ------------------------------------------------------------------------------------------------ the wire

    public static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_shop");
        channel.registerMessage(Ask.Handler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
    }

    /** Client: ask for the purse; with a ware's number, buy it first. */
    public static void ask(int ware) { channel.sendToServer(new Ask(ware)); }

    public static final class Ask implements IMessage {
        private int ware;

        public Ask() {}

        private Ask(int ware) { this.ware = ware; }

        @Override public void fromBytes(ByteBuf buffer) { ware = buffer.readInt(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeInt(ware); }

        public static final class Handler implements IMessageHandler<Ask, IMessage> {
            @Override public IMessage onMessage(Ask message, MessageContext context) {
                EntityPlayerMP player = context.getServerHandler().player;
                player.getServerWorld().addScheduledTask(() -> {
                    if (message.ware >= 0) buy(player, message.ware);
                    BestiaryProgress progress = BestiaryProgress.get(player);
                    if (progress != null) channel.sendTo(new State(coins(progress), SystemQuests.rank(progress.system)), player);
                });
                return null;
            }
        }
    }

    public static final class State implements IMessage {
        public int coins, rank;

        public State() {}

        private State(int coins, int rank) {
            this.coins = coins;
            this.rank = rank;
        }

        @Override public void fromBytes(ByteBuf buffer) {
            coins = buffer.readInt();
            rank = buffer.readInt();
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeInt(coins);
            buffer.writeInt(rank);
        }
    }

    /** What the client last heard; read by the shop window. */
    public static volatile int shownCoins, shownRank;
    /** Grows with every answer from the server, so the window knows its purchase was heard. */
    public static volatile int replies;

    public static final class StateHandler implements IMessageHandler<State, IMessage> {
        @Override public IMessage onMessage(State message, MessageContext context) {
            shownCoins = message.coins;
            shownRank = message.rank;
            replies++;
            return null;
        }
    }
}
