package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Collision geometry is independent of the decorative mesh. The old metro registry stays intact. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class MetroProps {
    static final PropertyBool LIT=PropertyBool.create("lit");
    static final Block BELL=new Control("bell",0,new AxisAlignedBB(.20,0,.2,.80,.83,.8)),
        LATCH=new Control("latch",0,new AxisAlignedBB(.20,0,.2,.80,.74,.8)),
        SIGNAL=new Control("signal",1,new AxisAlignedBB(.14,.08,.14,.86,.92,.86)),
        BRACE=new Control("brace",2,new AxisAlignedBB(.12,.12,.12,.88,.95,.88)),
        GRILLE=new Prop("grille",new AxisAlignedBB(0,0,.37,1,1,.63),true),
        SEAT=new Prop("seat",new AxisAlignedBB(.33,0,.07,1,.80,.93),true),
        POLE=new Prop("pole",new AxisAlignedBB(.44,0,.44,.56,1,.56),true),
        PANEL=new Prop("panel",new AxisAlignedBB(.82,.1,.04,1,.93,.96),false),
        CHAIN=new Prop("chain",new AxisAlignedBB(0,.61,.34,1,.98,.66),true);
    private static final Block[] BLOCKS={BELL,LATCH,SIGNAL,BRACE,GRILLE,SEAT,POLE,PANEL,CHAIN};

    static final SoundEvent RING=sound("metro_bell"), GATE=sound("metro_grille"),
        CLICK=sound("metro_click"), CRANK=sound("metro_tension"), SNAP=sound("metro_snap"), RATTLE=sound("metro_rattle");
    private static SoundEvent sound(String name){
        ResourceLocation id=new ResourceLocation(NecroCraft.ID,name);
        return new SoundEvent(id).setRegistryName(id);
    }
    private MetroProps(){}
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e){ e.getRegistry().registerAll(BLOCKS); }
    @SubscribeEvent public static void audio(RegistryEvent.Register<SoundEvent> e){
        e.getRegistry().registerAll(RING,GATE,CLICK,CRANK,SNAP,RATTLE);
    }

    private static class Prop extends Block {
        private final AxisAlignedBB shape;
        private final boolean collision;
        Prop(String name,AxisAlignedBB shape,boolean collision){
            super(Material.IRON);
            this.shape=shape;
            this.collision=collision;
            setRegistryName(NecroCraft.ID,"metro_new_"+name).setUnlocalizedName(NecroCraft.ID+".metro_new_"+name);
            setBlockUnbreakable();setResistance(6000000F);setLightOpacity(0);
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return shape;}
        @Nullable @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
            return collision?shape:NULL_AABB;
        }
        @Override public boolean isPassable(IBlockAccess w,BlockPos p){return !collision;}
        @Override public boolean isFullCube(IBlockState s){return false;}
        @Override public boolean isOpaqueCube(IBlockState s){return false;}
        @Override public BlockRenderLayer getBlockLayer(){return BlockRenderLayer.CUTOUT;}
    }

    private static final class Control extends Prop {
        private final int kind;
        Control(String name,int kind,AxisAlignedBB shape){
            super(name,shape,true);
            this.kind=kind;
            setDefaultState(blockState.getBaseState().withProperty(LIT,false));
        }
        @Override protected BlockStateContainer createBlockState(){return new BlockStateContainer(this,LIT);}
        @Override public IBlockState getStateFromMeta(int meta){return getDefaultState().withProperty(LIT,(meta&1)==1);}
        @Override public int getMetaFromState(IBlockState s){return s.getValue(LIT)?1:0;}
        @Override public int getLightValue(IBlockState s,IBlockAccess w,BlockPos p){
            return kind==1?13:s.getValue(LIT)?13:0;
        }
        @Override public boolean onBlockActivated(World w,BlockPos p,IBlockState s,EntityPlayer player,EnumHand hand,
                  EnumFacing face,float hitX,float hitY,float hitZ){
            if(this!=BELL&&this!=LATCH)return false;
            if(hand==EnumHand.MAIN_HAND && !w.isRemote)MetroEncounters.control(w,p,player,this==BELL);
            return true;
        }
    }

    static void lit(World w,BlockPos p,Block block,boolean lit){
        IBlockState state=w.getBlockState(p);
        if(state.getBlock()==block && state.getValue(LIT)!=lit)
            w.setBlockState(p,state.withProperty(LIT,lit),2);
    }
    static void audioAt(World w,BlockPos p,SoundEvent s,float volume,float pitch){
        w.playSound(null,p,s,SoundCategory.BLOCKS,volume,pitch);
    }
}
