package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** One actual HeldTorchLight-compatible torch per participant and saved Grey boulder hall. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class GreyBoulderTorch {
    private static final String CLAIMS="necrocraft.grey_boulder_torches";
    private GreyBoulderTorch(){}

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.world instanceof WorldServer))return;
        WorldServer w=(WorldServer)event.world;
        if(w.playerEntities.isEmpty() || w.getTotalWorldTime()%5!=0)return;
        for(QueenDungeons.Site site:QueenDungeons.sites(w)){
            if(site.variant!=QueenVariant.ABYSS || site.boulders==null || !site.hasRooms())continue;
            AxisAlignedBB hall=site.boulderHall();
            for(EntityPlayer p:w.playerEntities){
                // The actual hall floor surface is slightly below minY on its sculpted blocks.
                if(p.posX<hall.minX||p.posX>=hall.maxX||p.posY<hall.minY-.25||p.posY>=hall.maxY
                        ||p.posZ<hall.minZ||p.posZ>=hall.maxZ||!DungeonParty.fighter(p))continue;
                grant((EntityPlayerMP)p,w.provider.getDimension()+":"+site.home.toLong());
            }
        }
    }

    private static void grant(EntityPlayerMP p,String room){
        NBTTagCompound data=p.getEntityData();
        NBTTagCompound persisted=data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound claims=persisted.getCompoundTag(CLAIMS);
        if(claims.getBoolean(room))return;

        ItemStack torch=new ItemStack(Blocks.TORCH,1);
        // No ground drops, slot swaps, or forced hand changes. A full pack retries in place.
        if(!p.inventory.addItemStackToInventory(torch)||!torch.isEmpty())return;
        claims.setBoolean(room,true);
        persisted.setTag(CLAIMS,claims);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG,persisted);
        p.inventory.markDirty();
        p.inventoryContainer.detectAndSendChanges();
    }
}

