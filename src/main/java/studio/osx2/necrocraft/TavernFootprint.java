package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Larger pieces retain their anchor IDs. Replaceable, invisible child cells supply physical selection/support. */
public final class TavernFootprint {
    private static final Map<String,Size> SIZES=new HashMap<>();
    static {
put("throne",new AxisAlignedBB(0.0,0.0,0.09375,1.0,1.90625,0.90625),"U");
        put("bed",new AxisAlignedBB(0.0625,0.0,-0.8125,0.9375,0.75,0.9375),"N");
        put("hay_bed",new AxisAlignedBB(0.0625,0.0,-0.75,0.9375,0.3125,0.925),"N");
        put("armor_stand",new AxisAlignedBB(0.125,0.0,0.1875,0.875,1.96875,0.8125),"U");
        put("training_dummy",new AxisAlignedBB(0.0625,0.0,0.1875,0.9375,1.96875,0.8125),"U");
        put("rug",new AxisAlignedBB(-0.9375,0.0,-0.9375,1.9375,0.065,1.0),"L R N LN RN");
        put("antlers",new AxisAlignedBB(-0.5625,0.0,0.3125,1.5625,1.53125,1.0),"L R U LU RU");
        put("wall_clock",new AxisAlignedBB(0.0625,0.0,0.6875,0.9375,1.5,1.0),"U");
        put("sign_mug",new AxisAlignedBB(0.375,0.0,-0.8125,0.625,1.4375,1.0),"N U NU");
        put("sign_sword",new AxisAlignedBB(0.3125,0.0,-0.8125,0.6875,1.4375,1.0),"N U NU");
        put("menu_board",new AxisAlignedBB(-0.3125,0.0,0.125,1.3125,1.5,0.9375),"L R U LU RU");
        put("shield_wall",new AxisAlignedBB(-0.625,0.0625,0.6875,1.625,1.4375,1.0),"L R U LU RU");
        put("quest_board",new AxisAlignedBB(-2.0,0.0,0.8125,3.0,3.0,1.0),"-2:0 -1:0 1:0 2:0 -2:1 -1:1 0:1 1:1 2:1 -2:2 -1:2 0:2 1:2 2:2");
        put("tapestry",new AxisAlignedBB(0.01875,-1.8125,0.75,0.98125,1.0,0.975),"D DD");
        put("shutters",new AxisAlignedBB(0.0,0.0,0.058,2.0,1.98125,1.0),"U R RU");
        put("wardrobe",new AxisAlignedBB(0.0,0.0,0.0625,2.0,1.925,0.875),"U R RU");
    }
    private static final class Size{
        final AxisAlignedBB box;final BlockPos[] cells;
        Size(AxisAlignedBB box,String list){
            this.box=box;
            String[] a=list.split(" ");
            cells=new BlockPos[a.length];
            for(int i=0;i<cells.length;i++){
                String s=a[i];
                int colon=s.indexOf(':');
                if(colon>0){cells[i]=new BlockPos(Integer.parseInt(s.substring(0,colon)),Integer.parseInt(s.substring(colon+1)),0);continue;}
                cells[i]=new BlockPos(s.contains("L")?-1:s.contains("R")?1:0,s.equals("DD")?-2:s.contains("D")?-1:s.contains("U")?1:0,s.contains("N")?-1:0);
            }
        }
        BlockPos at(BlockPos anchor,BlockPos q,EnumFacing face){
            return anchor.offset(face.rotateY(),q.getX()).up(q.getY()).offset(face,-q.getZ());
        }
    }
    private static void put(String shortName,AxisAlignedBB b,String cells){SIZES.put("tavern_"+shortName,new Size(b,cells));}
    static boolean isLargeName(String n){return SIZES.containsKey(n);}
    private static Size type(IBlockState s){return s.getBlock().getRegistryName()==null?null:SIZES.get(s.getBlock().getRegistryName().getResourcePath());}
    static boolean grand(IBlockState s,IBlockAccess w,BlockPos p){
        Size size=type(s);
        if(size==null)return false;
        EnumFacing f=s.getValue(BlockHorizontal.FACING);
        for(BlockPos q:size.cells)if(w.getBlockState(size.at(p,q,f)).getBlock()!=TavernFurniture.EXTENSION)return false;
        return true;
    }
    static AxisAlignedBB bounds(IBlockState s,IBlockAccess w,BlockPos p){
        Size a=type(s);
        return a!=null&&grand(s,w,p)?TavernFurniture.Piece.rotate(a.box,s.getValue(BlockHorizontal.FACING)):null;
    }
    static AxisAlignedBB clip(AxisAlignedBB b){
        return new AxisAlignedBB(Math.max(0,b.minX),Math.max(0,b.minY),Math.max(0,b.minZ),Math.min(1,b.maxX),Math.min(1,b.maxY),Math.min(1,b.maxZ));
    }
    private static boolean room(World w,BlockPos p,IBlockState s){
        Size size=type(s);if(size==null)return true;
        EnumFacing f=s.getValue(BlockHorizontal.FACING);
        for(BlockPos q:size.cells){
            BlockPos at=size.at(p,q,f);
            if(at.getY()<=0||at.getY()>=255||!w.isBlockLoaded(at)||!w.isAirBlock(at)
                ||!w.getWorldBorder().contains(at)||!w.checkNoEntityCollision(new AxisAlignedBB(at)))return false;
        }
        return true;
    }
    static boolean grow(World w,BlockPos p,IBlockState s){
        Size size=type(s);if(size==null)return true;
        if(!room(w,p,s))return false;
        if(w.isRemote)return true;
        EnumFacing f=s.getValue(BlockHorizontal.FACING);
        List<BlockPos> made=new ArrayList<>();
        for(BlockPos q:size.cells){
            BlockPos at=size.at(p,q,f);
            if(!w.setBlockState(at,TavernFurniture.EXTENSION.getDefaultState(),2)){
                for(BlockPos a:made)w.setBlockToAir(a);
                return false;
            }
            AnchorLink link=(AnchorLink)w.getTileEntity(at);
            link.anchor=p;
            link.parent=s.getBlock();
            link.markDirty();
            IBlockState b=w.getBlockState(at);
            w.notifyBlockUpdate(at,b,b,3);
            made.add(at);
        }
        w.markBlockRangeForRenderUpdate(p.add(-2,-2,-2),p.add(2,2,2));
        w.notifyBlockUpdate(p,s,s,3);
        return true;
    }
    static void clear(World w,BlockPos p,IBlockState s){
        Size size=type(s);if(size==null)return;
        for(BlockPos q:size.cells){
            BlockPos at=size.at(p,q,s.getValue(BlockHorizontal.FACING));
            if(!w.isBlockLoaded(at))continue;
            TileEntity e=w.getTileEntity(at);
            if(e instanceof AnchorLink && p.equals(((AnchorLink)e).anchor))w.setBlockToAir(at);
        }
    }
    static final class FurnitureItem extends ItemBlock{
        FurnitureItem(Block b){super(b);}
        @Override public boolean placeBlockAt(ItemStack stack,EntityPlayer a,World w,BlockPos p,EnumFacing side,float x,float y,float z,IBlockState s){
            if(!room(w,p,s))return false;
            if(type(s)!=null){
                EnumFacing face=s.getValue(BlockHorizontal.FACING);
                if(getBlock()==TavernFurniture.SHUTTERS && !w.getBlockState(p.offset(face.getOpposite())).getMaterial().blocksMovement())return false;
                for(BlockPos q:type(s).cells){
                    BlockPos cell=type(s).at(p,q,face);
                    if(!a.canPlayerEdit(cell,side,stack)||!w.isBlockModifiable(a,cell))return false;
                }
            }
            if(!super.placeBlockAt(stack,a,w,p,side,x,y,z,s))return false;
            grow(w,p,w.getBlockState(p)); // if a protection event changes a child, keep the already-paid compact piece.
            return true;
        }
    }
    public static final class AnchorLink extends TileEntity{
        BlockPos anchor;
        Block parent;
        @Override public NBTTagCompound writeToNBT(NBTTagCompound n){super.writeToNBT(n);if(anchor!=null&&parent!=null){n.setLong("Anchor",anchor.toLong());n.setString("Parent",parent.getRegistryName().toString());}return n;}
        @Override public void readFromNBT(NBTTagCompound n){super.readFromNBT(n);anchor=n.hasKey("Anchor")?BlockPos.fromLong(n.getLong("Anchor")):null;parent=n.hasKey("Parent")?Block.getBlockFromName(n.getString("Parent")):null;}
        @Override public SPacketUpdateTileEntity getUpdatePacket(){return new SPacketUpdateTileEntity(pos,0,getUpdateTag());}
        @Override public NBTTagCompound getUpdateTag(){return writeToNBT(new NBTTagCompound());}
        @Override public void onDataPacket(NetworkManager m,SPacketUpdateTileEntity p){readFromNBT(p.getNbtCompound());}
    }
    static final class Extension extends Block{
        Extension(){super(Material.ROCK);setRegistryName(NecroCraft.ID,"tavern_furniture_extension");setHardness(1);setLightOpacity(0);}
        @Override public boolean hasTileEntity(IBlockState s){return true;}
        @Override public TileEntity createTileEntity(World w,IBlockState s){return new AnchorLink();}
        @Override public boolean isOpaqueCube(IBlockState s){return false;}
        @Override public boolean isFullCube(IBlockState s){return false;}
        @Override public EnumBlockRenderType getRenderType(IBlockState s){return EnumBlockRenderType.INVISIBLE;}
        private AnchorLink link(IBlockAccess w,BlockPos p){
            TileEntity e=w.getTileEntity(p);
            if(!(e instanceof AnchorLink)||((AnchorLink)e).anchor==null)return null;
            AnchorLink l=(AnchorLink)e;
            return w.getBlockState(l.anchor).getBlock()==l.parent?l:null;
        }
        private AxisAlignedBB box(IBlockAccess w,BlockPos p,AnchorLink l,boolean physical){
            if(l==null)return NULL_AABB;
            IBlockState a=w.getBlockState(l.anchor);
            AxisAlignedBB b=TavernFootprint.bounds(a,w,l.anchor);
            if(b==null)return NULL_AABB;
            if(physical && (!((TavernFurniture.Piece)l.parent).def.collides || l.parent==TavernFurniture.THRONE))return NULL_AABB;
            return clip(b.offset(l.anchor.subtract(p)));
        }
        @Override public AxisAlignedBB getBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){
            AxisAlignedBB a=box(w,p,link(w,p),false);return a==null?FULL_BLOCK_AABB:a;
        }
        @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState s,IBlockAccess w,BlockPos p){return box(w,p,link(w,p),true);}
        @Override public boolean onBlockActivated(World w,BlockPos p,IBlockState s,EntityPlayer a,EnumHand hand,EnumFacing side,float x,float y,float z){
            AnchorLink l=link(w,p);
            return l!=null&&l.parent.onBlockActivated(w,l.anchor,w.getBlockState(l.anchor),a,hand,side,x,y,z);
        }
        @Override public void onBlockClicked(World w,BlockPos p,EntityPlayer a){AnchorLink l=link(w,p);if(l!=null)l.parent.onBlockClicked(w,l.anchor,a);}
        @Override public boolean removedByPlayer(IBlockState s, World w, BlockPos p, EntityPlayer a, boolean harvest){
            if(w.isRemote)return true;
            AnchorLink l=link(w,p);
            if(l!=null){
                if(!w.isBlockModifiable(a,l.anchor))return false;
                return w.destroyBlock(l.anchor,!a.isCreative());
            }
            return w.setBlockToAir(p);
        }
        @Override public int quantityDropped(java.util.Random r){return 0;}
    }
}
