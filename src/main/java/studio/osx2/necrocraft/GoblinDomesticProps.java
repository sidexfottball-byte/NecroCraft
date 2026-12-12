package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockStem;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinDomesticProps {
    private static final String STATE="NecroDomesticProp";
    private static final long DRY_TICKS=60*20;
    public static final Item RATION=new ItemFood(4,.45F,false).setRegistryName(NecroCraft.ID,"goblin_ration")
            .setUnlocalizedName(NecroCraft.ID+".goblin_ration").setCreativeTab(CreativeTabs.FOOD);
    private GoblinDomesticProps() {}
    @SubscribeEvent public static void register(RegistryEvent.Register<Item> ev) {ev.getRegistry().register(RATION);}

    static boolean handles(int k) {return k==EntityGoblinProp.RACK || k==EntityGoblinProp.LOOT || k==EntityGoblinProp.SCARECROW;}
    private static boolean holds(int k) {return k==EntityGoblinProp.RACK || k==EntityGoblinProp.LOOT;}
    private static NBTTagCompound state(EntityGoblinProp p) {return p.getEntityData().getCompoundTag(STATE);}
    private static ItemStack stored(NBTTagCompound d) {return new ItemStack(d.getCompoundTag("Stack"));}
    private static boolean owner(NBTTagCompound d,EntityPlayer p) {return !d.hasUniqueId("Owner") || d.getUniqueId("Owner").equals(p.getUniqueID());}
    private static boolean dryable(ItemStack s) {
        Item i=s.getItem();
        return i==Items.BEEF || i==Items.PORKCHOP || i==Items.MUTTON || i==Items.CHICKEN || i==Items.RABBIT || i==Items.ROTTEN_FLESH;
    }
    private static ItemStack output(EntityGoblinProp p,NBTTagCompound d,ItemStack saved) {
        if(p.kind()==EntityGoblinProp.RACK && !saved.isEmpty() && dryable(saved)
                && d.getLong("FinishAt")>0 && p.world.getTotalWorldTime()>=d.getLong("FinishAt"))
            return new ItemStack(RATION,saved.getCount());
        return saved;
    }
    private static void hint(EntityPlayer p,String key,Object... values) {
        GoblinFurnishingUses.message(p,"domestic."+key,values);
    }
    private static void refresh(EntityGoblinProp p) {
        NBTTagCompound d=state(p);
        ItemStack s=output(p,d,stored(d));
        ItemStack visual=s.isEmpty()?ItemStack.EMPTY:new ItemStack(s.getItem(),1,s.getMetadata());
        if (!ItemStack.areItemStacksEqual(p.domesticDisplay(),visual)) p.setDomesticDisplay(visual);
    }
    private static void put(EntityGoblinProp p,EntityPlayer who,ItemStack hand) {
        ItemStack in=hand.copy();
        // The rack takes the whole stack in the hand at once (up to 64); the loot pile keeps one thing.
        int count=p.kind()==EntityGoblinProp.RACK?Math.min(64,hand.getCount()):1;
        in.setCount(count);
        NBTTagCompound d=new NBTTagCompound();
        d.setTag("Stack",in.writeToNBT(new NBTTagCompound()));
        d.setUniqueId("Owner",who.getUniqueID());
        if (p.kind()==EntityGoblinProp.RACK) d.setLong("FinishAt",p.world.getTotalWorldTime()+DRY_TICKS);
        hand.shrink(count);
        p.getEntityData().setTag(STATE,d);
        refresh(p);
    }
    private static void clear(EntityGoblinProp p) {p.getEntityData().removeTag(STATE);p.setDomesticDisplay(ItemStack.EMPTY);}
    static boolean interact(EntityGoblinProp p,EntityPlayer who) {
        if(who.isSpectator()) return false;
        if(p.world.isRemote) return true;
        if(p.kind()==EntityGoblinProp.SCARECROW) {
            hint(who,hasCrops(p)?"scarecrow.active":"scarecrow.idle");
            return true;
        }
        final boolean rack=p.kind()==EntityGoblinProp.RACK;
        ItemStack hand=who.getHeldItemMainhand();
        NBTTagCompound d=state(p);
        ItemStack saved=stored(d);
        if (!p.world.isBlockModifiable(who,p.getPosition()) || !who.canPlayerEdit(p.getPosition(),EnumFacing.UP,hand)) return true;
        if (saved.isEmpty()) {
            if(rack && !dryable(hand)){hint(who,"rack.empty");return true;}
            if(!rack && hand.isEmpty()){hint(who,"loot.empty");return true;}
            put(p,who,hand);
            hint(who,rack?"rack.started":"loot.put");
            return true;
        }
        if(!owner(d,who)){hint(who,"occupied");return true;}
        if(!hand.isEmpty()){hint(who,"use_empty_hand");return true;}
        long left=Math.max(0,d.getLong("FinishAt")-p.world.getTotalWorldTime());
        if(rack && left>0 && !who.isSneaking()){hint(who,"rack.wait",(left+19)/20);return true;}
        ItemStack out=output(p,d,saved);
        clear(p);
        GoblinFurnishingUses.giveOrDrop(who,out);
        hint(who,!rack?"loot.take":left>0?"rack.cancel":"rack.ready");
        return true;
    }
    static boolean mayBreak(EntityGoblinProp p,EntityPlayer who) {
        if(!holds(p.kind())) return true;
        NBTTagCompound d=state(p);
        if(stored(d).isEmpty() || owner(d,who) || who.isCreative()) return true;
        hint(who,"occupied");
        return false;
    }
    static void dropContents(EntityGoblinProp p) {
        if(p.world.isRemote || !holds(p.kind())) return;
        NBTTagCompound d=state(p);
        ItemStack saved=output(p,d,stored(d));
        clear(p);
        if(!saved.isEmpty()) p.entityDropItem(saved,.2F);
    }
    static void tick(EntityGoblinProp p) {
        if(p.world.isRemote || !handles(p.kind()) || p.ticksExisted%20!=1) return;
        if(holds(p.kind())){refresh(p);return;}
        BlockPos at=p.getPosition();
        Vec3d center=new Vec3d(p.posX,p.posY,p.posZ);
        int n=0;
        boolean checked=false;
        for(EntityRabbit r:p.world.getEntitiesWithinAABB(EntityRabbit.class,p.getEntityBoundingBox().grow(5,1,5),EntityRabbit::isEntityAlive)) {
            double dist=r.getDistanceSq(p.posX,r.posY,p.posZ);
            if(dist>25 || Math.abs(r.posY-p.posY)>2 || ++n>8) continue;
            if(!checked && !hasCrops(p)) return;
            checked=true;
            Vec3d goal=RandomPositionGenerator.findRandomTargetBlockAwayFrom(r,7,2,center);
            if(goal!=null && new Vec3d(goal.x,p.posY,goal.z).squareDistanceTo(center)>dist+1)
                r.getNavigator().tryMoveToXYZ(goal.x,goal.y,goal.z,1.15D);
        }
    }
    private static boolean hasCrops(EntityGoblinProp p) {
        World w=p.world;BlockPos at=p.getPosition();
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            if(x*x+z*z>16) continue;
            for(int y=-1;y<=1;y++) {
                BlockPos bp=at.add(x,y,z);
                if(!w.isBlockLoaded(bp,false))continue;
                Block b=w.getBlockState(bp).getBlock();
                if(b instanceof BlockCrops || b instanceof BlockStem || b==Blocks.NETHER_WART)return true;
            }
        }
        return false;
    }
}
