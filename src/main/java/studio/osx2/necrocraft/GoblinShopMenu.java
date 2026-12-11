package studio.osx2.necrocraft;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.SoundCategory;

/** Server-owned shop. A transaction first uses a copy of the main inventory, then commits. */
public final class GoblinShopMenu extends Container {
    public static final int ID=1, RARE=3, SELL_START=8, SMELT_START=16, DECOR_START=18, POTION_START=38, BREW_START=42, ORE_EYE_DEAL=46, ORDER=47, ORDER_COUNT=3, OFFER_COUNT=ORDER+ORDER_COUNT;
    public static final int RARE_VARIANTS=6, SMELT_FEE=5;
    public static final int BUY_TAB=0, SELL_TAB=1, SMELT_TAB=2, DECOR_TAB=3, ORDER_TAB=4;
    private static final int[] TAB_START={0,SELL_START,SMELT_START,DECOR_START,POTION_START,ORDER,OFFER_COUNT};
    private static boolean isOrder(int id){return id>=ORDER&&id<OFFER_COUNT;}
    private static boolean isSmelt(int id){return id>=SMELT_START&&id<DECOR_START;}
    private static boolean isSale(int id){return id>=SELL_START&&id<SMELT_START;}
    public static int tabSize(int tab){
        if(tab==ORDER_TAB)return ORDER_COUNT;
        return TAB_START[tab+1]-TAB_START[tab]+(tab==BUY_TAB?ORDER-POTION_START:0);
    }
    public static int offerId(int tab,int index){
        // The potion page follows the two goods pages without renumbering existing offers.
        if(tab==ORDER_TAB)return ORDER+index;
        return tab==BUY_TAB&&index>=SELL_START?POTION_START+index-SELL_START:TAB_START[tab]+index;
    }
    public static final int READY=0, BOUGHT=1, SOLD=2, LOW=3, FULL=4, EMPTY=5, SMELTED=6, LOW_FEE=7, ORDER_DONE=8;
    private static final int INV_SIZE=36;
    private final EntityGoblinTrader trader;
    private final EntityPlayer buyer;
    private final long night;
    private int variant, status, orderVariant=-1, orderState=0, lastOrderState=-1;
    private boolean sold, smelted;
    private int lastStatus=-1, lastStock=-1, lastSmelt=-1;

