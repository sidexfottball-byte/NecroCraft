package studio.osx2.necrocraft;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A sword whose right click lets its power loose. */
public final class ItemRelic extends ItemSword {
    public final Relic relic;

    private ItemRelic(Relic relic) {
        // ItemSword adds 3 to the material and the hand adds 1 more.
        super(EnumHelper.addToolMaterial("NECRO_" + relic.name(), 3, 2200, 8F, relic.damage - 4F, 15));
        this.relic = relic;
        setRegistryName(NecroCraft.ID, relic.id);
        setUnlocalizedName(NecroCraft.ID + "." + relic.id);
        setCreativeTab(CreativeTabs.COMBAT);
        relic.item = this;
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (player.getCooldownTracker().hasCooldown(this)) return new ActionResult<>(EnumActionResult.FAIL, stack);
        player.swingArm(hand);
        if (!world.isRemote) {
            EntityWeaponSkill.cast(player, relic);
            stack.damageItem(2, player);
        }
        player.getCooldownTracker().setCooldown(this, relic.cooldown * 20);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /** Every plain blow shows whose blade it was. */
    @Override public boolean hitEntity(ItemStack stack, net.minecraft.entity.EntityLivingBase target, net.minecraft.entity.EntityLivingBase attacker) {
        if (target.world instanceof net.minecraft.world.WorldServer) {
            net.minecraft.world.WorldServer world = (net.minecraft.world.WorldServer) target.world;
            net.minecraft.util.EnumParticleTypes spark = relic == Relic.FANG ? net.minecraft.util.EnumParticleTypes.CRIT
                    : relic == Relic.FROST ? net.minecraft.util.EnumParticleTypes.SNOW_SHOVEL
                    : relic == Relic.SHADOW ? net.minecraft.util.EnumParticleTypes.SPELL_WITCH
                    : relic == Relic.STORM ? net.minecraft.util.EnumParticleTypes.FIREWORKS_SPARK
                    : net.minecraft.util.EnumParticleTypes.DAMAGE_INDICATOR;
            world.spawnParticle(spark, target.posX, target.posY + target.height * .6, target.posZ, 14, .3, .3, .3, .12D);
            world.spawnParticle(net.minecraft.util.EnumParticleTypes.SWEEP_ATTACK, target.posX, target.posY + target.height * .6, target.posZ, 1, 0, 0, 0, 0D);
        }
        return super.hitEntity(stack, target, attacker);
    }

    @SideOnly(Side.CLIENT)
    @Override public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.LIGHT_PURPLE + I18n.format(relic.key() + ".skill"));
        tooltip.add(TextFormatting.GRAY + I18n.format("necrocraft.relic.cooldown", relic.cooldown));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID)
    public static final class Registry {
        private Registry() {}

        @SubscribeEvent
        public static void items(RegistryEvent.Register<Item> event) {
            for (Relic relic : Relic.values()) event.getRegistry().register(new ItemRelic(relic));
        }
    }
}
