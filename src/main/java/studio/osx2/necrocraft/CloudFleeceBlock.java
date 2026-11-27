package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CloudFleeceBlock extends BlockContainer {
    static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "cloud_fleece");
    static final CloudFleeceBlock INSTANCE = new CloudFleeceBlock();

    private CloudFleeceBlock() {
        super(Material.CLOTH);
        setRegistryName(ID);
        setUnlocalizedName(NecroCraft.ID + ".cloud_fleece");
        setHardness(.3F);
        setSoundType(SoundType.CLOTH);
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) { event.getRegistry().register(INSTANCE); }

    static void registerTile() { GameRegistry.registerTileEntity(Expiry.class, ID); }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) { return new Expiry(); }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }

    @Override
    public int quantityDropped(Random random) { return 0; }

    @Override
    protected boolean canSilkHarvest() { return false; }

    public static final class Expiry extends TileEntity implements ITickable {
        private long expiresAt;

        void expireAt(long tick) {
            expiresAt = tick;
            markDirty();
        }

        @Override
        public void update() {
            if (!world.isRemote && world.getTotalWorldTime() >= expiresAt && world.getBlockState(pos).getBlock() == INSTANCE) {
                world.setBlockToAir(pos);
            }
        }

        @Override
        public void readFromNBT(NBTTagCompound data) {
            super.readFromNBT(data);
            expiresAt = data.getLong("ExpiresAt");
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound data) {
            super.writeToNBT(data);
            data.setLong("ExpiresAt", expiresAt);
            return data;
        }
    }
}
