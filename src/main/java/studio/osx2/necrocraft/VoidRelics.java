package studio.osx2.necrocraft;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameRegistry;
import java.util.Map;
import java.util.LinkedHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Environment-only fixtures. Facing is the forward direction of the dungeon. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class VoidRelics {
    private static final Map<String,Relic> BLOCKS=new LinkedHashMap<>();
    static {
        add("face_base", 0, true);
        add("face_floor", 2, true);
        add("face_outline", 4, true);
        add("face_eye", 15, true);
        add("weave_pad", 8, true);
        add("weave_pad_live", 14, true);
        add("weave_lane", 3, true);
        add("weave_plate", 8, true);
        add("weave_plate_live", 14, true);
        add("weave_bridge", 5, true);
        add("weave_spine", 9, true);
        add("weave_shield", 6, true);
        add("face_stem", 4, false);
        add("face_rivet", 13, false);
        add("face_rail", 3, false);
        add("face_plate", 3, false);
        add("face_rim", 5, false);
        add("face_depth", 0, false);
        add("face_lens", 15, false);
        add("face_pupil", 15, false);
        add("face_fang", 4, false);
        add("face_seam", 15, false);
        add("face_jade", 14, false);
        add("face_brow", 10, false);
        add("face_nose", 10, false);
        add("face_jaw", 10, false);
        add("face_closed", 13, false);
        add("weave_spark", 15, false);
        add("weave_socket", 5, false);
        add("weave_aegis", 8, false);
        add("weave_crown", 12, false);
        add("weave_coil", 6, false);
        add("weave_flash", 15, false);
        add("weave_crest", 6, false);
        add("weave_prism", 13, false);
        add("weave_spirit", 10, false);
        add("weave_veil", 12, false);
        add("v5_ground", 0, true);
        add("v5_vault", 0, true);
        add("v5_arch", 0, true);
        add("v5_trim", 0, true);
        add("v5_rune", 1, true);
        add("v5_ring", 12, true);
        add("v5_gold", 1, true);
        add("v5_mark", 9, true);
        add("v5_lamp", 15, true);
        add("v5_jade", 9, true);
        add("v5_track", 1, true);
        add("v5_basin", 2, true);
        add("v5_gate", 5, false);
        add("v5_archpost", 6, false);
        add("v5_chain", 0, false);
        add("v5_clapper0", 7, false);
        add("v5_clapper1", 15, false);
        add("v5_bell000", 2, false);
        add("v5_bell001", 2, false);
        add("v5_bell002", 2, false);
        add("v5_bell010", 7, false);
        add("v5_bell011", 7, false);
        add("v5_bell012", 7, false);
        add("v5_bell020", 2, false);
        add("v5_bell021", 2, false);
        add("v5_bell022", 2, false);
        add("v5_bell100", 2, false);
        add("v5_bell101", 2, false);
        add("v5_bell102", 2, false);
        add("v5_bell110", 7, false);
        add("v5_bell111", 7, false);
        add("v5_bell112", 7, false);
        add("v5_bell120", 2, false);
        add("v5_bell121", 2, false);
        add("v5_bell122", 2, false);
        add("v5_bell200", 2, false);
        add("v5_bell201", 2, false);
        add("v5_bell202", 2, false);
        add("v5_bell210", 7, false);
        add("v5_bell211", 7, false);
        add("v5_bell212", 7, false);
        add("v5_bell220", 2, false);
        add("v5_bell221", 2, false);
        add("v5_bell222", 2, false);
        add("v5_forkbase", 10, false);
        add("v5_forkjoint", 6, false);
        add("v5_forkelbow0", 0, false);
        add("v5_forkelbow1", 0, false);
        add("v5_tine", 8, false);
        add("v5_tip", 15, false);
        add("v5_valve0", 6, false);
        add("v5_valve1", 14, false);
        add("v5_pipe", 8, false);
        add("v5_rail", 5, false);
        add("v5_rim", 3, false);
        add("v5_bed", 2, false);
        add("v5_feed", 6, false);
        add("v5_stream", 14, false);
        add("v5_spill", 14, false);
        add("v5_spout", 10, false);
        add("v5_bowl", 5, false);

    }
    private VoidRelics() {}
    private static void add(String id,int light,boolean solid){
        BLOCKS.put(id,new Relic(id,light,solid));
    }
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){
        GameRegistry.registerTileEntity(MotionTile.class,new ResourceLocation(NecroCraft.ID,"void_slider"));
        for(Relic r:BLOCKS.values()) e.getRegistry().register(r);
    }
    static IBlockState state(String id){return state(id,EnumFacing.SOUTH);}
    static IBlockState state(String id,EnumFacing dir){
        Relic r=BLOCKS.get(id);
        if(r==null)throw new IllegalArgumentException("Unregistered void fixture: "+id);
        return r.getDefaultState().withProperty(BlockHorizontal.FACING,dir);
    }
    static boolean has(String id){return BLOCKS.containsKey(id);}
    /** Non-ticking. The server still owns block placement and collision. */
    public static final class MotionTile extends TileEntity {
        public long born;
        @Override public boolean hasFastRenderer(){return true;}
        @Override public void onLoad(){super.onLoad();born=world.getTotalWorldTime();}
    }
    private static final class Relic extends BlockHorizontal {
        private final boolean solid,moving;
        Relic(String id,int light,boolean solid){
            super(Material.ROCK);
            this.solid=solid;
            moving=id.matches("v5_(bed|rim|stream|spill)|face_(rim|plate|rivet|lens|pupil|fang|seam|jade|depth)|weave_(spirit|veil|crest)");
            setRegistryName(NecroCraft.ID,id);
            setUnlocalizedName(NecroCraft.ID+"."+id);
            setBlockUnbreakable();
            setResistance(6000000F);
            setLightOpacity(solid?255:0);
            setLightLevel(light/15.0F);
            setDefaultState(blockState.getBaseState().withProperty(FACING,EnumFacing.SOUTH));
        }
        @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,FACING);}
        @Override public IBlockState getStateFromMeta(int m){return getDefaultState().withProperty(FACING,EnumFacing.getHorizontal(m & 3));}
        @Override public int getMetaFromState(IBlockState s){return s.getValue(FACING).getHorizontalIndex();}
        @Override public boolean isFullCube(IBlockState s){return solid;}
        @Override public boolean isOpaqueCube(IBlockState s){return solid;}
        @Override public boolean hasTileEntity(IBlockState s){return moving;}
        @Override public TileEntity createTileEntity(World w,IBlockState s){return moving?new MotionTile():null;}
        @Override public boolean canRenderInLayer(IBlockState s,BlockRenderLayer layer){
            return !moving && super.canRenderInLayer(s,layer);
        }
        @Override public boolean eventReceived(IBlockState s, World w, BlockPos p, int id, int arg){
            if(id>=191 && id<=195){
                if(w.isRemote) VoidSliderRenderer.begin(w,p,id,arg);
                return true;
            }
            return super.eventReceived(s,w,p,id,arg);
        }
        @Override public BlockRenderLayer getBlockLayer(){return solid?BlockRenderLayer.SOLID:BlockRenderLayer.CUTOUT;}
    }
}
