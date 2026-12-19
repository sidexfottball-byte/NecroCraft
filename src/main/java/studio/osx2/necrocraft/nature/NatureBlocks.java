package studio.osx2.necrocraft.nature;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.oredict.OreDictionary;
import studio.osx2.necrocraft.NecroCraft;

/** Blocks of the real-place flora: bamboo, Japanese and sugar maple leaves, redwood bark and their saplings. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NatureBlocks {
    public static final BlockBamboo BAMBOO = setup(new BlockBamboo(), "bamboo", CreativeTabs.DECORATIONS);
    public static final BlockMapleLeaves MAPLE_LEAVES = setup(new BlockMapleLeaves(), "maple_leaves", CreativeTabs.DECORATIONS);
    public static final BlockRedwoodLog REDWOOD_LOG = setup(new BlockRedwoodLog(), "redwood_log", CreativeTabs.BUILDING_BLOCKS);
    public static final BlockNatureSapling SAPLING = setup(new BlockNatureSapling(), "nature_sapling", CreativeTabs.DECORATIONS);

    private NatureBlocks() {}

    private static <T extends Block> T setup(T block, String name, CreativeTabs tab) {
        block.setRegistryName(NecroCraft.ID, name).setUnlocalizedName(NecroCraft.ID + "." + name).setCreativeTab(tab);
        return block;
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(BAMBOO, MAPLE_LEAVES, REDWOOD_LOG, SAPLING);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new ItemBlock(BAMBOO).setRegistryName(BAMBOO.getRegistryName()));
        event.getRegistry().register(new Variants(MAPLE_LEAVES, BlockMapleLeaves.Color.NAMES).setRegistryName(MAPLE_LEAVES.getRegistryName()));
        event.getRegistry().register(new ItemBlock(REDWOOD_LOG).setRegistryName(REDWOOD_LOG.getRegistryName()));
        event.getRegistry().register(new Variants(SAPLING, BlockNatureSapling.Kind.NAMES).setRegistryName(SAPLING.getRegistryName()));
        OreDictionary.registerOre("logWood", REDWOOD_LOG);
        OreDictionary.registerOre("treeLeaves", new ItemStack(MAPLE_LEAVES, 1, OreDictionary.WILDCARD_VALUE));
        OreDictionary.registerOre("treeSapling", new ItemStack(SAPLING, 1, OreDictionary.WILDCARD_VALUE));
    }

    /** Call in init. */
    public static void smelting() {
        GameRegistry.addSmelting(REDWOOD_LOG, new ItemStack(Items.COAL, 1, 1), 0.15F);
    }

    @SubscribeEvent
    public static void fuel(FurnaceFuelBurnTimeEvent event) {
        Item item = event.getItemStack().getItem();
        if (item == Item.getItemFromBlock(BAMBOO)) event.setBurnTime(50);
        else if (item == Item.getItemFromBlock(SAPLING)) event.setBurnTime(100);
    }

    /** An item block whose metadata picks a variant with its own name. */
    static final class Variants extends ItemBlock {
        private final String[] names;

        Variants(Block block, String[] names) {
            super(block);
            this.names = names;
            setHasSubtypes(true);
            setMaxDamage(0);
        }

        @Override public int getMetadata(int damage) { return damage; }

        @Override public String getUnlocalizedName(ItemStack stack) {
            int m = stack.getMetadata();
            return super.getUnlocalizedName() + "." + names[m >= 0 && m < names.length ? m : 0];
        }
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Models {
        private Models() {}

        @SubscribeEvent
        public static void models(ModelRegistryEvent event) {
            ModelLoader.setCustomStateMapper(BAMBOO, new StateMap.Builder().ignore(BlockBamboo.AGE).build());
            ModelLoader.setCustomStateMapper(MAPLE_LEAVES, new StateMap.Builder()
                    .ignore(BlockMapleLeaves.DECAYABLE, BlockMapleLeaves.CHECK_DECAY).build());
            ModelLoader.setCustomStateMapper(SAPLING, new StateMap.Builder().ignore(BlockNatureSapling.STAGE).build());
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(BAMBOO), 0,
                    new ModelResourceLocation(NecroCraft.ID + ":bamboo", "inventory"));
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(REDWOOD_LOG), 0,
                    new ModelResourceLocation(NecroCraft.ID + ":redwood_log", "inventory"));
            String[] leaves = BlockMapleLeaves.Color.NAMES;
            for (int i = 0; i < leaves.length; i++)
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(MAPLE_LEAVES), i,
                        new ModelResourceLocation(NecroCraft.ID + ":maple_leaves_" + leaves[i], "inventory"));
            String[] saplings = BlockNatureSapling.Kind.NAMES;
            for (int i = 0; i < saplings.length; i++)
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(SAPLING), i,
                        new ModelResourceLocation(NecroCraft.ID + ":sapling_" + saplings[i], "inventory"));
        }
    }
}
