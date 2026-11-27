package studio.osx2.necrocraft;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.item.EntityItem;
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
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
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
import java.util.List;
import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SpiderQueenLoot {
    private static final NecroCraftConfig.SpiderQueen CONFIG = NecroCraftConfig.SPIDER_QUEEN;
    private static final String VENOM_READY = "necrocraft.queen_venom_ready";
    private static final Potion VENOM = new QueenVenom();

    private SpiderQueenLoot() {}

    public static final class Items {
        private static final ItemArmor.ArmorMaterial CHITIN = EnumHelper.addArmorMaterial("NECROCRAFT_QUEEN_CHITIN",
                NecroCraft.ID + ":queen_chitin", 32, new int[]{0, 0, 5, 0}, 12, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0);
        public static final Item BLADE = identify(new Blade(), "queen_blade", CreativeTabs.COMBAT);
        public static final Item CHEST = identify(new Chestplate(), "queen_chestplate", CreativeTabs.COMBAT);
        public static final Item SILK = identify(new Item(), "queen_silk", CreativeTabs.MATERIALS);
        public static final Item FANG = identify(new Item(), "queen_fang", null);
        public static final Item HEART = identify(new Item(), "queen_heart", null);
        public static final Item EGG = identify(new Item(), "queen_egg", null);
        public static final Item ESSENCE = identify(new Item(), "queen_essence", CreativeTabs.MATERIALS);
        public static final Item WOVEN_SILK = identify(new Item(), "queen_woven_silk", CreativeTabs.MATERIALS);

        private Items() {}

        public static Item[] all() { return new Item[]{BLADE, CHEST, SILK, FANG, HEART, EGG, ESSENCE, WOVEN_SILK}; }
    }

    private static Item identify(Item item, String name, CreativeTabs tab) {
        return item.setRegistryName(NecroCraft.ID, name).setUnlocalizedName(NecroCraft.ID + "." + name).setCreativeTab(tab);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(Items.all());
    }

    @SubscribeEvent
    public static void registerEffects(RegistryEvent.Register<Potion> event) {
        event.getRegistry().register(VENOM);
    }

    static void rewardEssence(EntityPlayerMP player) {
        give(player, Items.ESSENCE, 1);
    }

    static void rewardLoot(EntityPlayerMP player, Random random) {
        give(player, Items.SILK, 3 + random.nextInt(3));
        BestiaryProgress progress = BestiaryProgress.get(player);
        int bonus = progress == null ? 0 : 2 * progress.upgradeRank(PlayerUpgrade.LUCK);
        if (random.nextInt(100) < gearChance(CONFIG.bladeDropChance, bonus)) give(player, Items.BLADE, 1);
        if (random.nextInt(100) < gearChance(CONFIG.chestplateDropChance, bonus)) give(player, Items.CHEST, 1);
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

    static boolean wearsChitin(EntityLivingBase entity) {
        return entity.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == Items.CHEST;
    }

    static void applyVenom(EntityLivingBase target, int duration) {
        target.addPotionEffect(new PotionEffect(VENOM, duration));
    }

    @SubscribeEvent
    public static void blockPoison(PotionApplicableEvent event) {
        Potion potion = event.getPotionEffect().getPotion();
        if ((potion == MobEffects.POISON || potion == VENOM) && wearsChitin(event.getEntityLiving())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void protectWearer(LivingUpdateEvent event) {
        EntityLivingBase wearer = event.getEntityLiving();
        if (wearer.world.isRemote || !wearsChitin(wearer)) return;
        if (wearer.isPotionActive(VENOM)) wearer.removePotionEffect(VENOM);
        if (wearer.isPotionActive(MobEffects.POISON)) wearer.removePotionEffect(MobEffects.POISON);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyFractionalArmor(LivingHurtEvent event) {
        EntityLivingBase wearer = event.getEntityLiving();
        if (wearer.world.isRemote || event.getSource().isUnblockable() || !wearsChitin(wearer) || event.getAmount() <= 0) return;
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
        private Blade() { super(ToolMaterial.DIAMOND); }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
            super.addInformation(stack, world, tooltip, flag);
            tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format("item.necrocraft.queen_blade.tooltip.venom",
                    CONFIG.bladeVenomSeconds));
            tooltip.add(TextFormatting.GRAY + I18n.format("item.necrocraft.queen_blade.tooltip.damage"));
            tooltip.add(TextFormatting.GRAY + I18n.format("item.necrocraft.queen_blade.tooltip.cooldown",
                    CONFIG.bladeVenomCooldownSeconds));
        }

        @Override
        public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
            if (!target.world.isRemote && target.isEntityAlive() && !wearsChitin(target)) {
                long now = target.world.getTotalWorldTime();
                if (now >= target.getEntityData().getLong(VENOM_READY)) {
                    target.addPotionEffect(new PotionEffect(VENOM, CONFIG.bladeVenomSeconds * 20));
                    if (target.isPotionActive(VENOM)) {
                        target.getEntityData().setLong(VENOM_READY, now + CONFIG.bladeVenomCooldownSeconds * 20L);
                    }
                }
            }
            return super.hitEntity(stack, target, attacker);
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
        public boolean getIsRepairable(ItemStack armor, ItemStack ingredient) { return ingredient.getItem() == Items.SILK; }
    }

    private static final class Chestplate extends ItemArmor {
        private Chestplate() { super(Items.CHITIN, 0, EntityEquipmentSlot.CHEST); }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
            super.addInformation(stack, world, tooltip, flag);
            tooltip.add(TextFormatting.AQUA + I18n.format("item.necrocraft.queen_chestplate.tooltip.immunity"));
            tooltip.add(TextFormatting.GRAY + I18n.format("item.necrocraft.queen_chestplate.tooltip.protects"));
        }

        @SideOnly(Side.CLIENT)
        @Override
        public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack,
                EntityEquipmentSlot slot, net.minecraft.client.model.ModelBiped original) {
            return slot == EntityEquipmentSlot.CHEST
                    ? studio.osx2.necrocraft.client.QueenChestModel.wornModel() : original;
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
        public boolean getIsRepairable(ItemStack armor, ItemStack ingredient) { return ingredient.getItem() == Items.SILK; }
    }

    private static final class QueenVenom extends Potion {
        private QueenVenom() {
            super(true, 0x8BBB29);
            setRegistryName(new ResourceLocation(NecroCraft.ID, "queen_venom"));
            setPotionName("effect.necrocraft.queen_venom");
        }

        @Override public boolean isReady(int duration, int amplifier) { return duration % 25 == 0; }

        @Override
        public void performEffect(EntityLivingBase target, int amplifier) {
            if (!target.world.isRemote && target.getHealth() > 1 && !wearsChitin(target)) {
                target.attackEntityFrom(DamageSource.MAGIC, Math.min(1, target.getHealth() - 1));
            }
        }
    }
}
