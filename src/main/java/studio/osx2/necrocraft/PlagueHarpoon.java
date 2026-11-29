package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** A rescue line anchored only to the rim of the same Plague arena. No attacks or target pulling. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class PlagueHarpoon extends Item {
    private static final String WOOD_KEY="HarpoonWood";
    private static final String[] WOODS={"oak","spruce","birch","jungle","acacia","dark_oak"};
    static final double RANGE=12;
    public static final int TICKS=18;
    private static final Map<EntityPlayerMP,Pull> PULLS=new WeakHashMap<>();

    PlagueHarpoon() { setMaxStackSize(1); setMaxDamage(48); setCreativeTab(CreativeTabs.TOOLS); }

    public static int wood(ItemStack stack) {
        NBTTagCompound tag=stack.getTagCompound();
        int wood=tag==null ? 0 : tag.getInteger(WOOD_KEY);
        return wood>=0 && wood<WOODS.length ? wood : 0;
    }

    @Override public void getSubItems(CreativeTabs tab,NonNullList<ItemStack> items) {
        if (!isInCreativeTab(tab)) return;
        for (int i=0;i<WOODS.length;i++) {
            ItemStack stack=new ItemStack(this);
            if (i!=0) {
                NBTTagCompound tag=new NBTTagCompound();
                tag.setInteger(WOOD_KEY,i);
                stack.setTagCompound(tag);
            }
            items.add(stack);
        }
    }

    @Override public String getUnlocalizedName(ItemStack stack) {
        int wood=wood(stack);
        return wood==0 ? super.getUnlocalizedName(stack) : super.getUnlocalizedName(stack)+"_"+WOODS[wood];
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World world,EntityPlayer user,EnumHand hand) {
        ItemStack held=user.getHeldItem(hand);
        if (world.isRemote) return new ActionResult<>(EnumActionResult.SUCCESS,held);
        if (!(user instanceof EntityPlayerMP) || user.getCooldownTracker().hasCooldown(this))
            return new ActionResult<>(EnumActionResult.PASS,held);
        EntityPlayerMP player=(EntityPlayerMP)user;
        if (!cast(player,hand,held)) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.harpoon.anchor"),true);
            return new ActionResult<>(EnumActionResult.FAIL,held);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS,held);
    }

    private boolean cast(EntityPlayerMP player,EnumHand hand,ItemStack held) {
        if (!canPull(player) || PULLS.containsKey(player)) return false;
        WorldServer world=player.getServerWorld();
        BlockPos feet=player.getPosition();
        PlagueArena arena=null;
        for (QueenDungeons.Site site:QueenDungeons.sites(world)) {
            if (site.plagueArena!=null && site.plagueArena.pit(feet)) { arena=site.plagueArena; break; }
        }
        if (arena==null || player.posY>=arena.home.getY()) return false;
        BlockPos acid=new BlockPos(feet.getX(),arena.home.getY()-PlagueArena.FLOOR,feet.getZ());
        if (world.getBlockState(acid).getBlock()!=LairDecor.PLAGUE_PIT) return false;
        Vec3d eyes=player.getPositionEyes(1);
        RayTraceResult hit=world.rayTraceBlocks(eyes,eyes.add(player.getLook(1).scale(RANGE)),false,true,false);
        if (hit==null || hit.typeOfHit!=RayTraceResult.Type.BLOCK) return false;
        BlockPos anchor=hit.getBlockPos();
        if (!arena.anchor(anchor) || world.getBlockState(anchor).getBlock()!=LairDecor.HARPOON_ANCHOR) return false;
        Vec3d start=player.getPositionVector(), goal=new Vec3d(anchor).addVector(.5,1.02,.5);
        int flight=Math.max(2,Math.min(5,(int)Math.ceil(hit.hitVec.distanceTo(eyes)/2.5)));
        Pull pull=new Pull(world,hand,held,anchor,hit.hitVec,start,goal,flight);
        Vec3d prev=start;
        for (int tick=1;tick<=TICKS;tick++) {
            Vec3d next=point(start,goal,tick);
            if (!clear(player,world,start,prev,next)) return false;
            prev=next;
        }
        PULLS.put(player,pull);
        player.getCooldownTracker().setCooldown(this,240);
        world.playSound(null,feet,SoundEvents.ENTITY_ARROW_SHOOT,SoundCategory.PLAYERS,.6F,.74F);
        BestiaryProgressNetwork.harpoon(player,hand,hit.hitVec,flight);
        return true;
    }

    static Vec3d point(Vec3d start,Vec3d goal,int tick) {
        double t=(double)tick/TICKS;
        double slide=PlagueArena.ease((t-.33)/.57);
        double crest=goal.y+.47;
        double y=t<.40 ? start.y+(crest-start.y)*PlagueArena.ease(t/.40)
                : crest+(goal.y-crest)*PlagueArena.ease((t-.78)/.22);
        return new Vec3d(start.x+(goal.x-start.x)*slide,y,start.z+(goal.z-start.z)*slide);
    }

    private static boolean canPull(EntityPlayerMP p) {
        return p.isEntityAlive() && !p.isSpectator() && !p.isElytraFlying() && !p.capabilities.isFlying && QueenGrapple.available(p);
    }

    private static boolean clear(EntityPlayerMP p,WorldServer world,Vec3d origin,Vec3d from,Vec3d to) {
        AxisAlignedBB box=p.getEntityBoundingBox();
        Vec3d a=from.subtract(origin), b=to.subtract(origin);
        AxisAlignedBB swept=box.offset(a.x,a.y,a.z).union(box.offset(b.x,b.y,b.z));
        return Servants.hasRoom(p,world,swept);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p=(EntityPlayerMP)event.player;
        Pull pull=PULLS.get(p);
        if (pull==null) return;
        Vec3d actual=p.getPositionVector();
        if (!canPull(p) || p.world!=pull.world || p.getHeldItem(pull.hand)!=pull.stack
                || pull.world.getBlockState(pull.anchor).getBlock()!=LairDecor.HARPOON_ANCHOR
                || actual.squareDistanceTo(pull.last)>1) {
            cancel(p,pull); return;
        }
        if (pull.delay>0) {
            if (--pull.delay==0) pull.world.playSound(null,pull.anchor,SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,SoundCategory.PLAYERS,.75F,1.45F);
            return;
        }
        Vec3d next=point(pull.start,pull.goal,++pull.tick);
        if (!clear(p,pull.world,actual,actual,next)) { cancel(p,pull); return; }
        p.motionX=p.motionY=p.motionZ=0;
        p.velocityChanged=true;
        p.setPositionAndUpdate(next.x,next.y,next.z);
        p.fallDistance=0;
        pull.last=next;
        if (pull.tick==TICKS) {
            PULLS.remove(p);
            pull.stack.damageItem(1,p);
        }
    }

    private static void cancel(EntityPlayerMP p,Pull pull) {
        PULLS.remove(p);
        if (p.world==pull.world) BestiaryProgressNetwork.harpoon(p,pull.hand,pull.hit,0);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { PULLS.remove(event.player); }
    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { PULLS.remove(event.player); }

    private static final class Pull {
        final WorldServer world;
        final EnumHand hand;
        final ItemStack stack;
        final BlockPos anchor;
        final Vec3d hit,start,goal;
        Vec3d last;
        int tick,delay;
        Pull(WorldServer world,EnumHand hand,ItemStack stack,BlockPos anchor,Vec3d hit,Vec3d start,Vec3d goal,int delay) {
            this.world=world; this.hand=hand; this.stack=stack; this.anchor=anchor;
            this.hit=hit; this.start=start; this.last=start; this.goal=goal; this.delay=delay;
        }
    }
}
