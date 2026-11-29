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
        public static final Item CHEST = identify(new Chestplate(QueenVariant.CRIMSON), "queen_chestplate", CreativeTabs.COMBAT);
        public static final Item SILK = identify(new Item(), "queen_silk", CreativeTabs.MATERIALS);
        public static final Item FANG = identify(new Item(), "queen_fang", null);
        public static final Item HEART = identify(new Item(), "queen_heart", null);
        public static final Item EGG = identify(new Item(), "queen_egg", null);
        public static final Item ESSENCE = identify(new Item(), "queen_essence", CreativeTabs.MATERIALS);
        public static final Item WOVEN_SILK = identify(new Item(), "queen_woven_silk", CreativeTabs.MATERIALS);
        public static final Item HARPOON = identify(new PlagueHarpoon(), "plague_harpoon", CreativeTabs.TOOLS);
        private static final EnumMap<QueenVariant, Gear> VARIANT_GEAR = new EnumMap<>(QueenVariant.class);
        private static final Item[] ALL;

        static {
            List<Item> items = new ArrayList<>();
            Item[] crimson = {BLADE, CHEST, SILK, FANG, HEART, EGG, ESSENCE, WOVEN_SILK};
            for (Item item : crimson) items.add(item);
            items.add(HARPOON);
            VARIANT_GEAR.put(QueenVariant.CRIMSON, new Gear(BLADE, CHEST, SILK, ESSENCE));
            for (QueenVariant variant : QueenVariant.values()) {
                if (variant == QueenVariant.CRIMSON) continue;
                String prefix = "queen_" + variant.id + "_";
                Item blade = identify(new Blade(variant), prefix + "blade", CreativeTabs.COMBAT);
                Item chest = identify(new Chestplate(variant), prefix + "chestplate", CreativeTabs.COMBAT);
                Item silk = identify(new Item(), prefix + "silk", CreativeTabs.MATERIALS);
                Item essence = identify(new Item(), prefix + "essence", CreativeTabs.MATERIALS);
                VARIANT_GEAR.put(variant, new Gear(blade, chest, silk, essence));
                items.add(blade);
                items.add(chest);
                items.add(silk);
                items.add(essence);
                items.add(identify(new Item(), prefix + "woven_silk", CreativeTabs.MATERIALS));
            }
            ALL = items.toArray(new Item[items.size()]);
        }

        private Items() {}

        public static Item[] all() { return ALL.clone(); }
    }

    private static final class Gear {
        final Item blade;
        final Item chest;
        final Item silk;
        final Item essence;

        Gear(Item blade, Item chest, Item silk, Item essence) {
            this.blade = blade;
            this.chest = chest;
            this.silk = silk;
            this.essence = essence;
        }
    }

    private static Gear gear(QueenVariant variant) { return Items.VARIANT_GEAR.get(variant); }

    private static Item identify(Item item, String name, CreativeTabs tab) {
        return item.setRegistryName(NecroCraft.ID, name).setUnlocalizedName(NecroCraft.ID + "." + name).setCreativeTab(tab);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(Items.ALL);
    }

    @SubscribeEvent
    public static void registerEffects(RegistryEvent.Register<Potion> event) {
        event.getRegistry().registerAll(VENOM, CONTAGION);
    }

    public static Item essence(QueenVariant variant) { return gear(variant).essence; }

    static void rewardEssence(EntityPlayerMP player, QueenVariant variant) {
        give(player, essence(variant), 1);
    }

    static void rewardLoot(EntityPlayerMP player, QueenVariant variant, Random random) {
        Gear gear = gear(variant);
        give(player, gear.silk, 3 + random.nextInt(3));
        BestiaryProgress progress = BestiaryProgress.get(player);
        int bonus = progress == null ? 0 : 2 * progress.upgradeRank(PlayerUpgrade.LUCK);
        if (random.nextInt(100) < gearChance(CONFIG.bladeDropChance, bonus)) give(player, gear.blade, 1);
        if (random.nextInt(100) < gearChance(CONFIG.chestplateDropChance, bonus)) give(player, gear.chest, 1);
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

        DamageSource source = event.getSource();
        Entity attacker = source.getTrueSource();
        if (attacker instanceof EntityLivingBase && source.getImmediateSource() == attacker
                && ("player".equals(source.damageType) || "mob".equals(source.damageType))
                && ((EntityLivingBase) attacker).getHeldItemMainhand().getItem() == gear(QueenVariant.ABYSS).blade
                && QueenGearAbilities.dark((EntityLivingBase) attacker)) {
            event.setAmount(event.getAmount() * (1 + QueenGearAbilities.ABYSS_DAMAGE_PERCENT / 100F));
        }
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
            if (variant != QueenVariant.CRIMSON) {
                String key = getUnlocalizedName() + ".tooltip";
                switch (variant) {
                    case PLAGUE:
                        tooltip.add(TextFormatting.GREEN + I18n.format(key));
                        break;
                    case VOID:
                        tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format(key, QueenGearAbilities.BLINK_RANGE,
                                QueenGearAbilities.BLINK_COOLDOWN));
                        break;
                    case ABYSS:
                        tooltip.add(TextFormatting.GRAY + I18n.format(key, QueenGearAbilities.ABYSS_DAMAGE_PERCENT));
                        break;
                    default: break;
                }
                return;
            }
            tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format("item.necrocraft.queen_blade.tooltip.venom",
                    CONFIG.bladeVenomSeconds));
            tooltip.add(TextFormatting.GRAY + I18n.format("item.necrocraft.queen_blade.tooltip.damage"));
            tooltip.add(TextFormatting.GRAY + I18n.format("item.necrocraft.queen_blade.tooltip.cooldown",
                    CONFIG.bladeVenomCooldownSeconds));
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
            if (!target.world.isRemote && target.isEntityAlive()) {
                if (variant == QueenVariant.PLAGUE) {
                    QueenGearAbilities.infect(target, attacker, CONTAGION, CONFIG.bladeVenomSeconds * 20);
                } else if (variant == QueenVariant.CRIMSON) {
                    long now = target.world.getTotalWorldTime();
                    if (now >= target.getEntityData().getLong(VENOM_READY) && applyVenom(target, CONFIG.bladeVenomSeconds * 20)) {
                        target.getEntityData().setLong(VENOM_READY, now + CONFIG.bladeVenomCooldownSeconds * 20L);
                    }
                }
            }
            return super.hitEntity(stack, target, attacker);
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
            if (variant == QueenVariant.VOID && player instanceof EntityPlayerMP && !player.getCooldownTracker().hasCooldown(this)
                    && QueenGearAbilities.blink((EntityPlayerMP) player)) {
                player.getCooldownTracker().setCooldown(this, QueenGearAbilities.BLINK_COOLDOWN * 20);
                return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
            }
            return super.onItemRightClick(world, player, hand);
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
        public boolean getIsRepairable(ItemStack blade, ItemStack ingredient) { return ingredient.getItem() == gear(variant).silk; }
    }

    private static final class Chestplate extends ItemArmor {
        private final QueenVariant variant;

        private Chestplate(QueenVariant variant) {
            super(Items.CHITIN, 0, EntityEquipmentSlot.CHEST);
            this.variant = variant;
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
        public boolean getIsRepairable(ItemStack armor, ItemStack ingredient) { return ingredient.getItem() == gear(variant).silk; }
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
