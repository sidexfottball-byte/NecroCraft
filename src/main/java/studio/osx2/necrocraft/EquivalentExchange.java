package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class EquivalentExchange {
    public static final int ALTAR=9, OPEN=0, SUCCESS=1, NO_ESSENCE=2, NO_ROOM=3, INVALID=4, USED=5, CANCEL=255;
    public static final int CHOICES=3, PRICE=1;
    private static final int[] COUNTS={2,4,12};
    private static final Map<EntityPlayerMP, Offer> OFFERS=new WeakHashMap<>();
    private static long serial;
    private EquivalentExchange() {}

    public static ItemStack cost() { return new ItemStack(SpiderQueenLoot.essence(QueenVariant.VOID),PRICE); }
    public static ItemStack reward(int choice) {
        if (choice<0 || choice>=CHOICES) return ItemStack.EMPTY;
        Item item=choice==0?ForgeRegistries.ITEMS.getValue(new ResourceLocation(NecroCraft.ID,"queen_void_woven_silk"))
                :choice==1?Items.DIAMOND:Items.EXPERIENCE_BOTTLE;
        return item==null?ItemStack.EMPTY:new ItemStack(item,COUNTS[choice]);
    }

    static void open(EntityPlayerMP p,EntityEchoVault altar) {
        if (!valid(p,altar)) return;
        if (altar.echoSite().exchangeDone) { EntityEchoVault.tell(p,"exchange.used"); return; }
        Offer offer=new Offer(altar,++serial,p.world.getTotalWorldTime()+20*90);
        OFFERS.put(p,offer);
        BestiaryProgressNetwork.exchangeState(p,offer.token,OPEN);
    }

    static void respond(EntityPlayerMP p,long token,int choice) {
        Offer offer=OFFERS.get(p);
        if (offer==null || offer.token!=token) { if (choice!=CANCEL) result(p,token,INVALID); return; }
        if (choice==CANCEL) { OFFERS.remove(p); return; }
        if (!valid(p,offer.altar) || p.world.getTotalWorldTime()>=offer.until) {
            OFFERS.remove(p); result(p,token,INVALID); return;
        }
        QueenDungeons.Site site=offer.altar.echoSite();
        if (site.exchangeDone) { OFFERS.remove(p); result(p,token,USED); return; }
        ItemStack payment=cost(), product=reward(choice);
        if (product.isEmpty()) { result(p,token,INVALID); return; }
        ItemStack[] snapshot=new ItemStack[p.inventory.mainInventory.size()];
        for(int i=0;i<snapshot.length;i++) snapshot[i]=p.inventory.mainInventory.get(i).copy();
        int limit=p.inventory.getInventoryStackLimit(), emptyCapacity=Math.min(limit,product.getMaxStackSize());
        int[] essence=new int[snapshot.length];
        int[] capacity=new int[snapshot.length];
        for(int i=0;i<snapshot.length;i++) {
            ItemStack s=snapshot[i];
            if (!s.isEmpty() && s.getItem()==payment.getItem()) essence[i]=s.getCount();
            if (s.isEmpty()) capacity[i]=emptyCapacity;
            else if (ItemStack.areItemsEqual(s,product) && ItemStack.areItemStackTagsEqual(s,product))
                capacity[i]=Math.max(0,Math.min(limit,s.getMaxStackSize())-s.getCount());
        }
        ExchangePacking.Purchase purchase=ExchangePacking.purchase(essence,PRICE,capacity,product.getCount(),emptyCapacity);
        int source=purchase.paymentSlot;
        if (source<0) { result(p,token,NO_ESSENCE); return; }
        int[] plan=purchase.placements;
        if (plan==null) { result(p,token,NO_ROOM); return; }
        snapshot[source].shrink(PRICE);
        for(int i=0;i<plan.length;i++) if(plan[i]>0) {
            if (snapshot[i].isEmpty()) { snapshot[i]=product.copy(); snapshot[i].setCount(plan[i]); }
            else snapshot[i].grow(plan[i]);
        }
        // All checks and the commit run together on the server thread.
        for(int i=0;i<snapshot.length;i++) if (plan[i]>0 || i==source)
            p.inventory.mainInventory.set(i,snapshot[i].isEmpty()?ItemStack.EMPTY:snapshot[i]);
        p.inventory.markDirty();
        p.inventoryContainer.detectAndSendChanges();
        WorldServer w=p.getServerWorld();
        QueenDungeons.completeExchange(w,site);
        OFFERS.remove(p);
        EntityEchoVault e=offer.altar;
        w.playSound(null,e.posX,e.posY,e.posZ,SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,SoundCategory.BLOCKS,.75F,1.16F);
        w.spawnParticle(EnumParticleTypes.END_ROD,e.posX,e.posY+1.14,e.posZ,24,.37,.41,.37,.02);
        result(p,token,SUCCESS);
    }

    private static boolean valid(EntityPlayerMP p,EntityEchoVault e) {
        return e!=null && e.role()==ALTAR && !e.isDead && p.world==e.world && p.isEntityAlive() && !p.isSpectator()
                && !p.isCreative() && !p.isRiding() && p.world.getEntityByID(e.getEntityId())==e
                && p.getServer().getPlayerList().getPlayerByUUID(p.getUniqueID())==p
                && p.getDistanceSq(e)<=20 && p.canEntityBeSeen(e) && e.echoSite()!=null && e.echoSite().selectionDone;
    }
    private static void result(EntityPlayerMP p,long token,int code) { BestiaryProgressNetwork.exchangeState(p,token,code); }
    private static final class Offer {
        final EntityEchoVault altar;
        final long token,until;
        Offer(EntityEchoVault altar,long token,long until) { this.altar=altar; this.token=token; this.until=until; }
    }
}
