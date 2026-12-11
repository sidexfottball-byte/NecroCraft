package studio.osx2.necrocraft;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.BlockOre;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Server-owned cooking perks. Old foods never touch this state. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinKitchenPerks {
    private static final String TAG="GoblinKitchenPerk", MIST="GoblinKitchenMist", KEY=GoblinKitchenFood.KEY;
    private static final String BLOCK="ShieldWear", BLOCK_AT="ShieldAt";

    private static long now(EntityPlayer p) { return p.getServer().getWorld(0).getTotalWorldTime(); }
    static void start(EntityPlayer p, GoblinKitchenDish dish) {
        NBTTagCompound d=new NBTTagCompound();
        d.setInteger("Dish",dish.ordinal());
        d.setLong("Until",now(p)+20L*dish.perkSeconds);
        int uses=1;
        switch(dish) {
            case LAPISBROTH: case TINMEND: case HUNTERSMEAL: case MISTBREW: uses=3; break;
            default: break;
        }
        d.setInteger("Uses",uses);
        d.setLong("Mark",p.getPosition().toLong());
        d.setInteger("Dimension",p.dimension);
        p.getEntityData().setTag(TAG,d);
        tell(p,"perk_active",name(dish),dish.perkSeconds);
    }
    private static NBTTagCompound active(EntityPlayer p) {
        if(p.world.isRemote || p.getServer()==null || !p.getEntityData().hasKey(TAG,10)) return null;
        NBTTagCompound d=p.getEntityData().getCompoundTag(TAG);
        if(d.getInteger("Uses")<=0 || d.getLong("Until")<=now(p)) { p.getEntityData().removeTag(TAG); return null; }
        return d;
    }
    private static GoblinKitchenDish type(NBTTagCompound d) {
        return d==null?null:GoblinKitchenDish.byId(d.getInteger("Dish"));
    }
    private static boolean use(EntityPlayer p,NBTTagCompound d) {
        int uses=d.getInteger("Uses");
        if(uses<=0) return false;
        d.setInteger("Uses",uses-1);
        tell(p,"perk_used",name(type(d)));
        if(uses==1) p.getEntityData().removeTag(TAG);
        return true;
    }
    private static TextComponentTranslation name(GoblinKitchenDish d) {
        return new TextComponentTranslation(d.langKey());
    }
    private static void tell(EntityPlayer p,String suffix,Object... values) {
        p.sendStatusMessage(new TextComponentTranslation(KEY+suffix,values),true);
    }
    private static boolean ready(NBTTagCompound d,long tick,int interval) {
        if(d.hasKey("Last") && tick-d.getLong("Last")<interval) return false;
        d.setLong("Last",tick);
        return true;
    }
    private static EntityPlayer player(Entity e) { return e instanceof EntityPlayer?(EntityPlayer)e:null; }
    private static List<EntityLivingBase> nearby(EntityPlayer p, double r) {
        return p.world.getEntitiesWithinAABB(EntityLivingBase.class,p.getEntityBoundingBox().grow(r),
                e -> e instanceof IMob && e.isEntityAlive() && p.getDistanceSq(e)<=r*r);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onFall(LivingFallEvent ev) {
        EntityPlayer p=player(ev.getEntityLiving());
        if(p==null || ev.getDistance()<=3) return;
        NBTTagCompound d=active(p);
        if(d==null) return;
        if(type(d)==GoblinKitchenDish.MOSSSTEP && ev.getDistance()<=10F && use(p,d)) { ev.setCanceled(true); return; }
        if(type(d)==GoblinKitchenDish.QUAKE && ev.getDistance()>=4F) {
            List<EntityLivingBase> targets=nearby(p,3.8);
            targets.removeIf(e -> !p.canEntityBeSeen(e));
            if(!targets.isEmpty() && use(p,d)) for(EntityLivingBase foe:targets)
                foe.knockBack(p,.78F,p.posX-foe.posX,p.posZ-foe.posZ);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onKnockback(LivingKnockBackEvent ev) {
        EntityPlayer p=player(ev.getEntityLiving());
        if(p!=null && p.isSneaking() && type(active(p))==GoblinKitchenDish.BALLAST) ev.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onHurt(LivingHurtEvent ev) {
        if(ev.getEntity().world.isRemote || ev.getAmount()<=0) return;
        final DamageSource ds=ev.getSource();
        final Entity attacker=ds.getTrueSource();
        final Entity immediate=ds.getImmediateSource();
        EntityPlayer victim=player(ev.getEntityLiving());
        if(victim!=null) {
            NBTTagCompound d=active(victim);
            GoblinKitchenDish perk=type(d);
            if((perk==GoblinKitchenDish.SLAGFOAM && ds.isExplosion()
                   || perk==GoblinKitchenDish.ARROWROOT && immediate instanceof EntityArrow)
                   && use(victim,d)) ev.setAmount(ev.getAmount()*.5F);
            if(perk==GoblinKitchenDish.THISTLE && attacker instanceof IMob && immediate==attacker
                    && !ds.isExplosion() && !ds.isMagicDamage() && use(victim,d)) attacker.attackEntityFrom(DamageSource.CACTUS,3F);
            return;
        }
        if(!(ev.getEntityLiving() instanceof IMob)) return;
        EntityPlayer p=player(attacker);
        if(p==null) return;
        NBTTagCompound d=active(p);
        GoblinKitchenDish perk=type(d);
        EntityLivingBase foe=ev.getEntityLiving();
        if(perk==GoblinKitchenDish.DUELBROTH && immediate==p && p.getHeldItemMainhand().getItem() instanceof ItemSword) {
            Vec3d look=foe.getLookVec(), diff=p.getPositionVector().subtract(foe.getPositionVector());
            double length=Math.sqrt(diff.x*diff.x+diff.z*diff.z);
            double forward=Math.sqrt(look.x*look.x+look.z*look.z);
            if(length>.1 && forward>.1 && (look.x*diff.x+look.z*diff.z)/length/forward<-.55 && use(p,d))
                ev.setAmount(ev.getAmount()*1.25F);
        }
        if(perk==GoblinKitchenDish.RIFTSTEW && immediate instanceof EntityArrow && p.getDistanceSq(foe)>9) {
            Vec3d pull=p.getPositionVector().subtract(foe.getPositionVector());
            pull=new Vec3d(pull.x,0,pull.z).normalize();
            if(use(p,d)) { foe.addVelocity(pull.x*.58D,.07D,pull.z*.58D); foe.velocityChanged=true; }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onAttack(LivingAttackEvent ev) {
        EntityPlayer p=player(ev.getEntityLiving());
        if(p==null || !p.isActiveItemStackBlocking() || p.getActiveItemStack().isEmpty()) return;
        NBTTagCompound d=active(p);
        if(type(d)!=GoblinKitchenDish.SHELLBROTH) return;
        if(!d.hasKey(BLOCK) || d.getLong(BLOCK_AT)!=now(p)) {
            d.setInteger(BLOCK,p.getActiveItemStack().getItemDamage());
            d.setLong(BLOCK_AT,now(p));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onBreak(BlockEvent.BreakEvent ev) {
        EntityPlayer p=ev.getPlayer();
        if(p==null || p.isCreative() || ev.getExpToDrop()<=0 || !(ev.getState().getBlock() instanceof BlockOre)) return;
        NBTTagCompound d=active(p);
        if(type(d)==GoblinKitchenDish.LAPISBROTH && use(p,d)) ev.setExpToDrop(ev.getExpToDrop()+2);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onDeath(LivingDeathEvent ev) {
        if(!(ev.getEntityLiving() instanceof IMob)) return;
        EntityPlayer p=player(ev.getSource().getTrueSource());
        if(p==null || p.isCreative()) return;
        NBTTagCompound d=active(p);
        if(type(d)==GoblinKitchenDish.HUNTERSMEAL && use(p,d)) {
            Entity foe=ev.getEntity();
            p.world.spawnEntity(new EntityXPOrb(p.world,foe.posX,foe.posY,foe.posZ,2));
        }
    }
    @SubscribeEvent public static void onTarget(LivingSetAttackTargetEvent ev) {
        if(ev.getEntity().world.isRemote || !(ev.getEntityLiving() instanceof AbstractSkeleton)) return;
        EntityPlayer p=player(ev.getTarget());
        if(p==null || !p.isSneaking()) return;
        AbstractSkeleton s=(AbstractSkeleton)ev.getEntityLiving();
        NBTTagCompound data=s.getEntityData();
        UUID uuid=data.getUniqueId(MIST+"Owner");
        if(p.getUniqueID().equals(uuid) && data.getLong(MIST)>now(p)) s.setAttackTarget(null);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent ev) {
        if(ev.phase!=TickEvent.Phase.END || ev.player.world.isRemote || !ev.player.isEntityAlive() || ev.player.isSpectator()) return;
        EntityPlayer p=ev.player;
        NBTTagCompound d=active(p);
        if(d==null) return;
        long tick=now(p);
        switch(type(d)) {
            case PEARLAIR:
                if(p.getAir()<=1 && p.isInsideOfMaterial(Material.WATER) && use(p,d)) p.setAir(300);
                break;
            case ASHCAP:
                if(p.isBurning() && !p.isInLava() && use(p,d)) p.extinguish();
                break;
            case BATBROTH:
                if(p.ticksExisted%20==0) nearby(p,8).stream().filter(p::canEntityBeSeen)
                    .min(Comparator.comparingDouble(p::getDistanceSq)).ifPresent(foe -> {
                        if(ready(d,tick,55)) tell(p,"perk_alert",(int)Math.ceil(p.getDistance(foe)));
                    });
                break;
            case TINMEND:
                ItemStack pick=p.getHeldItemMainhand();
                if(pick.getItem() instanceof ItemPickaxe && pick.isItemDamaged() && ready(d,tick,200) && use(p,d))
                    pick.setItemDamage(pick.getItemDamage()-1);
                break;
            case TRAILMARKER:
                if(p.isSneaking() && p.dimension==d.getInteger("Dimension") && ready(d,tick,50)) {
                    BlockPos mark=BlockPos.fromLong(d.getLong("Mark"));
                    tell(p,"perk_mark",mark.getX(),mark.getY(),mark.getZ());
                }
                break;
            case MAGNETSTEW:
                if(p.isSneaking() && p.ticksExisted%8==0 && !p.isSpectator()) {
                    int n=0;
                    for(EntityItem item:p.world.getEntitiesWithinAABB(EntityItem.class,p.getEntityBoundingBox().grow(3))) {
                        if(item.isDead || p.getDistanceSq(item)>9 || !p.canEntityBeSeen(item)) continue;
                        // Vanilla pickup checks owners, timers, Forge pickup events and inventory room.
                        item.onCollideWithPlayer(p);
                        if(++n==8) break;
                    }
                }
                break;
            case CINDERWATCH:
                if(p.ticksExisted%10==0) {
                    BlockPos pos=p.getPosition();
                    for(int i=1;i<=7 && pos.getY()-i>=0;i++) {
                        BlockPos at=pos.down(i);
                        if(!p.world.isBlockLoaded(at)) break;
                        Material mat=p.world.getBlockState(at).getMaterial();
                        if(mat==Material.LAVA) { if(ready(d,tick,50)) tell(p,"perk_lava"); break; }
                        if(mat.blocksMovement()) break;
                    }
                }
                break;
            case PACKBROTH:
                if(p.ticksExisted%20==0)
                    p.world.getEntitiesWithinAABB(EntityTameable.class,p.getEntityBoundingBox().grow(8),e ->
                        e.isEntityAlive() && e.isOwner(p) && e.getHealth()<e.getMaxHealth() && p.getDistanceSq(e)<=64
                        && p.canEntityBeSeen(e))
                        .stream().min(Comparator.comparingDouble(p::getDistanceSq))
                        .ifPresent(tame -> { if(use(p,d)) tame.heal(4F); });
                break;
            case MISTBREW:
                if(p.isSneaking() && p.ticksExisted%5==0) {
                    for(AbstractSkeleton s:p.world.getEntitiesWithinAABB(AbstractSkeleton.class,p.getEntityBoundingBox().grow(7),
                         e -> e.getAttackTarget()==p && p.getDistanceSq(e)<=49 && p.canEntityBeSeen(e))) {
                        if(!ready(d,tick,40)) break;
                        s.getEntityData().setUniqueId(MIST+"Owner",p.getUniqueID());
                        s.getEntityData().setLong(MIST,tick+65);
                        s.setAttackTarget(null);
                        if(s.getRevengeTarget()==p) s.setRevengeTarget(null);
                        use(p,d);
                        break;
                    }
                }
                break;
            case SHELLBROTH:
                if(d.hasKey(BLOCK)) {
                    int old=d.getInteger(BLOCK);
                    ItemStack shield=p.getActiveItemStack();
                    d.removeTag(BLOCK);
                    if(p.isActiveItemStackBlocking() && !shield.isEmpty() && shield.getItemDamage()>old && use(p,d))
                        shield.setItemDamage(Math.max(0,shield.getItemDamage()-4));
                }
                break;
            default: break;
        }
    }
}
