package studio.osx2.necrocraft;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

final class GoblinTrophyUses {
    private static final String PREFIX="necrocraft.trophy.";
    private static final String RALLY="NecroGoblinTotemWaypoint";
    private GoblinTrophyUses() {}

    static boolean use(EntityGoblinProp prop,EntityPlayer p,EnumHand hand) {
        if(p.isSpectator())return false;
        int kind=prop.kind();
        if(kind!=EntityGoblinProp.TOTEM && kind!=EntityGoblinProp.HANGING && kind!=EntityGoblinProp.BONES && kind!=EntityGoblinProp.SKULLS)
            return false;
        ItemStack held=p.getHeldItem(hand);
        boolean crush=kind==EntityGoblinProp.BONES && held.getItem()==Items.BONE;
        if(!held.isEmpty() && !crush)return false;
        if(prop.world.isRemote)return true;
        switch(kind) {
            case EntityGoblinProp.TOTEM:
                NBTTagCompound data=p.getEntityData(), saved=data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
                NBTTagCompound mark=saved.getCompoundTag(RALLY);
                if(p.isSneaking()) {
                    mark=new NBTTagCompound(); mark.setLong("Pos",prop.getPosition().toLong());
                    mark.setInteger("Dim",p.dimension);
                    saved.setTag(RALLY,mark); data.setTag(EntityPlayer.PERSISTED_NBT_TAG,saved);
                    tell(p,"totem.set");
                } else if(!mark.hasKey("Pos",4)) tell(p,"totem.hint");
                else if(mark.getInteger("Dim")!=p.dimension) tell(p,"totem.dimension");
                else {
                    BlockPos pos=BlockPos.fromLong(mark.getLong("Pos"));
                    tell(p,"totem.coordinates",pos.getX(),pos.getY(),pos.getZ());
                }
                return true;
            case EntityGoblinProp.HANGING:
            case EntityGoblinProp.SKULLS:
                if(prop.swingTrophy()) {
                    boolean skulls=kind==EntityGoblinProp.SKULLS;
                    prop.world.playSound(null,prop.posX,prop.posY-1,prop.posZ,
                            skulls?SoundEvents.ENTITY_SKELETON_AMBIENT:SoundEvents.ENTITY_SKELETON_HURT,
                            SoundCategory.BLOCKS,skulls?1.1F:.35F,skulls?.77F:.9F);
                    tell(p,skulls?"skulls":"hanging");
                }
                return true;
            case EntityGoblinProp.BONES:
                if(!crush) {tell(p,"bones");return true;}
                held.shrink(1);
                GoblinFurnishingUses.giveOrDrop(p,new ItemStack(Items.DYE,3,15));
                prop.playSound(SoundEvents.BLOCK_GRAVEL_BREAK,.5F,1.15F);
                tell(p,"bones.crush");
                return true;
            default:return false;
        }
    }

    static boolean usePike(World w,BlockPos pos,IBlockState state,EntityPlayer p,EnumHand hand,EnumFacing face) {
        if(hand!=EnumHand.MAIN_HAND || p.isSpectator() || !p.getHeldItem(hand).isEmpty())return false;
        if(!w.isRemote) {
            EnumFacing facing=state.getValue(BlockHorizontal.FACING);
            if(p.isSneaking() && w.isBlockModifiable(p,pos) && p.canPlayerEdit(pos,face,p.getHeldItem(hand))) {
                EnumFacing next=facing.rotateY();
                if(w.setBlockState(pos,state.withProperty(BlockHorizontal.FACING,next),3)){
                    facing=next;
                    w.playSound(null,pos,SoundEvents.BLOCK_WOOD_PLACE,SoundCategory.BLOCKS,.5F,1.2F);
                }
            }
            tell(p,"pike",new TextComponentTranslation(PREFIX+"direction."+facing.getName()));
        }
        return true;
    }

    private static void tell(EntityPlayer p,String key,Object... args) {
        p.sendStatusMessage(new TextComponentTranslation(PREFIX+key,args),true);
    }
}
