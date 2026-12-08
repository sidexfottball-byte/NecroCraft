package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.UUID;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class PetTraining {
    private static final UUID HEART=UUID.fromString("51352aae-9978-49a5-8225-ecba35228199");
    private static final UUID QUICK=UUID.fromString("51352aae-9978-49a5-8225-ecba35228198");
    private static final String HURT="NecroRecentlyHurt";
    private PetTraining() {}

    static void attributes(EntityLiving pet,SoulProgress soul,boolean monarch) {
        modifier(pet.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH),HEART,"soul health",soul.rank(SoulProgress.VITALITY)*.08+ShadowArmy.healthPercent(ShadowArmy.grade(soul.level()))*.01
                +(monarch?ShadowMonarch.POWER_PERCENT*.01:0));
        double speed=soul.rank(SoulProgress.AGILITY)*.035;
        modifier(pet.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED),QUICK,"soul agility",speed);
        modifier(pet.getEntityAttribute(SharedMonsterAttributes.FLYING_SPEED),QUICK,"soul agility",speed);
        if(pet.getHealth()>pet.getMaxHealth()) pet.setHealth(pet.getMaxHealth());
    }

    private static void modifier(IAttributeInstance attribute,UUID id,String name,double amount) {
        if(attribute==null) return;
        AttributeModifier current=attribute.getModifier(id);
        if(current!=null && current.getAmount()==amount) return;
        if(current!=null) attribute.removeModifier(current);
        if(amount>0) attribute.applyModifier(new AttributeModifier(id,name,amount,2).setSaved(false));
    }

    static void tick(EntityPlayerMP owner,EntityLiving pet,BestiaryProgress progress) {
        ServantType type=ServantType.of(pet);
        if(type==null || !pet.isEntityAlive() || pet.world!=owner.world || pet.world.getEntityByID(pet.getEntityId())!=pet) return;
        SoulProgress soul=progress.soul(type.id);
        attributes(pet,soul,ShadowMonarch.is(progress.system));
        ShadowArmy.aura(pet,ShadowArmy.grade(soul.level()));
        if(type.isNamed()) NamedShadows.tick(owner,pet,type);
        if(PetOrders.automatic(pet)) breathe(owner,pet,soul,true);
    }

    static boolean breathe(EntityPlayerMP owner,EntityLiving pet,SoulProgress soul,boolean auto) {
        int rank=soul.rank(SoulProgress.BREATH);
        BestiaryProgress progress=BestiaryProgress.get(owner);
        ServantType type=ServantType.of(pet);
        long now=Servants.worldTime(owner);
        if(progress==null || type==null || rank==0 || pet.getHealth()>=pet.getMaxHealth() || progress.skillReadyAt(type,SoulProgress.BREATH)>now
                || auto && (pet.getHealth()>.40F*pet.getMaxHealth()
                    || pet.getEntityData().getLong(HURT)<=now || pet.getDistanceSq(owner)>144)) return false;
        progress.setSkillReadyAt(type,SoulProgress.BREATH,now+35*20);
        pet.heal(pet.getMaxHealth()*(.10F+rank*.05F));
        ((WorldServer)pet.world).spawnParticle(EnumParticleTypes.HEART,pet.posX,pet.posY+pet.height*.8,pet.posZ,8,.3,.28,.3,.02);
        return true;
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent event) {
        Entity target=event.getEntityLiving(), source=event.getSource().getTrueSource();
        if(target.world.isRemote || event.getAmount()<=0) return;
        SoulProgress attacker=soul(source), victim=soul(target);
        if(attacker!=null) event.setAmount(event.getAmount()*(1+.05F*attacker.rank(SoulProgress.POWER))
                *(1+.01F*ShadowArmy.damagePercent(ShadowArmy.grade(attacker.level())))
                *(monarchs(source)?1+.01F*ShadowMonarch.POWER_PERCENT:1));
        if(victim!=null) {
            event.setAmount(event.getAmount()*(1-.04F*victim.rank(SoulProgress.WARD)));
            if(source instanceof net.minecraft.entity.monster.IMob && Servants.ownerOf(source)==null)
                target.getEntityData().setLong(HURT,((WorldServer)target.world).getMinecraftServer().getWorld(0).getTotalWorldTime()+100);
        }
    }

    private static boolean monarchs(Entity servant) {
        EntityPlayerMP owner=servant.getServer().getPlayerList().getPlayerByUUID(Servants.ownerOf(servant));
        BestiaryProgress progress=owner==null?null:BestiaryProgress.get(owner);
        return progress!=null && ShadowMonarch.is(progress.system);
    }

    private static SoulProgress soul(Entity entity) {
        if(entity==null || !(entity.world instanceof WorldServer)) return null;
        UUID id=Servants.ownerOf(entity);
        if(id==null) return null;
        EntityPlayerMP player=entity.getServer().getPlayerList().getPlayerByUUID(id);
        if(player==null || !Servants.servantsOf(player).contains(entity)) return null;
        BestiaryProgress progress=BestiaryProgress.get(player);
        return progress==null?null:progress.soul(ServantType.of(entity).id);
    }
}