    public GoblinShopMenu(EntityPlayer buyer,EntityGoblinTrader trader){
        this.buyer=buyer;this.trader=trader;
        night=trader.shopNight();
        variant=trader.world.isRemote?-1:trader.rareVariant(night);
        if(!trader.world.isRemote)orderVariant=(int)Math.floorMod(night,3L);
        sold=!trader.world.isRemote&&!trader.hasRare(night);
        smelted=!trader.world.isRemote&&!trader.hasSmelt(night);
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)
            addSlotToContainer(new Slot(buyer.inventory,9+row*9+col,58+col*18,152+row*18));
        for(int col=0;col<9;col++)addSlotToContainer(new Slot(buyer.inventory,col,58+col*18,210));
    }

    public static final class Offer {
        public final String key;
        public final ItemStack cost;
        private final ItemStack alternative;
        public final ItemStack[] goods;
        public final ItemStack extra;
        private Offer(String key,ItemStack cost,ItemStack...goods){
            this(key,cost,ItemStack.EMPTY,goods);
        }
        private Offer(String key,ItemStack cost,ItemStack alternative,ItemStack[] goods){
            this(key,cost,alternative,ItemStack.EMPTY,goods);
        }
        private Offer(String key,ItemStack cost,ItemStack alternative,ItemStack extra,ItemStack[] goods){
            this.key=key;this.cost=cost;this.alternative=alternative;this.extra=extra;this.goods=goods;
        }
        private boolean accepts(ItemStack stack){return match(stack,cost)||(!alternative.isEmpty()&&match(stack,alternative));}
    }

    public static ItemStack currency(int count){return new ItemStack(Items.GOLD_INGOT,count);}

    private static ItemStack enchant(ItemStack item,int damage,Enchantment enchantment,int rank){
        item.setItemDamage(damage);
        item.addEnchantment(enchantment,rank);
        return item;
    }

    public Offer offer(int id){
        switch(id){
            case 0: return new Offer("pick",currency(4),enchant(new ItemStack(Items.IRON_PICKAXE),108,Enchantments.EFFICIENCY,2));
            case 1: return new Offer("boots",currency(5),enchant(new ItemStack(Items.IRON_BOOTS),0,Enchantments.FEATHER_FALLING,2));
            case 2: return new Offer("kit",currency(2),new ItemStack(Blocks.TORCH,12),new ItemStack(Items.STRING,4),new ItemStack(Items.BREAD,3));
            case RARE:
                switch(variant){
                    case 0: return new Offer("rare_pick",currency(9),enchant(new ItemStack(Items.IRON_PICKAXE),0,Enchantments.FORTUNE,2));
                    case 1: return new Offer("rare_shield",currency(8),enchant(new ItemStack(Items.SHIELD),0,Enchantments.UNBREAKING,3));
                    case 2: return new Offer("rare_boots",currency(9),enchant(new ItemStack(Items.IRON_BOOTS),0,Enchantments.FEATHER_FALLING,4));
                    case 3: return new Offer("rare_prospector",currency(15),enchant(
                        enchant(new ItemStack(Items.IRON_PICKAXE),0,Enchantments.FORTUNE,3),0,GoblinShopEnchantments.VEIN_RUSH,1));
                    case 4: return new Offer("rare_step",currency(13),enchant(
                        enchant(new ItemStack(Items.IRON_BOOTS),0,Enchantments.FEATHER_FALLING,4),0,GoblinShopEnchantments.SLATE_STEP,1));
                    case 5: return new Offer("rare_bow",currency(14),enchant(
                        enchant(new ItemStack(Items.BOW),0,Enchantments.POWER,4),0,Enchantments.UNBREAKING,3));
                    default:return null;
                }
            case 4: return new Offer("tracks",currency(2),new ItemStack(Blocks.RAIL,16),new ItemStack(Blocks.GOLDEN_RAIL,2));
            case 5: return new Offer("supports",currency(1),new ItemStack(Blocks.LOG,12,1),new ItemStack(Blocks.LADDER,8));
            case 6: return new Offer("glow",currency(2),new ItemStack(Items.GLOWSTONE_DUST,8),new ItemStack(Items.REDSTONE,8));
            case 7: return new Offer("workshop",currency(2),new ItemStack(Blocks.IRON_BARS,12),new ItemStack(Blocks.TRAPDOOR,4));
            case 8: return new Offer("coal",new ItemStack(Items.COAL,12),currency(1));
            case 9: return new Offer("iron",new ItemStack(Items.IRON_INGOT,5),currency(1));
            case 10: return new Offer("leather",new ItemStack(Items.LEATHER,8),currency(1));
            case 11: return new Offer("flint",new ItemStack(Items.FLINT,12),currency(1));
            case 12: return new Offer("redstone",new ItemStack(Items.REDSTONE,16),currency(1));
            case 13: return new Offer("lapis",new ItemStack(Items.DYE,12,4),currency(1));
            case 14: return new Offer("quartz",new ItemStack(Items.QUARTZ,16),currency(1));
            case 15: return new Offer("slime",new ItemStack(Items.SLIME_BALL,8),currency(1));
            case 16: return smelt("smelt_iron",new ItemStack(GoblinVeins.IRON,30),new ItemStack(Blocks.IRON_ORE,30),
                        new ItemStack(Items.IRON_INGOT,34));
            case 17: return smelt("smelt_gold",new ItemStack(GoblinVeins.GOLD,30),new ItemStack(Blocks.GOLD_ORE,30),
                        currency(32+SMELT_FEE));
            case POTION_START:   return brew("healing",2,PotionTypes.HEALING);
            case POTION_START+1: return brew("night_vision",3,PotionTypes.NIGHT_VISION);
            case POTION_START+2: return brew("water_breathing",4,PotionTypes.WATER_BREATHING);
            case POTION_START+3: return brew("fire_resistance",4,PotionTypes.FIRE_RESISTANCE);
            case BREW_START: return brew("hush",6,GoblinBrews.HUSH_BREW);
            case BREW_START+1: return brew("antidote",7,GoblinBrews.ANTIDOTE_BREW);
            case BREW_START+2: return brew("veil",9,GoblinBrews.VEIL_BREW);
            case BREW_START+3: return brew("anchor",7,GoblinBrews.ANCHOR_BREW);
            case ORE_EYE_DEAL: return brew("ore_eye",8,GoblinBrews.ORE_EYE_BREW);
            case ORDER:
                switch(orderVariant){
                    case 0:return commission("coal",new ItemStack(Items.COAL,32),new ItemStack(Blocks.COBBLESTONE,16),currency(3));
                    case 1:return commission("timber",new ItemStack(Blocks.LOG,16,1),new ItemStack(Blocks.COBBLESTONE,12),
                        new ItemStack(Blocks.RAIL,16),new ItemStack(Blocks.LADDER,4));
                    case 2:return commission("leather",new ItemStack(Items.LEATHER,12),new ItemStack(Items.STRING,8),
                        new ItemStack(GoblinDecor.PROP,1,EntityGoblinProp.ORE_CART));
                    default:return null;
                }
            case ORDER+1:
                switch(orderVariant){
                    case 0:return commission("ore_eye",new ItemStack(Items.QUARTZ,16),currency(4),
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),GoblinBrews.ORE_EYE_BREW));
                    case 1:return commission("silk",new ItemStack(Items.DYE,32,4),currency(6),
                        ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.SILK_TOUCH,1)));
                    case 2:return commission("anchor",new ItemStack(Items.REDSTONE,24),currency(4),
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),GoblinBrews.ANCHOR_BREW),
                        PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),GoblinBrews.ANCHOR_BREW));
                    default:return null;
                }
            case ORDER+2:
                switch(orderVariant){
                    case 0:return order("boots",32,Items.COAL,0,2,Items.DIAMOND_BOOTS,Enchantments.FEATHER_FALLING,3);
                    case 1:return order("helmet",24,Items.DYE,4,3,Items.DIAMOND_HELMET,Enchantments.RESPIRATION,2);
                    case 2:return order("chest",32,Items.IRON_INGOT,0,6,Items.DIAMOND_CHESTPLATE,Enchantments.PROTECTION,2);
                    default:return null;
                }
            default:return decorOffer(id-DECOR_START);
        }
    }

    private static Offer commission(String key,ItemStack material,ItemStack extra,ItemStack... reward){
        return new Offer("order."+key,material,ItemStack.EMPTY,extra,reward);
    }

    private static Offer order(String key,int quantity,net.minecraft.item.Item material,int meta,int diamonds,
                               net.minecraft.item.Item armor,Enchantment spell,int level){
        return new Offer("order."+key,new ItemStack(material,quantity,meta),ItemStack.EMPTY,
            new ItemStack(Items.DIAMOND,diamonds),new ItemStack[]{enchant(new ItemStack(armor),0,spell,level)});
    }

    private static Offer brew(String key,int price,PotionType type){
        return new Offer("potion."+key,currency(price),PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM),type));
    }

    private static Offer decorProp(String key,int price,int kind){
        return new Offer("decor."+key,currency(price),new ItemStack(GoblinDecor.PROP,1,kind));
    }

    /** Curated sets of native furnishings, using the same items already used by the ravine. */
    private static Offer decorOffer(int index){
        switch(index){
            // Home furnishings.
            case 0: return decorProp("bedroll",3,EntityGoblinProp.BEDROLL);
            case 1: return decorProp("rack",3,EntityGoblinProp.RACK);
            case 2: return decorProp("cauldron",4,EntityGoblinProp.CAULDRON);
            case 3: return decorProp("stash",4,EntityGoblinProp.STASH);
            // Mine fittings.
            case 4: return decorProp("cart",5,EntityGoblinProp.ORE_CART);
            case 5: return decorProp("lamp",4,EntityGoblinProp.LAMP_POST);
            case 6: return new Offer("decor.torch",currency(2),new ItemStack(GoblinDecor.ROOM_TORCH,4));
            case 7: return decorProp("brazier",4,EntityGoblinProp.BRAZIER);
            // Outpost decorations.
            case 8: return decorProp("banner",5,EntityGoblinProp.BANNER_POLE);
            case 9: return decorProp("drum",4,EntityGoblinProp.DRUM);
            case 10:return new Offer("decor.stake",currency(2),new ItemStack(GoblinDecor.STAKE,4));
            case 11:return new Offer("decor.spikes",currency(3),new ItemStack(GoblinDecor.SPIKES,4));
            // Chieftain's trappings (not the King or quest props).
            case 12:return decorProp("throne",8,EntityGoblinProp.THRONE);
            case 13:return decorProp("totem",5,EntityGoblinProp.TOTEM);
            case 14:return decorProp("rune",7,EntityGoblinProp.RUNE_STONE);
            case 15:return decorProp("gold",6,EntityGoblinProp.GOLD_PILE);
            // Oddities and trophies.
            case 16:return new Offer("decor.pike",currency(2),new ItemStack(GoblinDecor.PIKE));
            case 17:return decorProp("scarecrow",3,EntityGoblinProp.SCARECROW);
            case 18:return decorProp("skulls",3,EntityGoblinProp.SKULLS);
            case 19:return decorProp("cage",5,EntityGoblinProp.CAGE);
            default:return null;
        }
    }

    private static Offer smelt(String key,ItemStack ore,ItemStack ordinary,ItemStack output){
        return new Offer(key,ore,ordinary,new ItemStack[]{output});
    }

    public int balance(){return count(new Offer("",currency(1)));}
    public int status(){return status;}
    public void clearFeedback(){if(trader.world.isRemote)status=READY;}
    public boolean rareSold(){return sold;}
    public boolean smeltUsed(){return smelted;}
    private int serverOrderState(){return !trader.hasOrder(night)?2:trader.orderHours()?1:0;}
    public int orderState(){return trader.world.isRemote?orderState:serverOrderState();}
    public boolean unavailable(int id){return isOrder(id)?orderState()!=1:id==RARE?sold:isSmelt(id)&&smelted;}
    public int countExtra(Offer offer){return count(new Offer("",offer.extra));}
    public int count(Offer offer){
        int n=0;
        for(int i=0;i<INV_SIZE;i++){
            ItemStack held=buyer.inventory.getStackInSlot(i);
            if(offer.accepts(held))n+=held.getCount();
        }
        return n;
    }

    private static boolean match(ItemStack stack,ItemStack key){
        return !stack.isEmpty()&&ItemStack.areItemsEqual(stack,key)&&ItemStack.areItemStackTagsEqual(stack,key);
    }

    private static boolean insert(ItemStack[] grid,ItemStack stack){
        int remaining=stack.getCount(), cap=Math.min(64,stack.getMaxStackSize());
        for(int pass=0;pass<2&&remaining>0;pass++)for(int i=0;i<grid.length&&remaining>0;i++){
            ItemStack old=grid[i];
            if(!(pass==0?match(old,stack):old.isEmpty()))continue;
            int moving=Math.min(remaining,Math.max(0,cap-old.getCount()));
            if(moving==0)continue;
            if(old.isEmpty()){grid[i]=stack.copy();grid[i].setCount(moving);}
            else old.grow(moving);
            remaining-=moving;
        }
        return remaining==0;
    }

    @Override public boolean canInteractWith(EntityPlayer player){
        return player==buyer&&trader.canShop(player)&& (trader.world.isRemote
                || trader.getCustomer()==player&&night==trader.shopNight());
    }

    @Override public boolean enchantItem(EntityPlayer player,int id){
        if(trader.world.isRemote||!canInteractWith(player))return false;
        Offer offer=offer(id);
        if(offer==null)return false;
        lastStatus=-1;
        if(id==RARE&&!trader.hasRare(night)){
            sold=true;status=EMPTY;detectAndSendChanges();return false;
        }
        if(isOrder(id)&&serverOrderState()!=1){status=EMPTY;detectAndSendChanges();return false;}
        if(isSmelt(id)&&!trader.hasSmelt(night)){
            smelted=true;status=EMPTY;detectAndSendChanges();return false;
        }
        ItemStack[] slots=new ItemStack[INV_SIZE];
        int debt=offer.cost.getCount();
        for(int i=0;i<INV_SIZE;i++){
            slots[i]=player.inventory.getStackInSlot(i).copy();
            if(debt>0&&offer.accepts(slots[i])){
                int paid=Math.min(debt,slots[i].getCount());slots[i].shrink(paid);debt-=paid;
            }
        }
        if(debt>0){status=LOW;detectAndSendChanges();return false;}
        if(isSmelt(id)||isOrder(id)){
            // Both inputs are reserved in the same inventory snapshot, before adding any output.
            ItemStack fee=isOrder(id)?offer.extra:currency(SMELT_FEE);
            int balanceDue=fee.getCount();
            for(ItemStack slot:slots){
                if(balanceDue==0)break;
                if(match(slot,fee)){
                    int paid=Math.min(balanceDue,slot.getCount());
                    slot.shrink(paid);
                    balanceDue-=paid;
                }
            }
            if(balanceDue>0){status=isOrder(id)?LOW:LOW_FEE;detectAndSendChanges();return false;}
        }
        for(ItemStack item:offer.goods)if(!insert(slots,item)){
            status=FULL;detectAndSendChanges();return false;
        }
        for(int i=0;i<INV_SIZE;i++)player.inventory.setInventorySlotContents(i,slots[i]);
        player.inventory.markDirty();
        if(id==RARE){trader.markRareSold(night);sold=true;}
        if(isSmelt(id)){trader.markSmelted(night);smelted=true;}
        if(isOrder(id))trader.markOrder(night);
        status=isOrder(id)?ORDER_DONE:isSmelt(id)?SMELTED:isSale(id)?SOLD:BOUGHT;
        trader.world.playSound(null,trader.posX,trader.posY,trader.posZ,NecroSounds.GOBLIN_LAUGH,SoundCategory.NEUTRAL,.65F,1.1F);
        detectAndSendChanges();
        return true;
    }

    @Override public void addListener(IContainerListener listener){
        super.addListener(listener);
        listener.sendWindowProperty(this,0,variant);
        listener.sendWindowProperty(this,1,sold?1:0);
        listener.sendWindowProperty(this,2,status);
        listener.sendWindowProperty(this,3,smelted?1:0);
        listener.sendWindowProperty(this,4,orderVariant);
        listener.sendWindowProperty(this,5,serverOrderState());
    }

    @Override public void detectAndSendChanges(){
        super.detectAndSendChanges();
        if(trader.world.isRemote)return;
        int stock=sold?1:0;
        if(lastStock!=stock)for(IContainerListener c:listeners)c.sendWindowProperty(this,1,stock);
        if(lastStatus!=status)for(IContainerListener c:listeners)c.sendWindowProperty(this,2,status);
        int smith=smelted?1:0;
        if(lastSmelt!=smith)for(IContainerListener c:listeners)c.sendWindowProperty(this,3,smith);
        int order=serverOrderState();
        if(lastOrderState!=order)for(IContainerListener c:listeners)c.sendWindowProperty(this,5,order);
        lastOrderState=order;
        lastStock=stock;lastStatus=status;lastSmelt=smith;
    }

    @Override public void updateProgressBar(int id,int value){
        if(id==0)variant=value;
        else if(id==1)sold=value!=0;
        else if(id==2)status=value;
        else if(id==3)smelted=value!=0;
        else if(id==4)orderVariant=value;
        else if(id==5)orderState=value;
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player,int index){
        if(index<0||index>=INV_SIZE)return ItemStack.EMPTY;
        Slot slot=inventorySlots.get(index);
        if(!slot.getHasStack())return ItemStack.EMPTY;
        ItemStack current=slot.getStack(), original=current.copy();
        if(index<27?!mergeItemStack(current,27,36,false):!mergeItemStack(current,0,27,false))return ItemStack.EMPTY;
        if(current.isEmpty())slot.putStack(ItemStack.EMPTY);else slot.onSlotChanged();
        slot.onTake(player,current);
        return original;
    }

    @Override public void onContainerClosed(EntityPlayer player){
        super.onContainerClosed(player);
        if(!trader.world.isRemote)trader.releaseShop(player);
    }
}
