package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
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
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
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
    public static final String[] KINDS = {"might", "life", "wind", "guard", "blood", "mana",
            "thunder", "frost", "flame", "thorns", "leap", "night", "phoenix", "greed", "recovery", "shadow"};
    public static final int[] COLORS = {0xff9a3c, 0x55e07a, 0x7fe8ff, 0xffd84a, 0xff4a55, 0x5b7bff,
            0xb98bff, 0xbfe9ff, 0xff6a1f, 0x7ed23c, 0xe8e8f0, 0x6a5cff, 0xffa51e, 0x2fd67a, 0x54fabc, 0xc481ff};
    public static final RuneItem ITEM = new RuneItem();
    private static final String RUNES = "Runes";
    private static final int MIGHT = 0, LIFE = 1, WIND = 2, GUARD = 3, BLOOD = 4, MANA = 5,
            THUNDER = 6, FROST = 7, FLAME = 8, THORNS = 9, LEAP = 10, NIGHT = 11, PHOENIX = 12, GREED = 13, RECOVERY = 14, SHADOW = 15;
    private static final String BLOWS = "NecroCraftRuneBlows", LEGACY_RETURNS = "RuneLegacyReturns";
    private static SimpleNetworkWrapper channel;

    private RuneItem() {
        setRegistryName(NecroCraft.ID, "rune");
        setUnlocalizedName(NecroCraft.ID + ".rune");
        setCreativeTab(CreativeTabs.COMBAT);
        setHasSubtypes(true);
        setMaxStackSize(1);
    }

    /** A rune can take any enchantment at the enchanting table (it has no durability, so they only mark it for now). */
    @Override public boolean isEnchantable(ItemStack stack) { return active(kind(stack)) && stack.getCount() == 1 && !stack.isItemEnchanted(); }

    @Override public int getItemEnchantability() { return 15; }

    @Override public boolean canApplyAtEnchantingTable(ItemStack stack, net.minecraft.enchantment.Enchantment enchantment) {
        return active(kind(stack));
    }

    public static boolean active(int kind) {
        return kind == BLOOD || (kind >= THUNDER && kind <= THORNS) || (kind >= GREED && kind <= SHADOW);
    }

    /** These two known items deliberately remain readable and movable, but no longer have powers/sources. */
    public static boolean decommissioned(int kind) {
        return kind == MANA || kind == PHOENIX;
    }

    public static int kind(ItemStack stack) {
        return stack.getItem() == ITEM && stack.getMetadata() >= 0 && stack.getMetadata() < KINDS.length ? stack.getMetadata() : -1;
    }

    @Override public String getUnlocalizedName(ItemStack stack) {
        return "item." + NecroCraft.ID + ".rune_" + (kind(stack)<0?"retired":KINDS[kind(stack)]);
    }

    @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) for (int i = 0; i < KINDS.length; i++) if (active(i)) items.add(new ItemStack(this, 1, i));
    }

    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        if (!active(kind(stack))) {
            tooltip.add(TextFormatting.GRAY + I18n.format(decommissioned(kind(stack))
                    ? "necrocraft.rune.legacy" : "necrocraft.rune.retired"));
            return;
        }
        tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format("necrocraft.rune." + KINDS[kind(stack)]));
        if(FrostSocketStorage.installed(stack))tooltip.add(TextFormatting.AQUA + I18n.format("necrocraft.frost_socket.installed"));
        if(ThornsSocketStorage.installed(stack))tooltip.add(TextFormatting.AQUA + I18n.format("necrocraft.thorns_socket.installed"));
        if(RuneInserts.installed(stack))tooltip.add(TextFormatting.AQUA + I18n.format("necrocraft.rune_insert.installed",
                I18n.format("necrocraft.rune_insert."+RuneInserts.NAMES[RuneInserts.index(kind(stack))]+".name")));
        tooltip.add(TextFormatting.GRAY + I18n.format("necrocraft.rune.how"));
    }

    /** A right click sets the rune into the first free slot: the only way in creative, a quick one elsewhere. */
    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!active(kind(stack)) || kind(stack)==FROST && !FrostSocketStorage.isFrost(stack) || kind(stack)==THORNS && !ThornsSocketStorage.isThorns(stack)) return new ActionResult<>(EnumActionResult.FAIL, stack);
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
        FrostSocketStorage.remember(progress,free,stack);
        ThornsSocketStorage.remember(progress,free,stack);
        RuneInserts.remember(progress,free,stack);
        stack.shrink(1);
        keep((EntityPlayerMP) player, progress, worn);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    // ------------------------------------------------------------------------------------------------ what is worn

    /** The kind in every slot, -1 for an empty one. */
    static int[] worn(BestiaryProgress progress) {
        int[] saved = progress.system.getIntArray(RUNES), worn = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) worn[i] = i < saved.length && saved[i] > 0 && saved[i] <= KINDS.length && active(saved[i] - 1) ? saved[i] - 1 : -1;
        return worn;
    }

    private static void keep(EntityPlayerMP player, BestiaryProgress progress, int[] worn) {
        // An action can beat the scheduled migration on login. Queue the raw legacy slots first.
        // Do not fill physical inventory here: Forge may still replace the hand with the action result.
        int[] pending = legacyReturns(progress);
        if (enqueueLegacy(progress.system.getIntArray(RUNES),pending)) {
            saveLegacyReturns(progress,pending);
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.legacy_unworn"),true);
        }
        int[] saved = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) saved[i] = worn[i] + 1;
        progress.system.setIntArray(RUNES, saved);
        apply(player, worn);
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        player.world.playSound(null, player.getPosition(), NecroSounds.RUNE, SoundCategory.PLAYERS, 1F, 1F);
        send(player, worn);
    }

    // ------------------------------------------------------------------------------------------------ the powers

    private static void apply(EntityPlayer player, int[] worn) {
        // Retired metadata stays readable and removable. Clear any old attribute modifiers.
        modify(player, SharedMonsterAttributes.ATTACK_DAMAGE, "7d0c4a10-0001-4f5a-9a2e-6b1d0f3a9c11", 0, 0);
        modify(player, SharedMonsterAttributes.MAX_HEALTH, "7d0c4a10-0002-4f5a-9a2e-6b1d0f3a9c11", 0, 0);
        modify(player, SharedMonsterAttributes.MOVEMENT_SPEED, "7d0c4a10-0003-4f5a-9a2e-6b1d0f3a9c11", 0, 2);
        modify(player, SharedMonsterAttributes.ARMOR, "7d0c4a10-0004-4f5a-9a2e-6b1d0f3a9c11", 0, 0);
        modify(player, SharedMonsterAttributes.ARMOR_TOUGHNESS, "7d0c4a10-0005-4f5a-9a2e-6b1d0f3a9c11", 0, 0);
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
        purge(player, progress);
        int[] worn = worn(progress);
        apply(player, worn);
        if (has(worn, RECOVERY) && RuneRules.recover(player.getHealth(), player.getMaxHealth(), RuneInserts.isWorn(progress, RECOVERY)))
            RestorationCircle.castRune(player);
    }

    private static int[] legacyReturns(BestiaryProgress progress) {
        int[] saved = progress.system.getIntArray(LEGACY_RETURNS), pending = new int[2];
        for (int i = 0; i < pending.length && i < saved.length; i++)
            pending[i] = Math.max(0,saved[i]);
        return pending;
    }

    private static boolean enqueueLegacy(int[] raw,int[] pending) {
        boolean any=false;
        for (int i = 0; i < raw.length; i++) {
            if (raw[i] <= 0 || !decommissioned(raw[i]-1)) continue;
            int index=raw[i]-1==MANA?0:1;
            if (i<SLOTS && pending[index]<Integer.MAX_VALUE) pending[index]++;
            raw[i]=0;
            any=true;
        }
        return any;
    }

    private static void saveLegacyReturns(BestiaryProgress progress,int[] pending) {
        if (pending[0]>0 || pending[1]>0) progress.system.setIntArray(LEGACY_RETURNS,pending);
        else if (progress.system.hasKey(LEGACY_RETURNS)) progress.system.removeTag(LEGACY_RETURNS);
    }

    /**
     * Preserve Mana/Phoenix as inert items. Pending returns and inventory share the same player save.
     * Unlike the previously purged types, clearing a slot never destroys one of these items.
     */
    private static void purge(EntityPlayerMP player, BestiaryProgress progress) {
        int[] raw = progress.system.getIntArray(RUNES), pending = legacyReturns(progress);
        boolean newLegacy=enqueueLegacy(raw,pending);
        boolean slotsChanged = newLegacy, cleanOther = false, returned = false;
        for (int i = 0; i < raw.length; i++) {
            if (raw[i] <= 0 || active(raw[i]-1)) continue;
            cleanOther=true;
            raw[i]=0;
            slotsChanged=true;
        }
        if (slotsChanged) {
            progress.system.setIntArray(RUNES,raw);
            send(player,worn(progress));
        }
        for (int i = 0; i < pending.length; i++) {
            while (pending[i] > 0) {
                int free = player.inventory.getFirstEmptyStack();
                if (free < 0) break;
                player.inventory.mainInventory.set(free,new ItemStack(ITEM,1,i == 0 ? MANA : PHOENIX));
                pending[i]--;
                returned=true;
            }
        }
        saveLegacyReturns(progress,pending);
        java.util.List<NonNullList<ItemStack>> bags = java.util.Arrays.asList(player.inventory.mainInventory, player.inventory.offHandInventory);
        for (NonNullList<ItemStack> bag : bags) {
            for (int i = 0; i < bag.size(); i++) {
                ItemStack stack=bag.get(i);
                int kind=kind(stack);
                if (stack.getItem()==ITEM && !active(kind) && !decommissioned(kind)) {
                    bag.set(i,ItemStack.EMPTY);
                    cleanOther=true;
                }
            }
        }
        if (returned || cleanOther) {
            player.inventory.markDirty();
            if (player.openContainer != null) player.openContainer.detectAndSendChanges();
        }
        if (newLegacy) player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.legacy_unworn"),true);
        else if (cleanOther) player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.purged"),true);
    }

    private static boolean has(int[] worn, int kind) {
        for (int one : worn) if (one == kind) return true;
        return false;
    }

    private static int[] worn(Object who) {
        if (!(who instanceof EntityPlayerMP)) return new int[0];
        BestiaryProgress progress = BestiaryProgress.get((EntityPlayerMP) who);
        return progress == null ? new int[0] : worn(progress);
    }

    private static void sparks(EntityLivingBase at, PersonalSkill motif) {
        if (at.world instanceof WorldServer)
            BestiaryProgressNetwork.rune((WorldServer)at.world, motif, at.getPositionVector().addVector(0,.1,0),
                    -1, 16, Math.min(1.6F,.55F+at.width*.5F), 0);
    }

    /** The existing fourth-hit Thunder bonus. */
    @SubscribeEvent
    public static void blows(LivingHurtEvent event) {
        EntityLivingBase hurt=event.getEntityLiving();
        Entity from=event.getSource().getTrueSource();
        if (hurt.world.isRemote || from==null || from==hurt || RuneCombatEffects.ownDamage(event.getSource())) return;
        if (from==event.getSource().getImmediateSource() && has(worn((Object) from),THUNDER)) {
            int every=from instanceof EntityPlayerMP && RuneInserts.isWorn(BestiaryProgress.get((EntityPlayerMP)from),THUNDER) ? 3 : 4;
            int blows=from.getEntityData().getInteger(BLOWS)+1;
            from.getEntityData().setInteger(BLOWS,blows%every);
            if (blows>=every) {
                // The hit gets its bonus; the strike itself (pillar, chain or bolts) is the rune's own, no vanilla lightning.
                boolean plated = from instanceof EntityPlayerMP && RuneInserts.isWorn(BestiaryProgress.get((EntityPlayerMP)from),THUNDER);
                event.setAmount(event.getAmount()+(plated?8:7));
                if (from instanceof EntityPlayerMP && hurt.world instanceof WorldServer) RuneThunder.strike((EntityPlayerMP)from,hurt,plated);
                sparks(hurt,PersonalSkill.EXCHANGE);
            }
        }
    }

    // Keep Shadow's pre-death escape timing and transport unchanged.
    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public static void escape(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayerMP) || event.isCanceled()
                || event.getSource().canHarmInCreative()) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
        if (!RuneRules.danger(player.getHealth(),event.getAmount()) || player.isSpectator()
                || !player.isEntityAlive() || player.isRiding() || player.connection == null) return;
        BestiaryProgress progress = BestiaryProgress.get(player);
        if (progress == null || !has(worn(progress), SHADOW)) return;
        WorldServer w = player.getServerWorld();
        long now = w.getMinecraftServer().getWorld(0).getTotalWorldTime();
        if (!RuneRules.ready(now,progress.system.getLong("RuneEscapeReady"))
                || !QueenGrapple.available(player) || QueenVariantCombat.teleportLocked(player)) return;
        net.minecraft.entity.EntityLiving best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (net.minecraft.entity.EntityLiving pet : Servants.servantsOf(player)) {
            if (pet.world != w || pet.isRiding() || pet.isBeingRidden() || !pet.isEntityAlive()
                    || w.getEntityByID(pet.getEntityId()) != pet || !PetOrders.anchored(pet)
                    || !player.getUniqueID().equals(Servants.ownerOf(pet))
                    || !PersonalSkills.safe(w,player,pet,pet.getPositionVector())) continue;
            double distance = player.getDistanceSq(pet);
            if (distance < nearest || distance == nearest && best != null && pet.getUniqueID().compareTo(best.getUniqueID()) < 0) {
                best = pet;
                nearest = distance;
            }
        }
        if (best == null) return;
        event.setCanceled(true);
        progress.system.setLong("RuneEscapeReady",now+(RuneInserts.isWorn(progress,SHADOW)?RuneRules.SHADOW_CD_INSERT:RuneRules.SHADOW_CD));
        sparks(player, PersonalSkill.STEP);
        boolean plated = RuneInserts.isWorn(progress,SHADOW);
        RuneCombatFx.shape(w,RuneShapes.SHADOW,plated,player.getEntityId(),new Vec3d(player.posX,player.posY,player.posZ),Vec3d.ZERO,0);
        RuneCombatFx.shape(w,RuneShapes.SHADOW,plated,best.getEntityId(),new Vec3d(best.posX,best.posY,best.posZ),Vec3d.ZERO,0);
        player.connection.setPlayerLocation(best.posX,best.posY,best.posZ,player.rotationYaw,player.rotationPitch);
        player.fallDistance=0;
        player.motionX=player.motionY=player.motionZ=0;
        player.velocityChanged=true;
        player.setHealth(1F);
        sparks(player, PersonalSkill.EXCHANGE);
    }

    /** Greed: monsters give twice the experience, and now and then an emerald. */
    @SubscribeEvent
    public static void greed(LivingDropsEvent event) {
        Entity from = event.getSource().getTrueSource();
        EntityLivingBase dead = event.getEntityLiving();
        if (dead.world.isRemote || !(dead instanceof IMob) || !has(worn((Object) from), GREED)) return;
        boolean rich = from instanceof EntityPlayerMP && RuneInserts.isWorn(BestiaryProgress.get((EntityPlayerMP) from), GREED);
        if (dead.world.rand.nextInt(rich ? 2 : 4) != 0) return;
        event.getDrops().add(new EntityItem(dead.world, dead.posX, dead.posY + .5, dead.posZ, new ItemStack(Items.EMERALD)));
        if (dead.world instanceof WorldServer)
            RuneCombatFx.shape((WorldServer) dead.world, RuneShapes.GREED, rich, dead.getEntityId(), new Vec3d(dead.posX, dead.posY, dead.posZ), Vec3d.ZERO, 0);
    }

    @SubscribeEvent
    public static void learn(LivingExperienceDropEvent event) {
        if (event.getEntityLiving() instanceof IMob && has(worn((Object) event.getAttackingPlayer()), GREED))
            event.setDroppedExperience(event.getDroppedExperience() * 2);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) { event.getRegistry().register(ITEM); }

    // ------------------------------------------------------------------------------------------------ the wire

    static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_rune");
        channel.registerMessage(Ask.Handler.class, Ask.class, 0, Side.SERVER);
        channel.registerMessage(StateHandler.class, State.class, 1, Side.CLIENT);
        channel.registerMessage(FoundHandler.class, Found.class, 2, Side.CLIENT);
        RuneCombatFx.register();
        RestorationDomeFx.register();
    }

    static void acquired(EntityPlayerMP p,int meta) {
        if (p.connection != null) channel.sendTo(new Found(meta),p);
    }

    public static final class Found implements IMessage {
        private int meta;
        public Found() {}
        Found(int meta){ this.meta=meta; }
        @Override public void toBytes(ByteBuf b){ b.writeByte(meta); }
        @Override public void fromBytes(ByteBuf b){ meta=b.readUnsignedByte(); }
    }

    public static final class FoundHandler implements IMessageHandler<Found,IMessage> {
        @Override public IMessage onMessage(Found m,MessageContext c){
            if (active(m.meta)) display(m.meta);
            return null;
        }
        @SideOnly(Side.CLIENT)
        private static void display(int meta) {
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(() ->
                    studio.osx2.necrocraft.client.RuneAcquisitionToast.show(meta));
        }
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
        if (!cursor.isEmpty() && (!active(kind) || cursor.getCount() != 1)) return;
        for (int i = 0; i < SLOTS; i++)
            if (i != slot && kind >= 0 && worn[i] == kind) {
                player.sendStatusMessage(new TextComponentTranslation("necrocraft.rune.same"), true);
                return;
            }
        if (kind < 0 && worn[slot] < 0) return;
        ItemStack outgoing=RuneInserts.handles(worn[slot]) ? RuneInserts.extract(progress,slot,worn[slot])
                : worn[slot]==THORNS ? ThornsSocketStorage.extract(progress,slot,worn[slot]) : FrostSocketStorage.extract(progress,slot,worn[slot]);
        FrostSocketStorage.remember(progress,slot,cursor);
        ThornsSocketStorage.remember(progress,slot,cursor);
        RuneInserts.remember(progress,slot,cursor);
        player.inventory.setItemStack(outgoing);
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
