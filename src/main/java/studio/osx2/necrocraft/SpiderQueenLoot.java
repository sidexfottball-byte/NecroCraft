package studio.osx2.necrocraft;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.PotionEvent.PotionApplicableEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderQueenLoot {
    private static final NecroCraftConfig.SpiderQueen CONFIG = NecroCraftConfig.SPIDER_QUEEN;
    static final DamageSource PLAGUE_ACID = new DamageSource("necrocraft.plague_acid").setDamageBypassesArmor();
    private static final String VENOM_READY = "necrocraft.queen_venom_ready";
    static final Potion VENOM = new QueenVenom("queen_venom", 0x8BBB29, false);
    private static final Potion CONTAGION = new QueenVenom("queen_contagion", 0xA9E541, true);

    private SpiderQueenLoot() {}

    public static final class Items {
        private static final ItemArmor.ArmorMaterial CHITIN = EnumHelper.addArmorMaterial("NECROCRAFT_QUEEN_CHITIN",
                NecroCraft.ID + ":queen_chitin", 32, new int[]{0, 0, 5, 0}, 12, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0);
        public static final Item BLADE = identify(new Blade(QueenVariant.CRIMSON), "queen_blade", CreativeTabs.COMBAT);
        public static final Item CHEST = identify(new Chestplate(QueenVariant.CRIMSON), "queen_chestplate", null);
        public static final Item HARPOON = identify(new PlagueHarpoon(), "plague_harpoon", CreativeTabs.TOOLS);
        private static final EnumMap<QueenVariant, Gear> VARIANT_GEAR = new EnumMap<>(QueenVariant.class);
        private static final Item[] ALL;

        static {
            List<Item> items = new ArrayList<>();
            items.add(BLADE);
            items.add(CHEST);
            items.add(HARPOON);
            VARIANT_GEAR.put(QueenVariant.CRIMSON, new Gear(BLADE, CHEST));
            for (QueenVariant variant : QueenVariant.values()) {
                if (variant == QueenVariant.CRIMSON) continue;
                String prefix = "queen_" + variant.id + "_";
                Item blade = identify(new Blade(variant), prefix + "blade", CreativeTabs.COMBAT);
                Item chest = identify(new Chestplate(variant), prefix + "chestplate", null);
                VARIANT_GEAR.put(variant, new Gear(blade, chest));
                items.add(blade);
                items.add(chest);
            }
            ALL = items.toArray(new Item[items.size()]);
        }

        private Items() {}

        public static Item[] all() { return ALL.clone(); }
    }

    private static final class Gear {
        final Item blade;
        final Item chest;

        Gear(Item blade, Item chest) {
            this.blade = blade;
            this.chest = chest;
        }
    }

    private static Gear gear(QueenVariant variant) { return Items.VARIANT_GEAR.get(variant); }

    private static Item identify(Item item, String name, @Nullable CreativeTabs tab) {
        return item.setRegistryName(NecroCraft.ID, name).setUnlocalizedName(NecroCraft.ID + "." + name).setCreativeTab(tab);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        QueenBladeArt.register();
        event.getRegistry().registerAll(Items.ALL);
    }

    @SubscribeEvent
    public static void registerEffects(RegistryEvent.Register<Potion> event) {
        event.getRegistry().registerAll(VENOM, CONTAGION);
    }

    /** Silk, essences and the other crafting leftovers are gone: old stacks vanish quietly from saved worlds. */
    @SubscribeEvent
    public static void forgetRemoved(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getMappings())
            if (mapping.key.getResourcePath().matches("queen_(\\w+_)?(essence|silk|woven_silk|fang|heart|egg)")) mapping.ignore();
    }

    /** The fleece cloud of the removed sheep leaves old worlds quietly too. */
    @SubscribeEvent
    public static void forgetRemovedBlocks(RegistryEvent.MissingMappings<net.minecraft.block.Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<net.minecraft.block.Block> mapping : event.getMappings())
            if (mapping.key.getResourcePath().equals("cloud_fleece")) mapping.ignore();
    }

    static void rewardLoot(EntityPlayerMP player, QueenVariant variant, Random random) {
        Gear gear = gear(variant);
        BestiaryProgress progress = BestiaryProgress.get(player);
        int bonus = progress == null ? 0 : 2 * progress.upgradeRank(PlayerUpgrade.LUCK);
        if (random.nextInt(100) < gearChance(CONFIG.bladeDropChance, bonus)) give(player, gear.blade, 1);
    }

    public static int gearChance(int base, int bonus) { return Math.max(base, Math.min(25, base + bonus)); }

    private static void give(EntityPlayerMP player, Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        if (player.isEntityAlive()) player.inventory.addItemStackToInventory(stack);
        if (!stack.isEmpty()) {
            EntityItem dropped = player.dropItem(stack, false, false);
            if (dropped != null) dropped.setOwner(player.getName());
        }
    }

    private static Item chest(EntityLivingBase entity) {
        return entity.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem();
    }

    static boolean resistsVenom(EntityLivingBase entity) {
        Item chest = chest(entity);
        return chest == Items.CHEST || chest == gear(QueenVariant.PLAGUE).chest;
    }

    static boolean hasVenom(EntityLivingBase target) { return target.isPotionActive(VENOM); }

    static boolean applyVenom(EntityLivingBase target, int duration) {
        if (resistsVenom(target)) return false;
        target.addPotionEffect(new PotionEffect(VENOM, duration));
        return hasVenom(target);
    }

    @SubscribeEvent
    public static void blockPoison(PotionApplicableEvent event) {
        Potion potion = event.getPotionEffect().getPotion();
        if ((potion == MobEffects.POISON || potion == VENOM || potion == CONTAGION) && resistsVenom(event.getEntityLiving())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void protectWearer(LivingUpdateEvent event) {
        EntityLivingBase wearer = event.getEntityLiving();
        if (wearer.world.isRemote) return;
        Item chest = chest(wearer);
        if (chest == Items.CHEST || chest == gear(QueenVariant.PLAGUE).chest) {
            if (wearer.isPotionActive(VENOM)) wearer.removePotionEffect(VENOM);
            if (wearer.isPotionActive(CONTAGION)) wearer.removePotionEffect(CONTAGION);
            if (wearer.isPotionActive(MobEffects.POISON)) wearer.removePotionEffect(MobEffects.POISON);
        }
        if (wearer instanceof EntityPlayerMP) QueenGearAbilities.updateVeil((EntityPlayerMP) wearer, chest == gear(QueenVariant.ABYSS).chest);
    }

    @SubscribeEvent
    public static void blockAcid(LivingAttackEvent event) {
        if (event.getSource() == PLAGUE_ACID && chest(event.getEntityLiving()) == gear(QueenVariant.PLAGUE).chest) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void applyVariantGear(LivingHurtEvent event) {
        EntityLivingBase wearer = event.getEntityLiving();
        if (wearer.world.isRemote || event.getAmount() <= 0) return;
        if (event.getSource().isMagicDamage() && chest(wearer) == gear(QueenVariant.VOID).chest
                && QueenGearAbilities.ward(wearer)) {
            event.setCanceled(true);
            return;
        }

        QueenBladeArt.guard(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyFractionalArmor(LivingHurtEvent event) {
        EntityLivingBase wearer = event.getEntityLiving();
        if (wearer.world.isRemote || event.getSource().isUnblockable() || !(chest(wearer) instanceof Chestplate)
                || event.getAmount() <= 0) return;
        float exact = (float) wearer.getEntityAttribute(SharedMonsterAttributes.ARMOR).getAttributeValue();
        int vanillaArmor = wearer.getTotalArmorValue();
        if (exact <= vanillaArmor) return;
        float toughness = (float) wearer.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).getAttributeValue();
        float desired = CombatRules.getDamageAfterAbsorb(event.getAmount(), exact, toughness);
        // Match the fractional result after vanilla truncates the armor attribute.
        float low = 0, high = event.getAmount();
        for (int i = 0; i < 20; i++) {
            float middle = (low + high) * .5F;
            if (CombatRules.getDamageAfterAbsorb(middle, vanillaArmor, toughness) < desired) low = middle;
            else high = middle;
        }
        event.setAmount(high);
    }

    private static final class Blade extends ItemSword {
        private final QueenVariant variant;

        private Blade(QueenVariant variant) {
            super(ToolMaterial.DIAMOND);
            this.variant = variant;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
            super.addInformation(stack, world, tooltip, flag);
            String key = getUnlocalizedName() + ".tooltip";
            tooltip.add(TextFormatting.AQUA + I18n.format(key));
            tooltip.add(TextFormatting.GRAY + I18n.format(key + ".detail", QueenBladeArt.cooldown(variant)));
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
            ItemStack stack = player.getHeldItem(hand);
            if (player.getCooldownTracker().hasCooldown(this) || player.isSpectator())
                return new ActionResult<>(EnumActionResult.FAIL, stack);
            if (!world.isRemote) {
                if (!QueenBladeArt.cast(player, variant)) return new ActionResult<>(EnumActionResult.FAIL, stack);
                player.getCooldownTracker().setCooldown(this, QueenBladeArt.cooldown(variant) * 20);
                stack.damageItem(1, player);
                player.swingArm(hand);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }

        @Override
        public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
            Multimap<String, AttributeModifier> result = HashMultimap.create();
            if (slot == EntityEquipmentSlot.MAINHAND) {
                result.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                        new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", CONFIG.bladeAttackDamage - 1, 0));
                result.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                        new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", CONFIG.bladeAttackSpeed - 4, 0));
            }
            return result;
        }

        @Override
        public boolean getIsRepairable(ItemStack blade, ItemStack ingredient) { return ingredient.getItem() == net.minecraft.init.Items.STRING; }
    }

    // Legacy registry entries only: old stacks retain their model, attributes and abilities.
    private static final class Chestplate extends ItemArmor {
        private final QueenVariant variant;

        private Chestplate(QueenVariant variant) {
            super(Items.CHITIN, 0, EntityEquipmentSlot.CHEST);
            setNoRepair(); // no output from the generic two-item repair recipe
            this.variant = variant;
        }

        @Override
        public void getSubItems(CreativeTabs tab, net.minecraft.util.NonNullList<ItemStack> items) {
            // Search and modded tabs may enumerate every registry entry.
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
            super.addInformation(stack, world, tooltip, flag);
            String key = getUnlocalizedName() + ".tooltip";
            switch (variant) {
                case CRIMSON:
                    tooltip.add(TextFormatting.AQUA + I18n.format(key + ".immunity"));
                    tooltip.add(TextFormatting.GRAY + I18n.format(key + ".protects"));
                    break;
                case PLAGUE:
                    tooltip.add(TextFormatting.GREEN + I18n.format(key));
                    break;
                case VOID:
                    tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format(key, QueenGearAbilities.WARD_COOLDOWN));
                    break;
                case ABYSS:
                    tooltip.add(TextFormatting.GRAY + I18n.format(key, QueenGearAbilities.VEIL_DURATION, QueenGearAbilities.VEIL_COOLDOWN));
                    break;
            }
        }

        @SideOnly(Side.CLIENT)
        @Override
        public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack,
                EntityEquipmentSlot slot, net.minecraft.client.model.ModelBiped original) {
            return slot == EntityEquipmentSlot.CHEST
                    ? studio.osx2.necrocraft.client.QueenChestModel.wornModel(variant) : original;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
            return studio.osx2.necrocraft.client.QueenChestModel.armorTexture(variant);
        }

        @Override
        public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
            Multimap<String, AttributeModifier> result = HashMultimap.create(super.getItemAttributeModifiers(slot));
            if (slot == EntityEquipmentSlot.CHEST) {
                String armor = SharedMonsterAttributes.ARMOR.getName();
                for (AttributeModifier modifier : new ArrayList<>(result.get(armor))) {
                    result.remove(armor, modifier);
                    result.put(armor, new AttributeModifier(modifier.getID(), modifier.getName(),
                            CONFIG.chestplateArmor, modifier.getOperation()));
                }
            }
            return result;
        }

        @Override
        public boolean getIsRepairable(ItemStack armor, ItemStack ingredient) { return ingredient.getItem() == net.minecraft.init.Items.STRING; }
    }

    private static final class QueenVenom extends Potion {
        private final boolean contagious;

        private QueenVenom(String id, int color, boolean contagious) {
            super(true, color);
            this.contagious = contagious;
            setRegistryName(new ResourceLocation(NecroCraft.ID, id));
            setPotionName("effect.necrocraft." + id);
        }

        @Override public boolean isReady(int duration, int amplifier) { return duration % 25 == 0; }

        @Override
        public void performEffect(EntityLivingBase target, int amplifier) {
            if (target.world.isRemote || resistsVenom(target)) return;
            if (target.getHealth() > 1) {
                target.attackEntityFrom(DamageSource.MAGIC, Math.min(1, target.getHealth() - 1));
            }
            if (contagious) QueenGearAbilities.spreadVenom(target, this);
        }
    }
}
