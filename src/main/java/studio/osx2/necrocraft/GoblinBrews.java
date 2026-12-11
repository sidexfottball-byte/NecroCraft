package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.PotionEvent.PotionApplicableEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The trader's signature brews; combat and stealth are decided on the server. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GoblinBrews {
    private static final Potion HUSH=new BrewEffect("goblin_hush",0x428786,0,1);
    private static final Potion ANTIDOTE=new BrewEffect("goblin_antidote",0xB88936,3,1);
    private static final Potion VEIL=new BrewEffect("goblin_veil",0x6B9542,0,1);
    private static final Potion ANCHOR=new BrewEffect("goblin_anchor",0x587C9C,5,0);
    private static final Potion ORE_EYE=new BrewEffect("ore_eye",0xE6AC4C,4,1);
    static final PotionType HUSH_BREW=type("goblin_hush",HUSH,75);
    static final PotionType ANTIDOTE_BREW=type("goblin_antidote",ANTIDOTE,45);

    static final PotionType VEIL_BREW=type("goblin_veil",VEIL,45);
    static final PotionType ANCHOR_BREW=type("goblin_anchor",ANCHOR,45);

    static final PotionType ORE_EYE_BREW=type("ore_eye",ORE_EYE,60);

    private GoblinBrews(){}

    public static boolean hasOreEye(EntityPlayer player){return player.isPotionActive(ORE_EYE);}

    public static boolean oreEyeTracks(Block block){
        return GoblinVeins.isOre(block)||block instanceof BlockOre||block==Blocks.REDSTONE_ORE||block==Blocks.LIT_REDSTONE_ORE;
    }

    @SubscribeEvent public static void registerEffects(RegistryEvent.Register<Potion> event){
        event.getRegistry().registerAll(HUSH,ANTIDOTE,VEIL,ANCHOR,ORE_EYE);
    }

    @SubscribeEvent public static void registerBrews(RegistryEvent.Register<PotionType> event){
        event.getRegistry().registerAll(HUSH_BREW,ANTIDOTE_BREW,VEIL_BREW,ANCHOR_BREW,ORE_EYE_BREW);
    }

    private static PotionType type(String id,Potion potion,int seconds){
        return new PotionType(id,new PotionEffect(potion,seconds*20)).setRegistryName(NecroCraft.ID,id);
    }

    /** Normal walking only. Never suppress jumping, attacks or block events. */
    static boolean softWalk(EntityPlayer player){
        return player.onGround&&!player.isSprinting()&&player.isPotionActive(HUSH);
    }

    static boolean hidesFrom(EntityGoblin goblin,Entity target){
        return target instanceof EntityPlayer&&!(goblin instanceof EntityGoblinKing)
            &&((EntityPlayer)target).isPotionActive(VEIL)&&Servants.ownerOf(goblin)==null;
    }

    /** Attack attempts against a goblin break disguise before retaliation selects a target. */
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void breakVeil(LivingAttackEvent event){
        EntityLivingBase target=event.getEntityLiving();
        Entity attacker=event.getSource().getTrueSource();
        if(!target.world.isRemote&&target instanceof EntityGoblin&&attacker instanceof EntityPlayer){
            EntityPlayer player=(EntityPlayer)attacker;
            if(player.isPotionActive(VEIL)){
                player.removePotionEffect(VEIL);
                player.sendStatusMessage(new net.minecraft.util.text.TextComponentTranslation("goblin.brew.veil_broken"),true);
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void brace(LivingKnockBackEvent event){
        EntityLivingBase target=event.getEntityLiving();
        if(!target.world.isRemote&&target.isPotionActive(ANCHOR))event.setStrength(event.getStrength()*.4F);
    }

    @SubscribeEvent public static void resist(PotionApplicableEvent event){
        EntityLivingBase target=event.getEntityLiving();
        Potion incoming=event.getPotionEffect().getPotion();
        if(!target.world.isRemote&&target.isPotionActive(ANTIDOTE)
                &&(incoming==MobEffects.POISON||incoming==SpiderQueenLoot.VENOM)){
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent public static void cleanse(LivingUpdateEvent event){
        EntityLivingBase target=event.getEntityLiving();
        if(target.world.isRemote||!target.isPotionActive(ANTIDOTE))return;
        if(target.isPotionActive(MobEffects.POISON))target.removePotionEffect(MobEffects.POISON);
        if(target.isPotionActive(SpiderQueenLoot.VENOM))target.removePotionEffect(SpiderQueenLoot.VENOM);
    }

    private static final class BrewEffect extends Potion {
        BrewEffect(String id,int color,int iconX,int iconY){
            super(false,color);
            setPotionName("effect.necrocraft."+id);
            setRegistryName(NecroCraft.ID,id);
            setBeneficial();
            setIconIndex(iconX,iconY);
        }
    }
}
