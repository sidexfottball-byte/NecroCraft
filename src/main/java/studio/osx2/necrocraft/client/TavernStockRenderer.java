package studio.osx2.necrocraft.client;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import studio.osx2.necrocraft.TavernStorage;

/** Item display is synchronized from the server with a single visual copy, never extra game entities. */
final class TavernStockRenderer extends TileEntitySpecialRenderer<TavernStorage> {
    private final TavernMotionRenderer cabinet = new TavernMotionRenderer();
    @Override public void render(TavernStorage t,double x,double y,double z,float partial,int damage,float alpha){
        IBlockState s=t.getWorld().getBlockState(t.getPos());
        if(!studio.osx2.necrocraft.TavernFurniture.isFurniture(s.getBlock()))return; // block replaced, tile entity not removed yet
        String key=s.getBlock().getRegistryName().getResourcePath().substring(7);
        if(key.equals("chest")||key.equals("wardrobe")||key.equals("cupboard")){
            GlStateManager.pushMatrix();GlStateManager.translate(x+.5,y,z+.5);
            GlStateManager.rotate(-s.getValue(BlockHorizontal.FACING).getHorizontalAngle()+180,0,1,0);
            GlStateManager.translate(-.5,0,-.5);
            GlStateManager.disableLighting();
            try{cabinet.stock(t,s,t.getWorld().getTotalWorldTime()+partial);}
            finally{GlStateManager.enableLighting();GlStateManager.popMatrix();}
        }
        ItemStack stack=t.display();
        if(stack.isEmpty())return;
        String n=s.getBlock().getRegistryName().getResourcePath().substring(7);
        double xx=0,yy=.74,zz=-.29,scale=.35;
        boolean flat=false;
        switch(n){
        case "mug":yy=.30;zz=0;scale=.17;flat=true;break;
        case "plate":yy=.20;zz=0;scale=.33;flat=true;break;
        case "table":case "round_table":case "side_table":case "bar_counter":case "desk":case "serving_cart":case "apple_basket":yy=.91;zz=0;scale=.32;flat=true;break;
        case "wardrobe":case "cupboard":case "crate":case "chest":if(!t.opened())return;yy=.66;scale=.49;break;
        case "shelf":case "bookshelf":xx=-.19;yy=.72;zz=.05;scale=.28;break;
        case "keg":case "keg_stack":case "barrel_open":if(!t.opened()&&t.getWorld().getTotalWorldTime()+partial-t.lastOpen()>23)return;yy=.91;zz=-.23;scale=.32;break;
        case "armor_stand":yy=1.28;zz=.08;scale=.64;break;
        case "meat_rack":yy=.71;zz=-.22;scale=.33;break;
        case "lectern": yy=.83;zz=-.16;scale=.58;flat=true;break;
        case "shield_wall": yy=.68;zz=.01;scale=.69;break;
        case "hay_bale":case "sack_pile":case "firewood_stack":if(!t.opened())return;yy=.97;zz=.04;scale=.3;break;
        default:break;
        }
        double age=t.getWorld().getTotalWorldTime()+partial-t.lastOpen();
        double pulse=age<22?Math.sin(Math.max(0,age)/22*Math.PI):0;
        GlStateManager.pushMatrix();
        try{
            GlStateManager.translate(x+.5,y+yy+pulse*.11,z+.5);
            GlStateManager.rotate(-s.getValue(BlockHorizontal.FACING).getHorizontalAngle()+180,0,1,0);
            GlStateManager.translate(xx,0,zz);
            if(flat)GlStateManager.rotate(90,1,0,0);
            GlStateManager.rotate((float)pulse*23,0,1,0);
            GlStateManager.scale(scale,scale,scale);
            Minecraft.getMinecraft().getRenderItem().renderItem(stack,ItemCameraTransforms.TransformType.FIXED);
        }finally{GlStateManager.popMatrix();}
    }
}
