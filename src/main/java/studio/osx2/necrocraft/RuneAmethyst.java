package studio.osx2.necrocraft;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Rune amethyst: the coin of the rune stone. It lies in veins deep underground and every cleared gate or lair pays some,
 * so the portals the stone sells always cost a trip into the dark first.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class RuneAmethyst {
    public static final Item ITEM = new Item();
    public static final Block ORE = new Ore();
    /** Amethysts for clearing a gate of rank E, D, C, B, A, S (a Queen's lair counts as S). */
    private static final int[] REWARD = {2, 2, 3, 4, 5, 6};

    static {
        ITEM.setRegistryName(NecroCraft.ID, "rune_amethyst");
        ITEM.setUnlocalizedName(NecroCraft.ID + ".rune_amethyst");
        ITEM.setCreativeTab(CreativeTabs.MATERIALS);
    }

    private RuneAmethyst() {}

    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> event) { event.getRegistry().register(ORE); }

    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(ITEM);
        event.getRegistry().register(new ItemBlock(ORE).setRegistryName(ORE.getRegistryName()));
    }

    @Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void models(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(ITEM, 0, new ModelResourceLocation(ITEM.getRegistryName(), "inventory"));
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(ORE), 0, new ModelResourceLocation(ORE.getRegistryName(), "inventory"));
        }
    }

    /** The reward of a cleared gate or lair. */
    static void drop(EntityPlayerMP player, int rank) {
        ItemStack stack = new ItemStack(ITEM, REWARD[GateRules.clamp(rank)]);
        if (!player.inventory.addItemStackToInventory(stack) || !stack.isEmpty()) player.dropItem(stack, false);
        player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("necrocraft.rune_portal.found", REWARD[GateRules.clamp(rank)]), true);
    }

    static int count(EntityPlayerMP player) {
        int have = 0;
        for (ItemStack stack : player.inventory.mainInventory) if (stack.getItem() == ITEM) have += stack.getCount();
        return have;
    }

    static void take(EntityPlayerMP player, int amount) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (amount <= 0) break;
            if (stack.getItem() != ITEM) continue;
            int used = Math.min(amount, stack.getCount());
            stack.shrink(used);
            amount -= used;
        }
        player.inventoryContainer.detectAndSendChanges();
    }

    private static final class Ore extends Block {
        Ore() {
            super(Material.ROCK);
            setRegistryName(NecroCraft.ID, "rune_amethyst_ore");
            setUnlocalizedName(NecroCraft.ID + ".rune_amethyst_ore");
            setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
            setSoundType(SoundType.STONE);
            setHardness(3F);
            setResistance(5F);
            setHarvestLevel("pickaxe", 2);
            setLightLevel(.2F);
        }

        @Override public Item getItemDropped(IBlockState state, Random rand, int fortune) { return ITEM; }
        @Override public int quantityDropped(Random random) { return 1 + random.nextInt(2); }
        @Override public int quantityDroppedWithBonus(int fortune, Random random) { return quantityDropped(random) + (fortune > 0 ? random.nextInt(fortune + 1) : 0); }
        @Override public int getExpDrop(IBlockState state, IBlockAccess world, BlockPos pos, int fortune) { return 3 + RANDOM.nextInt(4); }
        @Override protected ItemStack getSilkTouchDrop(IBlockState state) { return new ItemStack(this); }
        private static final Random RANDOM = new Random();
    }

    /** Small veins deep in the stone of the overworld, rarer than diamonds' neighbours but easier to find than a gate. */
    public static final class Generator implements IWorldGenerator {
        private final WorldGenMinable vein = new WorldGenMinable(ORE.getDefaultState(), 4);

        @Override public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator, IChunkProvider provider) {
            if (world.provider.getDimension() != 0) return;
            for (int attempt = 0; attempt < 2; attempt++) {
                if (random.nextInt(3) != 0) continue;
                vein.generate(world, random, new BlockPos(chunkX * 16 + random.nextInt(16), 5 + random.nextInt(26), chunkZ * 16 + random.nextInt(16)));
            }
        }
    }
}