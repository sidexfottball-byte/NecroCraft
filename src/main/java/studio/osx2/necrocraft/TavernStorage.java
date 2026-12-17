package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

/** Server-owned inventory. Network packets for the renderer contain exactly one display item, never the owner's inventory. */
public final class TavernStorage extends TileEntity implements net.minecraft.inventory.ISidedInventory,net.minecraft.world.IInteractionObject {
    private NonNullList<ItemStack> contents=NonNullList.withSize(0,ItemStack.EMPTY);
    private UUID keeper;
    private ItemStack appearance=ItemStack.EMPTY;
    private long opened=-100;
    private int viewers;
    public ItemStack display(){return appearance;}
    public long lastOpen(){return opened;}
    public boolean opened(){return viewers>0;}

    static boolean accepts(String station){
        switch(station){
        case "table":case "round_table":case "side_table":case "desk":case "bar_counter":
        case "serving_cart":case "keg":case "keg_stack":case "barrel_open":case "crate":case "wine_rack":
        case "cupboard":case "wardrobe":case "chest":case "shelf":case "bookshelf":case "apple_basket":
        case "mug":case "plate":case "meat_rack":case "armor_stand":case "weapon_rack":case "shield_wall":
        case "firewood_stack":case "sack_pile":case "hay_bale":case "lectern":return true;
        default:return false;
        }
    }
    // The block may already be gone when we are asked (breakBlock runs after the new state is set), so "air" is a valid answer.
    private String station(){String id=getBlockType().getRegistryName().getResourcePath();return id.startsWith("tavern_")?id.substring(7):"";}
    private void initialize(){
        if(!contents.isEmpty())return;
        int n;
        switch(station()){
            case "mug":case "plate":case "lectern":n=1;break;
            case "chest":case "wardrobe":case "keg_stack":n=27;break;
            default:n=9;
        }
        contents=NonNullList.withSize(n,ItemStack.EMPTY);
    }
    @Override public boolean shouldRefresh(World w,BlockPos p,IBlockState a,IBlockState b){return a.getBlock()!=b.getBlock();}
    @Override public int getSizeInventory(){initialize();return contents.size();}
    @Override public boolean isEmpty(){initialize();for(ItemStack s:contents)if(!s.isEmpty())return false;return true;}
    @Override public ItemStack getStackInSlot(int i){initialize();return contents.get(i);}
    @Override public ItemStack decrStackSize(int i,int n){initialize();ItemStack s=ItemStackHelper.getAndSplit(contents,i,n);if(!s.isEmpty())markDirty();return s;}
    @Override public ItemStack removeStackFromSlot(int i){initialize();ItemStack s=ItemStackHelper.getAndRemove(contents,i);if(!s.isEmpty())markDirty();return s;}
    @Override public void setInventorySlotContents(int i,ItemStack s){initialize();contents.set(i,s);if(s.getCount()>getInventoryStackLimit())s.setCount(getInventoryStackLimit());markDirty();}
    @Override public int getInventoryStackLimit(){return "plate".equals(station())||"mug".equals(station())?1:64;}
    @Override public boolean isUsableByPlayer(EntityPlayer p){return world.getTileEntity(pos)==this && p.getDistanceSqToCenter(pos)<=64 && (keeper==null||keeper.equals(p.getUniqueID()));}
    @Override public void openInventory(EntityPlayer p){if(!world.isRemote){if(viewers++==0){opened=world.getTotalWorldTime();openModel(true);}markDirty();}}
    @Override public void closeInventory(EntityPlayer p){if(!world.isRemote){if(viewers>0 && --viewers==0){opened=world.getTotalWorldTime();openModel(false);}markDirty();}}
    private void openModel(boolean b){
        IBlockState s=world.getBlockState(pos);
        if(s.getPropertyKeys().contains(TavernFurniture.ON)&&s.getBlock()!=TavernFurniture.MUG&&s.getBlock()!=TavernFurniture.PLATE)
            world.setBlockState(pos,s.withProperty(TavernFurniture.ON,b),3);
    }
    @Override public boolean isItemValidForSlot(int i,ItemStack s){return valid(s);}
    private boolean valid(ItemStack s){
        if(s.isEmpty())return true;
        switch(station()){
        case "table":case "round_table":case "side_table":case "bar_counter":case "serving_cart":case "plate":return s.getItem() instanceof ItemFood;
        case "mug":case "shelf":case "wine_rack":case "keg":case "keg_stack":return s.getItem()==Items.POTIONITEM||s.getItem()==Items.GLASS_BOTTLE;
        case "bookshelf":case "lectern":return s.getItem()==Items.BOOK||s.getItem()==Items.WRITABLE_BOOK||s.getItem()==Items.WRITTEN_BOOK||s.getItem()==Items.ENCHANTED_BOOK;
        case "armor_stand":return s.getItem() instanceof ItemArmor;
        case "weapon_rack":return s.getItem() instanceof ItemSword||s.getItem()==Items.BOW||s.getItem()==Items.SHIELD;
        case "shield_wall":return s.getItem()==Items.SHIELD;
        case "apple_basket":return s.getItem()==Items.APPLE||s.getItem()==Items.GOLDEN_APPLE;
        case "firewood_stack":return s.getItem()==net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.LOG)||s.getItem()==net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.LOG2);
        case "hay_bale":return s.getItem()==Items.WHEAT||s.getItem()==Items.WHEAT_SEEDS;
        case "meat_rack":return s.getItem()==Items.BEEF||s.getItem()==Items.PORKCHOP||s.getItem()==Items.CHICKEN||s.getItem()==Items.MUTTON||s.getItem()==Items.RABBIT||s.getItem()==Items.FISH;
        default:return true;
        }
    }
    @Override public int[] getSlotsForFace(net.minecraft.util.EnumFacing side){
        if(keeper!=null)return new int[0];
        int[] slots=new int[getSizeInventory()]; for(int i=0;i<slots.length;i++)slots[i]=i;return slots;
    }
    @Override public boolean canInsertItem(int i,ItemStack s,net.minecraft.util.EnumFacing side){return keeper==null&&valid(s);}
    @Override public boolean canExtractItem(int i,ItemStack s,net.minecraft.util.EnumFacing side){return keeper==null;}
    @Override public int getField(int i){return 0;}
    @Override public int getFieldCount(){return 0;}
    @Override public void setField(int i,int value){}
    @Override public void clear(){initialize();for(int i=0;i<contents.size();i++)contents.set(i,ItemStack.EMPTY);markDirty();}
    @Override public String getName(){return getBlockType().getLocalizedName();}
    @Override public boolean hasCustomName(){return true;}
    @Override public net.minecraft.util.text.ITextComponent getDisplayName(){return new net.minecraft.util.text.TextComponentString(getName());}
    @Override public NBTTagCompound writeToNBT(NBTTagCompound n){super.writeToNBT(n);initialize();n.setInteger("Slots",contents.size());ItemStackHelper.saveAllItems(n,contents);if(keeper!=null)n.setUniqueId("Keeper",keeper);return n;}
    @Override public void readFromNBT(NBTTagCompound n){super.readFromNBT(n);int c=n.getInteger("Slots");contents=NonNullList.withSize(c==1||c==9||c==27?c:0,ItemStack.EMPTY);ItemStackHelper.loadAllItems(n,contents);keeper=n.hasUniqueId("Keeper")?n.getUniqueId("Keeper"):null;}
    @Override public void markDirty(){
        super.markDirty();
        if(world==null||world.isRemote)return;
        appearance=first();
        IBlockState s=world.getBlockState(pos);
        world.notifyBlockUpdate(pos,s,s,3);
    }
    private ItemStack first(){initialize();for(ItemStack s:contents)if(!s.isEmpty()){ItemStack x=s.copy();x.setCount(1);return x;}return ItemStack.EMPTY;}
    @Override public NBTTagCompound getUpdateTag(){
        NBTTagCompound n=new NBTTagCompound();super.writeToNBT(n);
        n.setTag("Display",first().serializeNBT());n.setLong("Opened",opened);n.setInteger("Viewers",viewers);
        return n;
    }
    @Override public void handleUpdateTag(NBTTagCompound n){super.readFromNBT(n); appearance=new ItemStack(n.getCompoundTag("Display"));opened=n.getLong("Opened");viewers=n.getInteger("Viewers");}
    @Override public SPacketUpdateTileEntity getUpdatePacket(){return new SPacketUpdateTileEntity(pos,0,getUpdateTag());}
    @Override public void onDataPacket(NetworkManager m,SPacketUpdateTileEntity p){handleUpdateTag(p.getNbtCompound());}
    @Override public AxisAlignedBB getRenderBoundingBox(){return new AxisAlignedBB(pos).grow(.95,1.1,.95);}

    boolean use(EntityPlayer p,IBlockState state){
        ItemStack held=p.getHeldItemMainhand();
        String n=station();
        if(n.equals("chest") && held.getItem()==net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.TRIPWIRE_HOOK)){
            if(keeper==null)keeper=p.getUniqueID();
            else if(keeper.equals(p.getUniqueID()))keeper=null;
            else {TavernWorkshop.hint(p,"locked");return true;}
            markDirty();
            TavernWorkshop.hint(p,keeper==null?"unlocked":"locked_owner");
            return true;
        }
        if(!isUsableByPlayer(p)){TavernWorkshop.hint(p,"locked");return true;}
        if(n.equals("mug")||n.equals("plate")||n.equals("lectern")){
            ItemStack have=getStackInSlot(0);
            if(!held.isEmpty()&&have.isEmpty()&&valid(held)){
                ItemStack put=held.copy();put.setCount(1);setInventorySlotContents(0,put);
                if(!p.isCreative())held.shrink(1);
            }else if(held.isEmpty()&&!have.isEmpty()){
                if(n.equals("plate") && p.canEat(false)){
                    ItemFood food=(ItemFood)have.getItem();
                    food.onItemUseFinish(removeStackFromSlot(0),world,p);
                }else if(n.equals("mug") && have.getItem()==Items.POTIONITEM){
                    ItemStack change=have.getItem().onItemUseFinish(removeStackFromSlot(0),world,p);
                    setInventorySlotContents(0,change);
                }else TavernWorkshop.give(p,removeStackFromSlot(0));
            }else return true;
            if(state.getPropertyKeys().contains(TavernFurniture.ON))
                world.setBlockState(pos,state.withProperty(TavernFurniture.ON,!isEmpty()),3);
            opened=world.getTotalWorldTime();markDirty();
            TavernWorkshop.sound(world,pos,"dish");return true;
        }
        if(n.equals("apple_basket") && held.isEmpty() && isEmpty()){
            // Preserve the basket's existing renewable food supply; all inserted items still have real ownership.
            return TavernUses.use("apple_basket",world,pos,state,p);
        }
        if((n.equals("keg")||n.equals("keg_stack")||n.equals("wine_rack")) && held.getItem()==Items.GLASS_BOTTLE){
            for(int i=0;i<getSizeInventory();i++){
                if(getStackInSlot(i).getItem()!=Items.POTIONITEM||getStackInSlot(i).getCount()!=1)continue;
                ItemStack drink=decrStackSize(i,1);held.shrink(1);
                setInventorySlotContents(i,new ItemStack(Items.GLASS_BOTTLE));
                TavernWorkshop.give(p,drink);
                opened=world.getTotalWorldTime();markDirty();TavernWorkshop.sound(world,pos,"water");
                return true;
            }
            TavernWorkshop.hint(p,"empty_keg");return true;
        }
        if(n.equals("meat_rack") && valid(held) && !held.isEmpty()){
            for(int i=0;i<getSizeInventory();i++)if(getStackInSlot(i).isEmpty()){
                ItemStack portion=held.copy();portion.setCount(1);held.shrink(1);
                portion.setTagInfo("MugDryAt",new net.minecraft.nbt.NBTTagLong(world.getTotalWorldTime()+2400));
                setInventorySlotContents(i,portion);
                opened=world.getTotalWorldTime();markDirty();TavernWorkshop.sound(world,pos,"cloth");return true;
            }
            TavernWorkshop.hint(p,"rack_full");return true;
        }
        if(n.equals("meat_rack") && held.isEmpty()){
            for(int i=0;i<getSizeInventory();i++){
                ItemStack raw=getStackInSlot(i);
                if(!raw.hasTagCompound()||!raw.getTagCompound().hasKey("MugDryAt")||raw.getTagCompound().getLong("MugDryAt")>world.getTotalWorldTime())continue;
                ItemStack cooked=net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingResult(raw).copy();
                if(cooked.isEmpty())continue;
                cooked.setCount(1);
                // Detached payout, one input consumed, no ore/fuel recipes.
                decrStackSize(i,1);TavernWorkshop.give(p,cooked);opened=world.getTotalWorldTime();markDirty();TavernWorkshop.sound(world,pos,"cloth");return true;
            }
        }
        p.displayGUIChest(this);
        TavernWorkshop.sound(world,pos,"wood");
        return true;
    }
    @Override public String getGuiID(){return "minecraft:chest";}
    @Override public Container createContainer(InventoryPlayer inventory, EntityPlayer player){return new FoodSafeChest(inventory,this,player);}
    private static final class FoodSafeChest extends ContainerChest{
        FoodSafeChest(IInventory bag,TavernStorage inv,EntityPlayer player){
            super(bag,inv,player);
            for(int i=0;i<inv.getSizeInventory();i++){
                final int idx=i;
                net.minecraft.inventory.Slot old=inventorySlots.get(i);
                net.minecraft.inventory.Slot slot=new net.minecraft.inventory.Slot(inv,i,old.xPos,old.yPos){
                    @Override public boolean isItemValid(ItemStack s){return inv.isItemValidForSlot(idx,s);}
                };
                slot.slotNumber=i;inventorySlots.set(i,slot);
            }
        }
        @Override public ItemStack transferStackInSlot(EntityPlayer p,int slot){
            if(slot>=getLowerChestInventory().getSizeInventory()&&!getLowerChestInventory().isItemValidForSlot(0,getSlot(slot).getStack()))return ItemStack.EMPTY;
            return super.transferStackInSlot(p,slot);
        }
    }
}
