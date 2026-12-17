package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class MetroBlocks {
    private static Block set(String name, boolean metal, int glow) {
        Block block = new Block(metal ? Material.IRON : Material.ROCK) {};
        block.setRegistryName(NecroCraft.ID,"metro_"+name).setUnlocalizedName(NecroCraft.ID+".metro_"+name)
                .setBlockUnbreakable().setResistance(6000000F).setLightLevel(glow / 15F);
        return block;
    }
    static final Block STEP=new Block(Material.ROCK) {
        private final AxisAlignedBB half=new AxisAlignedBB(0,0,0,1,.5,1);
        @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return half;}
        @Override public boolean isOpaqueCube(IBlockState s){return false;}
        @Override public boolean isFullCube(IBlockState s){return false;}
    }.setRegistryName(NecroCraft.ID,"metro_step").setUnlocalizedName(NecroCraft.ID+".metro_step")
        .setBlockUnbreakable().setResistance(6000000F);
    static final Block CONCRETE=set("concrete",false,0), TILE=set("tile",false,0),
            RIB=set("rib",true,0), PLATFORM=set("platform",false,0), EDGE=set("edge",false,0),
            BALLAST=set("ballast",false,0), TRACK=set("track",true,0), SHELL=set("shell",true,0),
            WINDOW=set("window",true,0), DOOR=set("door",true,0), VENT=set("vent",true,0),
            AMBER=set("amber",true,15), BLUE=set("blue",true,15), WAY=set("way",true,3),
            SIGN=set("sign",true,4), CAB=set("cab",true,0);
    private static final Block[] ALL={STEP,CONCRETE,TILE,RIB,PLATFORM,EDGE,BALLAST,TRACK,SHELL,WINDOW,DOOR,VENT,AMBER,BLUE,WAY,SIGN,CAB};
    private MetroBlocks() {}
    @SubscribeEvent public static void register(RegistryEvent.Register<Block> e) { e.getRegistry().registerAll(ALL); }
}
