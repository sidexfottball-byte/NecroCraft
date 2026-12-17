package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockColored;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemFood;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class TavernWorkshop {
    private static final java.util.Map<String,SoundEvent> SOUND=new java.util.HashMap<>();
    @SubscribeEvent public static void register(RegistryEvent.Register<SoundEvent> e){
        for(String n:new String[]{"wood","dish","iron","cloth","water","plucked","flame","scale","grind"}){
            ResourceLocation id=new ResourceLocation(NecroCraft.ID,"mug."+n);
            SoundEvent s=new SoundEvent(id).setRegistryName(id);SOUND.put(n,s);e.getRegistry().register(s);
        }
    }
    static void sound(World w,BlockPos p,String sound){sound(w,p,sound,1f);}
    static void sound(World w,BlockPos p,String sound,float pitch){
        SoundEvent s=SOUND.get(sound);if(s!=null&&!w.isRemote)w.playSound(null,p,s,SoundCategory.BLOCKS,.64F,pitch);
    }
    static void hint(EntityPlayer p,String key,Object... values){if(!p.world.isRemote)p.sendStatusMessage(new TextComponentTranslation("necrocraft.mug."+key,values),true);}
    static void give(EntityPlayer p,ItemStack s){if(!s.isEmpty()&&!p.inventory.addItemStackToInventory(s))p.dropItem(s,false);}
    static boolean hasMotion(String n){
        switch(n){
        case "scales":case "mortar":case "loom":case "grindstone":case "spinning_wheel":case "butcher_block":case "alchemy_table":case "anvil":case "forge":
        case "spit_roast":case "cooking_pot":case "bread_oven":case "wall_mirror":case "wall_clock":case "globe":case "map_table":case "menu_board":
        case "sign_mug":case "sign_sword":case "dice_board":case "chess_table":case "training_dummy":case "quest_board":case "lute":case "antlers":
        case "bath_tub":case "wash_basin":case "bed":case "hay_bed":case "rug":case "tapestry":case "banner_pole":case "herb_bundle":return true;
        default:return false;
        }
    }
    static void trigger(World w,BlockPos p,float signal){
        TileEntity te=w.getTileEntity(p);
        if(te instanceof TavernMotion)((TavernMotion)te).pulse(signal);
    }
    static boolean interactive(String n){return hasMotion(n)||TavernStorage.accepts(n);}
    static boolean use(String n,World w,BlockPos p,IBlockState s,EntityPlayer a){
        if(!interactive(n))return false;
        if(w.isRemote)return true;
        if(TavernStorage.accepts(n)){
            TileEntity te=w.getTileEntity(p);
            if(te instanceof TavernStorage)return ((TavernStorage)te).use(a,s);
            return false;
        }
        ItemStack held=a.getHeldItemMainhand(), reagent=a.getHeldItemOffhand();
        Item item=held.getItem();
        switch(n){
            case "scales": {
                if(held.isEmpty()){trigger(w,p,0);hint(a,"scales_hint");return true;}
                Block b=Block.getBlockFromItem(item);
                int unit=b==Blocks.AIR ? held.isItemStackDamageable()?4:1 : (b.getDefaultState().getMaterial()==net.minecraft.block.material.Material.ROCK?5:3);
                if(item==Items.GOLD_INGOT||item==Items.IRON_INGOT)unit=5;
                int total=held.getCount()*unit;
                trigger(w,p,Math.min(1f,total/80f));
                hint(a,"weight",held.getDisplayName(),held.getCount(),unit,total);
                sound(w,p,"scale");return true;
            }
            case "grindstone":{
                if(!(item instanceof ItemSword||item instanceof ItemTool)||held.getItemDamage()==0||reagent.getItem()!=Items.FLINT){
                    hint(a,"grind_hint");return true;
                }
                reagent.shrink(1);held.setItemDamage(Math.max(0,held.getItemDamage()-Math.max(1,held.getMaxDamage()/12)));
                trigger(w,p,1);sound(w,p,"grind");return true;
            }
            case "loom":{
                if(item!=Item.getItemFromBlock(Blocks.WOOL)||held.getCount()<2){hint(a,"loom_hint");return true;}
                int dye=held.getMetadata();held.shrink(2);give(a,new ItemStack(Blocks.CARPET,3,dye));trigger(w,p,1);sound(w,p,"cloth");return true;
            }
            case "butcher_block":{
                if(item!=Items.BEEF&&item!=Items.PORKCHOP&&item!=Items.CHICKEN&&item!=Items.MUTTON&&item!=Items.RABBIT){hint(a,"butcher_hint");return true;}
                if(!(reagent.getItem() instanceof ItemSword)){hint(a,"butcher_hint");return true;}
                if(!held.hasTagCompound())held.setTagCompound(new NBTTagCompound());
                if(held.getTagCompound().getBoolean("MugTender")){hint(a,"already_prepared");return true;}
                // Tenderize the held cut. Physical damage to the knife is paid once per cut.
                if(held.getCount()>1){ItemStack cut=held.splitStack(1);cut.getTagCompound().setBoolean("MugTender",true);give(a,cut);}
                else held.getTagCompound().setBoolean("MugTender",true);
                reagent.damageItem(1,a);trigger(w,p,1);sound(w,p,"wood");
                hint(a,"prepared");return true;
            }
            case "alchemy_table":{
                if(item==Items.GLASS_BOTTLE){trigger(w,p,.35f);return TavernUses.use(n,w,p,s,a);}
                if(item!=Items.POTIONITEM){hint(a,"alchemy_hint");return true;}
                PotionType have=PotionUtils.getPotionFromItem(held), make=null;
                if(have==PotionTypes.WATER&&reagent.getItem()==Items.NETHER_WART)make=PotionTypes.AWKWARD;
                if(have==PotionTypes.AWKWARD&&reagent.getItem()==Items.SUGAR)make=PotionTypes.SWIFTNESS;
                if(have==PotionTypes.AWKWARD&&reagent.getItem()==Items.MAGMA_CREAM)make=PotionTypes.FIRE_RESISTANCE;
                if(have==PotionTypes.AWKWARD&&reagent.getItem()==Items.GHAST_TEAR)make=PotionTypes.REGENERATION;
                if(make==null){hint(a,"alchemy_hint");return true;}
                reagent.shrink(1);PotionUtils.addPotionToItemStack(held,make);trigger(w,p,1);sound(w,p,"water");return true;
            }
            case "mortar":{
                if(item==Items.COAL){held.shrink(1);give(a,new ItemStack(Items.DYE,2,0));trigger(w,p,1);sound(w,p,"grind");return true;}
                if(item==Items.BONE)trigger(w,p,1);
                return TavernUses.use(n,w,p,s,a);
            }
            case "spit_roast":case "bread_oven":case "forge":case "cooking_pot":{
                int count=held.getCount();
                boolean r=TavernUses.use(n,w,p,s,a);
                if(held.getCount()<count){trigger(w,p,1);sound(w,p,"flame");}
                return r;
            }
            case "anvil":case "spinning_wheel":{
                int before=held.getCount(),det=held.getItemDamage(); boolean r=TavernUses.use(n,w,p,s,a);
                if(held.getCount()<before||held.getItemDamage()<det){trigger(w,p,1);sound(w,p,n.equals("anvil")?"iron":"cloth");}
                return r;
            }
            case "dice_board":{
                int a1=1+w.rand.nextInt(6),a2=1+w.rand.nextInt(6); trigger(w,p,a1*8+a2);
                hint(a,"dice",a1,a2);sound(w,p,"wood");return true;
            }
            case "lute":{
                int tone=Math.floorMod((int)Math.floor(a.rotationYaw/28),6);
                trigger(w,p,tone+1);sound(w,p,"plucked",new float[]{.84f,1f,1.122f,1.26f,1.5f,1.68f}[tone]);return true;
            }
            case "map_table":
                if(item==Items.MAP){a.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND,item.onItemRightClick(w,a,net.minecraft.util.EnumHand.MAIN_HAND).getResult());trigger(w,p,1);sound(w,p,"cloth");return true;}
                return TavernUses.use(n,w,p,s,a);
            case "wall_mirror":
                trigger(w,p,1);hint(a,"mirror",Math.round(a.getHealth()),Math.round(a.getMaxHealth()),a.getTotalArmorValue());sound(w,p,"dish");return true;
            case "wall_clock":{
                long t=Math.floorMod(w.getWorldTime()+6000,24000);
                trigger(w,p,1);hint(a,"clock",String.format("%02d:%02d",t/1000,(t%1000)*60/1000));sound(w,p,"scale");return true;
            }
            case "globe":
                trigger(w,p,1);EnumFacing f=a.getHorizontalFacing();hint(a,"globe",new TextComponentTranslation("necrocraft.mug.dir."+f.getName()),p.getX(),p.getZ());sound(w,p,"wood");return true;
            case "tapestry":
            case "banner_pole":
                trigger(w,p,1);sound(w,p,"cloth");return true;
            case "rug":
                if(a.isBurning())a.extinguish();
                trigger(w,p,1);sound(w,p,"cloth");return true;
            case "herb_bundle":
                if(item==Items.GLASS_BOTTLE){
                    if(!a.isPotionActive(net.minecraft.init.MobEffects.NAUSEA))return true;
                    a.removePotionEffect(net.minecraft.init.MobEffects.NAUSEA); trigger(w,p,1);sound(w,p,"cloth");return true;
                }
                hint(a,"herb_hint");return true;
            case "sign_sword":
                trigger(w,p,1);hint(a,"sign_sword");sound(w,p,"wood");return true;
            case "sign_mug":
                trigger(w,p,1);hint(a,"sign_mug");sound(w,p,"wood");return true;
            case "antlers":
                trigger(w,p,1);boolean enemy=!w.getEntitiesWithinAABB(net.minecraft.entity.monster.EntityMob.class,new net.minecraft.util.math.AxisAlignedBB(p).grow(9,4,9)).isEmpty();
                hint(a,!enemy?"antlers_quiet":"antlers_warn");sound(w,p,"wood");return true;
            case "menu_board":
                trigger(w,p,1);hint(a,"menu");sound(w,p,"cloth");return true;
            case "chess_table":{
                int index=Math.abs((int)a.rotationYaw/25)%6;
                trigger(w,p,index+1);hint(a,"chess",Character.toString((char)('b'+index)));sound(w,p,"wood");return true;
            }
            case "training_dummy":
                hint(a,"dummy");return true;
            case "quest_board":case "bath_tub":case "wash_basin":case "bed":case "hay_bed":
                trigger(w,p,1);return TavernUses.use(n,w,p,s,a);
            default:return false;
        }
    }
}
