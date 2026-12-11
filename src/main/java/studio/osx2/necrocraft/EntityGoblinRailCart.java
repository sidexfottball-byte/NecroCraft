package studio.osx2.necrocraft;

import net.minecraft.block.BlockRailBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityMinecartChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** A nine-slot goblin furnishing moving on the vanilla rail path. */
public final class EntityGoblinRailCart extends EntityMinecartChest {
    private static final int PUSH_TICKS = 120;
    private static final double MIN_SPEED = .22;
    private int rolling;
    private long nextUse;

    public EntityGoblinRailCart(World world) { super(world); }

    static EntityGoblinRailCart at(World world, BlockPos rail, float yaw) {
        EntityGoblinRailCart cart = new EntityGoblinRailCart(world);
        cart.setLocationAndAngles(rail.getX() + .5, rail.getY() + .0625, rail.getZ() + .5, yaw, 0);
        Vec3d point = cart.getPos(cart.posX,cart.posY,cart.posZ);
        if (point != null) cart.setPosition(point.x,point.y,point.z);
        return cart;
    }

    static boolean onRail(World world, BlockPos pos) {
        return world.isBlockLoaded(pos) && BlockRailBase.isRailBlock(world.getBlockState(pos));
    }

    static boolean occupied(World world, BlockPos rail, Entity except) {
        AxisAlignedBB space = new AxisAlignedBB(rail).grow(.02,.12,.02);
        return !world.getEntitiesWithinAABB(Entity.class, space, e -> e != except &&
                (e instanceof EntityMinecart || e instanceof EntityGoblinProp && ((EntityGoblinProp)e).kind() == EntityGoblinProp.ORE_CART)).isEmpty();
    }

    @Override public int getSizeInventory() { return 9; }
    @Override public ITextComponent getDisplayName() { return new TextComponentTranslation(GoblinFurnishingUses.KEY + "inventory.cart"); }
    @Override public boolean canBePushed() { return false; }
    @Override public void applyEntityCollision(Entity other) { }
    @Override public float getMaxCartSpeedOnRail() { return .29F; }
    @Override public ItemStack getCartItem() { return new ItemStack(GoblinDecor.PROP,1,EntityGoblinProp.ORE_CART); }
    @Override public ItemStack getPickedResult(RayTraceResult hit) { return getCartItem(); }

    @Override public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || isDead || player.isSpectator()) return false;
        if (world.isRemote) return true;
        if (!player.isSneaking()) {
            player.displayGUIChest(this);
        } else if (world.getTotalWorldTime() >= nextUse) {
            nextUse = world.getTotalWorldTime() + 6;
            if (rolling > 0) {
                brake();
                GoblinFurnishingUses.message(player,"cart.braked");
            } else push(player);
        }
        return true;
    }

    void push(EntityPlayer player) {
        Vec3d fore = getPosOffset(posX,posY,posZ,.25);
        Vec3d aft = getPosOffset(posX,posY,posZ,-.25);
        if (fore == null || aft == null) {
            // At a dead end one sample can lie beyond the track. Use the current rail's centre to turn back.
            BlockPos rail = new BlockPos(posX,posY,posZ);
            if (!onRail(world,rail) && onRail(world,rail.down())) rail = rail.down();
            if (onRail(world,rail)) {
                fore = getPosOffset(rail.getX()+.5,rail.getY()+.0625,rail.getZ()+.5,.2);
                aft = getPosOffset(rail.getX()+.5,rail.getY()+.0625,rail.getZ()+.5,-.2);
            }
            if (fore == null || aft == null) {
                GoblinFurnishingUses.message(player,"cart.need_track");
                return;
            }
        }
        double x = fore.x-aft.x, z = fore.z-aft.z;
        double length = Math.hypot(x,z);
        if (length < .01) return;
        Vec3d look = player.getLookVec();
        double dot = x*look.x + z*look.z;
        if (Math.abs(dot) < .035) dot = x*(posX-player.posX)+z*(posZ-player.posZ);
        double speed = Math.copySign(MIN_SPEED, dot) / length;
        motionX = x*speed; motionZ = z*speed; motionY = 0;
        rolling = PUSH_TICKS;
        playSound(SoundEvents.BLOCK_WOOD_STEP,.75F,.65F);
        GoblinFurnishingUses.message(player,"cart.rolling");
    }

    private void brake() {
        rolling = 0;
        motionX = motionY = motionZ = 0;
    }

    @Override protected void moveAlongTrack(BlockPos rail,IBlockState state) {
        if (rolling <= 0) { brake(); return; }
        double x = posX, y = posY, z = posZ;
        double dx = motionX, dz = motionZ;
        super.moveAlongTrack(rail,state);
        BlockPos landed = new BlockPos(posX,posY,posZ);
        boolean otherCart = !world.getEntitiesWithinAABB(EntityMinecart.class, getEntityBoundingBox(),
                e -> e != this && !e.isDead).isEmpty();
        if (otherCart || !onRail(world,landed) && !onRail(world,landed.down()) && !onRail(world,landed.up())) {
            setPosition(x,y,z);
            brake();
            return;
        }
        if (collidedHorizontally || Math.hypot(posX-x,posZ-z) < .003 || --rolling == 0) { brake(); return; }
        double speed = Math.hypot(motionX,motionZ);
        if (speed < .001) { motionX = dx; motionZ = dz; }
        else if (speed < MIN_SPEED) { motionX *= MIN_SPEED/speed; motionZ *= MIN_SPEED/speed; }
    }

    @Override protected void moveDerailedMinecart() {
        // Broken track under an already placed cart: it can settle down, but never shoot off sideways.
        motionX = motionZ = 0;
        rolling = 0;
        super.moveDerailedMinecart();
    }

    @Override public boolean attackEntityFrom(DamageSource source,float amount) {
        if (isEntityInvulnerable(source) || isDead) return false;
        if (source.getTrueSource() instanceof EntityPlayer) {
            if (!world.isRemote) killMinecart(source);
            return true;
        }
        return super.attackEntityFrom(source,amount);
    }

    @Override public void killMinecart(DamageSource source) {
        if (isDead || world.isRemote) return;
        boolean drops = world.getGameRules().getBoolean("doEntityDrops");
        setDropItemsWhenDead(drops);
        setDead(); // EntityMinecartContainer drops its stored cargo once.
        if (drops) entityDropItem(getCartItem(),.12F);
    }
}
