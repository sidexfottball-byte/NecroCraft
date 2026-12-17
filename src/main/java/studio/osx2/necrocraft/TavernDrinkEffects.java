package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemFood;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import java.util.UUID;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class TavernDrinkEffects {
    static final int PEAR=0, MANA=1, SERVANT=2, ROYAL=3;
    private static final String KEY="TavernDrinkEffect", CHAN="necrocraft.tavern.drink.effect.";
    private static final int PARTNER_RANGE_SQ=8*8;
    private TavernDrinkEffects() {}
    static int durationSeconds(int kind) { return kind==PEAR?90:kind==ROYAL?120:20; }
    private static long now(EntityPlayerMP p) { return Servants.worldTime(p); }
    private static NBTTagCompound state(BestiaryProgress b) { return b.system.getCompoundTag(KEY); }
    private static int active(NBTTagCompound s,long n) {
        if(!s.hasKey("Kind",99)||!s.hasKey("Until",4))return -1;
        int k=s.getInteger("Kind");
        long until=s.getLong("Until");
        return k>=PEAR&&k<=ROYAL&&until>n&&until-n<=20L*durationSeconds(k)?k:-1;
    }
    static int activeKind(EntityPlayerMP p) {
        BestiaryProgress b=BestiaryProgress.get(p);
        return b==null?-1:active(state(b),now(p));
    }
    private static Object name(int k) { return new TextComponentTranslation(TavernDrinkItem.nameKey(k)); }
    private static void say(EntityPlayerMP p,String key,Object... args) {
        p.sendStatusMessage(new TextComponentTranslation(CHAN+key,args),true);
    }
    private static EntityPlayerMP partner(EntityPlayerMP p,boolean hungry) {
        EntityPlayerMP best=null;
        double bestD=Double.POSITIVE_INFINITY;
        for(EntityPlayerMP q:p.getServer().getPlayerList().getPlayers()) {
            if(q==p||q instanceof FakePlayer||q.world!=p.world||!q.isEntityAlive()||q.isSpectator()||q.isCreative()
                    ||hungry&&q.getFoodStats().getFoodLevel()>=20)continue;
            double d=p.getDistanceSq(q);
            if(d>PARTNER_RANGE_SQ||d>bestD)continue;
            if(!HunterTeam.together(p,q)&&(p.getTeam()==null||!p.isOnSameTeam(q)))continue;
            if(best==null||d<bestD||q.getUniqueID().compareTo(best.getUniqueID())<0){best=q;bestD=d;}
        }
        return best;
    }
    static boolean canDrink(EntityPlayerMP p,int k) {
        if(k<PEAR||k>ROYAL||p.isSpectator()||!p.isEntityAlive()||BestiaryProgress.get(p)==null)return false;
        if(k==PEAR&&partner(p,false)==null){say(p,"pear_no_partner");return false;}
        return true;
    }
    static void drank(EntityPlayerMP p,int k) {
        BestiaryProgress b=BestiaryProgress.get(p);
        if(b==null||k<PEAR||k>ROYAL)return;
        if(k==ROYAL){
            p.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.STRENGTH,20*durationSeconds(k),0));
            p.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.RESISTANCE,20*durationSeconds(k),0));
        }
        long n=now(p);
        int previous=active(state(b),n);
        NBTTagCompound s=new NBTTagCompound();
        s.setInteger("Kind",k);
        s.setLong("Until",n+20L*durationSeconds(k));
        b.system.setTag(KEY,s);
        if(previous>=0&&previous!=k)say(p,"replacement",name(previous),name(k),durationSeconds(k));
        else say(p,"active",name(k),durationSeconds(k));
    }
    static boolean manaPulse(EntityPlayerMP p,int base) {
        BestiaryProgress b=BestiaryProgress.get(p);
        if(base<=0||b==null)return false;
        if(!b.system.hasKey(KEY,10))return p.ticksExisted%base==0;
        long n=now(p);
        NBTTagCompound s=state(b);
        int k=active(s,n);
        if(k<0)b.system.removeTag(KEY);
        if(k!=MANA)return p.ticksExisted%base==0;
        long since=n-(s.getLong("Until")-20L*durationSeconds(MANA)), period=4L*base;
        if(since<=0)return p.ticksExisted%base==0; // consuming tea never awards a lump of mana
        if(5L*since/period==5L*(since-1)/period||s.getLong("LastPulse")==n)return false;
        s.setLong("LastPulse",n);
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void meal(LivingEntityUseItemEvent.Finish e) {
        if(!(e.getEntityLiving() instanceof EntityPlayerMP)||!(e.getItem().getItem() instanceof ItemFood)
                ||e.getItem().getItemUseAction()!=EnumAction.EAT)return;
        EntityPlayerMP p=(EntityPlayerMP)e.getEntityLiving();
        BestiaryProgress b=BestiaryProgress.get(p);
        if(b==null||!p.isEntityAlive()||p.isSpectator()||activeKind(p)!=PEAR)return;
        EntityPlayerMP q=partner(p,true);
        if(q==null)return; // no eligible hungry ally: preserve this opportunity until it expires
        b.system.removeTag(KEY);
        q.getFoodStats().addStats(1,.5F);
        say(p,"pear_shared",q.getDisplayName());
    }
    private static boolean canFight(EntityLiving summon,ServantType type) {
        if(summon instanceof EntityMercenary.Healer||summon instanceof EntityGoblinTrader)return false;
        return ServantType.usesOwnCombat(type.body())||VanillaServantBehavior.canAttack(summon);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void summonDamage(LivingDamageEvent e) {
        Entity src=e.getSource().getTrueSource();
        EntityLivingBase dst=e.getEntityLiving();
        if(dst.world.isRemote||!(src instanceof EntityLiving)||src.world!=dst.world||!src.isEntityAlive()
                ||!(dst instanceof IMob)||dst instanceof EntityMercenary||dst instanceof EntityGoblinTrader
                ||dst instanceof EntityEnderman||dst instanceof EntityPigZombie
                ||!ServantAi.isAttackable(dst)||src.isOnSameTeam(dst)||!(e.getAmount()>0F)
                ||!Float.isFinite(e.getAmount()))return;
        EntityLiving summon=(EntityLiving)src;
        UUID id=Servants.ownerOf(summon);
        if(id==null)return;
        ServantType type=ServantType.of(summon);
        if(type==null||!canFight(summon,type))return;
        EntityPlayerMP owner=dst.world.getMinecraftServer().getPlayerList().getPlayerByUUID(id);
        if(owner==null||owner.world!=dst.world||owner.isSpectator()||!owner.isEntityAlive()||owner.isOnSameTeam(dst)
                ||!Servants.servantsOf(owner).contains(summon)||activeKind(owner)!=SERVANT)return;
        float buffed=e.getAmount()*1.10F;
        if(Float.isFinite(buffed))e.setAmount(buffed);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if(!(e.getEntityLiving() instanceof EntityPlayerMP))return;
        BestiaryProgress b=BestiaryProgress.get((EntityPlayerMP)e.getEntityLiving());
        if(b!=null)b.system.removeTag(KEY);
    }
}
