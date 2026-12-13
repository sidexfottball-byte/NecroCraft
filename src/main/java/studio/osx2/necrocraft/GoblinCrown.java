package studio.osx2.necrocraft;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The goblin king's crown, once it is knocked off his head. Whoever holds it has the tribe's will against the king; a blow of
 * the king to its holder takes it back. Kept after the fight, it is a trophy.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinCrown {
    public static final Item ITEM = new Item().setMaxStackSize(1);

    static {
        ITEM.setRegistryName(NecroCraft.ID, "goblin_king_crown");
        ITEM.setUnlocalizedName(NecroCraft.ID + ".goblin_king_crown");
        ITEM.setCreativeTab(CreativeTabs.MISC);
    }

    private GoblinCrown() {}

    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) { event.getRegistry().register(ITEM); }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void models(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(ITEM, 0, new net.minecraft.client.renderer.block.model.ModelResourceLocation(ITEM.getRegistryName(), "inventory"));
        }
    }

    static boolean holds(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == ITEM) return true;
        return player.inventory.offHandInventory.get(0).getItem() == ITEM;
    }

    /** The nearest player within range who carries the crown, or null. */
    static EntityPlayer holder(World world, Entity around, double range) {
        EntityPlayer best = null;
        for (EntityPlayer player : world.playerEntities)
            if (player.isEntityAlive() && !player.isSpectator() && player.getDistanceSq(around) < range * range && holds(player)
                    && (best == null || player.getDistanceSq(around) < best.getDistanceSq(around))) best = player;
        return best;
    }

    /** A blow of the crownless king to the one who carries his crown: he snatches it back. */
    @SubscribeEvent
    public static void snatch(LivingHurtEvent event) {
        if (event.getEntity().world.isRemote || !(event.getEntityLiving() instanceof EntityPlayer)) return;
        Entity by = event.getSource().getTrueSource();
        if (!(by instanceof EntityGoblinKing) || !((EntityGoblinKing) by).crownless()) return;
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            if (player.inventory.getStackInSlot(i).getItem() != ITEM) continue;
            player.inventory.decrStackSize(i, 1);
            ((EntityGoblinKing) by).regainCrown();
            player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.goblin.king_crown_snatched"), true);
            return;
        }
    }
}