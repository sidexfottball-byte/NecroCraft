package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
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
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;

/** Pulls the player toward a block hit by the harpoon. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class PlagueHarpoon extends Item {
    private static final String WOOD_KEY="HarpoonWood";
    private static final String[] WOODS={"oak","spruce","birch","jungle","acacia","dark_oak"};
    public static final int TICKS=18;
    private static final int FLIGHT_TICKS=1;
    private static final double PULL_STEP=.75;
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
        return new ActionResult<>(request(world,hand),user.getHeldItem(hand));
    }

    @Override public EnumActionResult onItemUseFirst(EntityPlayer user,World world,BlockPos pos,EnumFacing side,
                                                    float hitX,float hitY,float hitZ,EnumHand hand) {
        return request(world,hand);
    }

    private static EnumActionResult request(World world,EnumHand hand) {
        if (world.isRemote) BestiaryProgressNetwork.requestHarpoon(hand);
        return EnumActionResult.SUCCESS;
    }

    static void fire(EntityPlayerMP player,EnumHand hand) {
        ItemStack held=player.getHeldItem(hand);
        if (!(held.getItem() instanceof PlagueHarpoon) || !canPull(player)) return;
        if (!cast(player,hand,held)) {
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.harpoon.anchor"),true);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!dizzyQueen(event.getTarget())) fireThroughEntity(event);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!dizzyQueen(event.getTarget())) fireThroughEntity(event);
    }

    private static boolean dizzyQueen(Entity target) {
        return target instanceof EntitySpiderQueen && ((EntitySpiderQueen) target).tamingInteraction();
    }

    private static void fireThroughEntity(PlayerInteractEvent event) {
        if (!(event.getItemStack().getItem() instanceof PlagueHarpoon)) return;
        event.setCancellationResult(request(event.getWorld(),event.getHand()));
        event.setCanceled(true);
    }

    private static boolean cast(EntityPlayerMP player,EnumHand hand,ItemStack held) {
        WorldServer world=player.getServerWorld();
        Vec3d eyes=player.getPositionEyes(1);
        RayTraceResult hit=traceLoadedBlocks(world,eyes,player.getLook(1));
        if (hit==null || hit.typeOfHit!=RayTraceResult.Type.BLOCK || hit.sideHit==null) return false;
        BlockPos anchor=hit.getBlockPos();
        Block block=world.getBlockState(anchor).getBlock();
        Pull prior=PULLS.get(player);
        if (prior!=null && prior.stack==held && prior.anchor.equals(anchor) && prior.hit.squareDistanceTo(hit.hitVec)<.36) return true;
        Vec3d start=player.getPositionVector();
        Vec3d goal=new Vec3d(anchor).addVector(.5,1.02,.5);
        // Keep the lift over the edge when escaping the pit via a ring.
        boolean climb=block==LairDecor.HARPOON_ANCHOR && start.y<anchor.getY()
                && goal.equals(reachableLedge(player,world,start,goal));
        if (!climb) goal=faceGoal(player,hit);
        int duration=pullDuration(start.distanceTo(goal),climb);
        if (prior!=null) {
            end(player,prior);
            if (held.isEmpty()) return false;
        }
        Pull pull=new Pull(world,hand,held,anchor,block,hit.hitVec,start,goal,duration,climb);
        PULLS.put(player,pull);
        QueenGrapple.cancelThrow(player);
        world.playSound(null,player.getPosition(),SoundEvents.ENTITY_ARROW_SHOOT,SoundCategory.PLAYERS,.6F,.74F);
        BestiaryProgressNetwork.harpoon(player,hand,hit.hitVec,FLIGHT_TICKS,duration,start,goal,climb);
        return true;
    }

    @javax.annotation.Nullable
    private static RayTraceResult traceLoadedBlocks(World world, Vec3d from, Vec3d look) {
        int x=MathHelper.floor(from.x), y=MathHelper.floor(from.y), z=MathHelper.floor(from.z);
        int sx=step(look.x), sy=step(look.y), sz=step(look.z);
        if (sx==0 && sy==0 && sz==0) return null;
        double tx=boundary(from.x,x,look.x,sx), ty=boundary(from.y,y,look.y,sy), tz=boundary(from.z,z,look.z,sz);
        double dx=sx==0 ? Double.POSITIVE_INFINITY : Math.abs(1/look.x);
        double dy=sy==0 ? Double.POSITIVE_INFINITY : Math.abs(1/look.y);
        double dz=sz==0 ? Double.POSITIVE_INFINITY : Math.abs(1/look.z);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        // Walk one cell at a time so long shots never generate or read unloaded chunks.
        while (y>=0 && y<world.getHeight()) {
            pos.setPos(x,y,z);
            if (!world.getWorldBorder().contains(pos) || !world.isBlockLoaded(pos,false)) return null;
            double exit=Math.min(tx,Math.min(ty,tz));
            IBlockState state=world.getBlockState(pos);
            if (state.getBlock().canCollideCheck(state,false)) {
                RayTraceResult hit=state.collisionRayTrace(world,pos.toImmutable(),from,from.add(look.scale(exit+1e-5)));
                if (hit!=null) return hit;
            }
            if (tx==exit) { x+=sx; tx+=dx; }
            if (ty==exit) { y+=sy; ty+=dy; }
            if (tz==exit) { z+=sz; tz+=dz; }
        }
        return null;
    }

    private static int step(double component) {
        return Math.abs(component)<1e-8 ? 0 : component>0 ? 1 : -1;
    }

    private static double boundary(double origin,int cell,double component,int step) {
        return step==0 ? Double.POSITIVE_INFINITY : (cell+(step>0 ? 1 : 0)-origin)/component;
    }

    private static Vec3d faceGoal(EntityPlayerMP player,RayTraceResult hit) {
        AxisAlignedBB bounds=player.getEntityBoundingBox();
        double height=bounds.maxY-bounds.minY;
        double offset=(bounds.maxX-bounds.minX)/2+.12;
        if (hit.sideHit==EnumFacing.UP) return hit.hitVec.addVector(0,.05,0);
        if (hit.sideHit==EnumFacing.DOWN) return hit.hitVec.addVector(0,-height-.05,0);
        Vec3i normal=hit.sideHit.getDirectionVec();
        return hit.hitVec.addVector(normal.getX()*offset,-height/2,normal.getZ()*offset);
    }

    private static Vec3d reachableLedge(EntityPlayerMP player,WorldServer world,Vec3d start,Vec3d goal) {
        Vec3d previous=start;
        for (int tick=1;tick<=TICKS;tick++) {
            Vec3d next=point(start,goal,tick);
            if (!next.equals(reachableStep(player,world,start,previous,next))) return previous;
            previous=next;
        }
        return goal;
    }

    static Vec3d point(Vec3d start,Vec3d goal,int tick) {
        return pullPoint(start,goal,true,tick,TICKS);
    }

    static int pullDuration(double distance,boolean climb) {
        return Math.max(climb ? 9 : 5,MathHelper.ceil(distance/(climb ? 1.15 : 1.75)));
    }

    public static Vec3d pullPoint(Vec3d start,Vec3d goal,boolean climb,int tick,int duration) {
        double progress=MathHelper.clamp(tick/(double)duration,0,1);
        if (progress==0) return start;
        if (progress==1) return goal;
        if (climb) return ledgePoint(start,goal,progress);
        double remaining=1-progress;
        return start.add(goal.subtract(start).scale(1-remaining*remaining));
    }

    private static Vec3d ledgePoint(Vec3d start,Vec3d goal,double t) {
        double slide=PlagueArena.ease((t-.33)/.57);
        double crest=goal.y+.47;
        double y=t<.40 ? start.y+(crest-start.y)*PlagueArena.ease(t/.40)
                : crest+(goal.y-crest)*PlagueArena.ease((t-.78)/.22);
        return new Vec3d(start.x+(goal.x-start.x)*slide,y,start.z+(goal.z-start.z)*slide);
    }

    private static boolean canPull(EntityPlayerMP p) {
        return p.isEntityAlive() && !p.isSpectator() && !p.isRiding() && !p.isElytraFlying()
                && !p.capabilities.isFlying && QueenGrapple.harpoonAvailable(p);
    }

    public static Vec3d reachableStep(EntityPlayer p,World world,Vec3d actual,Vec3d from,Vec3d to) {
        Vec3d delta=to.subtract(from);
        int steps=Math.max(1,MathHelper.ceil(delta.lengthVector()/PULL_STEP));
        Vec3d start=from.subtract(actual);
        AxisAlignedBB body=p.getEntityBoundingBox().offset(start.x,start.y,start.z);
        WorldBorder border=world.getWorldBorder();
        Vec3d last=from;
        for (int i=1;i<=steps;i++) {
            Vec3d next=i==steps ? to : from.add(delta.scale(i/(double)steps));
            Vec3d move=next.subtract(last);
            AxisAlignedBB swept=body.expand(move.x,move.y,move.z);
            if (swept.minY<0 || swept.maxY>world.getHeight()
                    || swept.minX<border.minX() || swept.maxX>border.maxX()
                    || swept.minZ<border.minZ() || swept.maxZ>border.maxZ()
                    || !world.isAreaLoaded(new BlockPos(swept.minX,swept.minY,swept.minZ),new BlockPos(swept.maxX,swept.maxY,swept.maxZ),false)
                    || !world.getCollisionBoxes(null,swept).isEmpty()) return last;
            body=body.offset(move.x,move.y,move.z);
            last=next;
        }
        return last;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p=(EntityPlayerMP)event.player;
        Pull pull=PULLS.get(p);
        if (pull==null) return;
        Vec3d actual=p.getPositionVector();
        if (!canPull(p) || p.world!=pull.world || p.getHeldItem(pull.hand)!=pull.stack
                || !pull.world.isBlockLoaded(pull.anchor)
                || pull.world.getBlockState(pull.anchor).getBlock()!=pull.block
                || actual.squareDistanceTo(pull.last)>16*16) {
            end(p,pull); return;
        }
        if (pull.delay>0 && --pull.delay==0)
            pull.world.playSound(null,pull.anchor,SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,SoundCategory.PLAYERS,.75F,1.45F);
        Vec3d next=pullPoint(pull.start,pull.goal,pull.climb,++pull.tick,pull.duration);
        Vec3d safe=reachableStep(p,pull.world,actual,pull.last,next);
        Vec3d step=safe.subtract(pull.last);
        // The local player uses this same curve before sending its normal movement packet.
        // Keep the server's movement allowance without replacing the client's velocity each tick.
        p.motionX=step.x;
        p.motionY=step.y;
        p.motionZ=step.z;
        if (step.lengthSquared()>1e-7) pull.moved=true;
        pull.last=safe;
        p.fallDistance=0;
        boolean blocked=!next.equals(safe);
        if (blocked || pull.tick>=pull.duration) end(p,pull,blocked);
    }

    private static void end(EntityPlayerMP p,Pull pull) {
        end(p,pull,true);
    }

    private static void end(EntityPlayerMP p,Pull pull,boolean cancel) {
        PULLS.remove(p);
        if (pull.moved) pull.stack.damageItem(1,p);
        if (cancel && p.world==pull.world) BestiaryProgressNetwork.harpoon(p,pull.hand,pull.hit,0,0,null,null,false);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { PULLS.remove(event.player); }
    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { PULLS.remove(event.player); }

    private static final class Pull {
        final WorldServer world;
        final EnumHand hand;
        final ItemStack stack;
        final BlockPos anchor;
        final Block block;
        final Vec3d hit,start,goal;
        final boolean climb;
        final int duration;
        Vec3d last;
        int tick,delay=FLIGHT_TICKS;
        boolean moved;
        Pull(WorldServer world,EnumHand hand,ItemStack stack,BlockPos anchor,Block block,Vec3d hit,Vec3d start,Vec3d goal,int duration,
             boolean climb) {
            this.world=world; this.hand=hand; this.stack=stack; this.anchor=anchor; this.block=block; this.climb=climb;
            this.hit=hit; this.start=start; this.goal=goal; this.duration=duration; this.last=start;
        }
    }
}
