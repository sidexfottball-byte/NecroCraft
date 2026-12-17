package studio.osx2.necrocraft.client;

import net.minecraft.block.Block;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.TavernFurniture;
import studio.osx2.necrocraft.TavernMotion;
import studio.osx2.necrocraft.TavernStorage;

final class TavernMotionRenderer extends TileEntitySpecialRenderer<TavernMotion> {
    private static final ResourceLocation[] TX={tx("cherry"),tx("walnut"),tx("iron"),tx("brass"),tx("claret"),tx("parchment")};
    private final Map<String,List<String[]>> parts=new HashMap<>();
    private final Map<String,ResourceLocation> textures=new HashMap<>();
    private boolean ready;
    private void read(){
        if(ready)return;ready=true;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(Minecraft.getMinecraft().getResourceManager()
                .getResource(new ResourceLocation("necrocraft","models/mug_moving.tsv")).getInputStream(),"UTF-8"))){
            for(String line;(line=r.readLine())!=null;){
                String[] e=line.split("\\t");
                parts.computeIfAbsent(e[0]+e[1],k->new ArrayList<>()).add(e);
            }
        }catch(java.io.IOException e){org.apache.logging.log4j.LogManager.getLogger("NecroCraft").warn("Tavern moving components unavailable",e);}
    }

    private static ResourceLocation tx(String name){return new ResourceLocation("necrocraft","textures/blocks/mug/"+name+".png");}

    @Override public void render(TavernMotion tile,double x,double y,double z,float partial,int damage,float alpha){
        IBlockState s=tile.getWorld().getBlockState(tile.getPos());
        Block block=s.getBlock();
        if(!TavernFurniture.isFurniture(block))return; // block replaced, tile entity not removed yet
        double now=tile.getWorld().getTotalWorldTime()+partial;
        boolean grand=TavernFurniture.grandModel(s,tile.getWorld(),tile.getPos());
        GlStateManager.pushMatrix();
        GlStateManager.translate(x+.5,y,z+.5);
        GlStateManager.rotate(-s.getValue(BlockHorizontal.FACING).getHorizontalAngle()+180,0,1,0);
        GlStateManager.translate(-.5,0,-.5);
        GlStateManager.disableLighting();
        try{
            if(block==TavernFurniture.QUEST_BOARD && grand){bigBoard(tile);return;}
            if(block==TavernFurniture.SHUTTERS){
                double h=grand?1.87:.89;
                float angle=tile.progress(now)*104F;
                for(int sign:new int[]{-1,1}){
                    double x0=sign<0?.065:grand?1.935:.935;
                    double w=grand?.925:.421;
                    GlStateManager.pushMatrix();GlStateManager.translate(x0,.055,.896);
                    GlStateManager.rotate(-sign*angle,0,1,0);
                    double a=sign<0?0:-w;
                    box(1,a,0,-.023,a+w,h,.035);
                    double slat=w/(grand?9:5);
                    for(int i=0;i<(grand?9:5);i++)box(i%2==0?0:1,a+i*slat+.003,.017,-.035,a+(i+1)*slat-.003,h-.014,-.02);
                    for(double k:new double[]{.13,.77})box(2,a-.015,h*k,-.045,a+w+.008,h*k+.051,-.03);
                    double j=sign<0?a+w-.048:a+.024;
                    box(3,j,h*.53,-.075,j+.035,h*.53+.08,-.035);
                    GlStateManager.popMatrix();
                }
            }else if(block==TavernFurniture.WALL_CLOCK){
                double cy=grand?.976:.584;
                double length=grand?.386:.241;
                double time=(tile.getWorld().getWorldTime()%24000+6000+partial)/24000.0;
                hand(.50,cy,.80,-(float)(time*720),length*.63,.023,2);
                hand(.50,cy,.788,-(float)(time*8640),length*.82,.013,3);
                hand(.50,cy,.773,-(float)(time*518400),length*.88,.0075,4);
                box(3,.48,cy-.02,.745,.52,cy+.02,.769);
            }else if(block==TavernFurniture.TAPESTRY && grand){
                // JSON holds the upper drape; a narrow fringe continues from -1 to -1.65.
                double phase=now*.075+(tile.getPos().toLong()&7);
                for(int i=0;i<7;i++){
                    double a=.047+i*.13;double l=(i%2==0?.48:.565)+.023*Math.sin(phase+i*.42);
                    box(4,a,-1-l,.849,a+.127,-.992,.900);
                    box(3,a+.02,-1-l-.046,.841,a+.05,-1-l+.013,.91);
                }
            }
            if(block!=TavernFurniture.SHUTTERS)detail(tile,s,grand,now);
        }finally{GlStateManager.enableLighting();GlStateManager.popMatrix();}
    }

    private static final int[] NOTICE={0x6e8f3d,0xb0802a,0xa23b2c,0x6b3a8f,0x2f6f8f};
    /** The great board: five blocks by three, every notice readable from the hall. Drawn for a north-facing block. */
    private void bigBoard(TavernMotion tile){
        box(tx("walnut"),-2,0.04,.90,3,2.98,1);
        box(tx("oak"),-1.88,.16,.875,2.88,2.86,.905);
        box(tx("brass"),-2,2.90,.855,3,2.98,.905);box(tx("brass"),-2,.04,.855,3,.12,.905);
        box(tx("brass"),-2,.04,.855,-1.92,2.98,.905);box(tx("brass"),2.92,.04,.855,3,2.98,.905);
        box(tx("walnut"),-1.55,2.44,.84,2.55,2.82,.88);
        long day=tile.getWorld().getTotalWorldTime()/24000;
        net.minecraft.client.gui.FontRenderer font=getFontRenderer();
        write(font,net.minecraft.client.resources.I18n.format("necrocraft.board.title"),.5,2.76,.835,.031,0xffd27a,130,true,3);
        int slots=studio.osx2.necrocraft.TavernJobs.SLOTS;
        for(int slot=0;slot<slots;slot++){
            // seen from the front, the first notice is on the left, which is the far +x side
            double right=-1.82+(slots-1-slot)*.935, left=right+.875, mid=(left+right)/2;
            double tilt=slot%2==0?0:.035;
            box(tx("parchment"),right,.25+tilt,.855,left,2.34+tilt,.88);
            box(tx("claret"),mid-.035,2.25+tilt,.835,mid+.035,2.32+tilt,.858);
            write(font,net.minecraft.client.resources.I18n.format("necrocraft.board.slot."+slot),mid,2.21+tilt,.85,.0105,NOTICE[slot],80,true,2);
            int used=write(font,studio.osx2.necrocraft.TavernJobs.cardTitle(tile.getPos(),day,slot),mid,1.93+tilt,.85,.0094,0x2b1a10,88,true,8);
            write(font,studio.osx2.necrocraft.TavernJobs.cardPay(tile.getPos(),day,slot),mid,1.93+tilt-(used+1)*.094,.85,.0088,0x1f6b3a,92,true,7);
        }
    }
    /** Writes wrapped text on a face looking north; returns the number of lines. */
    private int write(net.minecraft.client.gui.FontRenderer font,String text,double midX,double topY,double z,double scale,int color,int wrap,boolean centred,int maxLines){
        java.util.List<String> lines=font.listFormattedStringToWidth(text,wrap);
        GlStateManager.pushMatrix();
        GlStateManager.translate(midX,topY,z);
        GlStateManager.rotate(180,0,1,0);
        GlStateManager.scale(scale,-scale,scale);
        GlStateManager.enableBlend();
        int n=Math.min(maxLines,lines.size());
        for(int i=0;i<n;i++){String line=lines.get(i);font.drawString(line,centred?-font.getStringWidth(line)/2:0,i*10,color);}
        GlStateManager.color(1,1,1,1);
        GlStateManager.popMatrix();
        return n;
    }

    void stock(TavernStorage t,IBlockState s,double now){
        read();
        String key=s.getBlock().getRegistryName().getResourcePath().substring(7);
        boolean grand=TavernFurniture.grandModel(s,t.getWorld(),t.getPos());
        List<String[]> group=parts.get(key+(grand?"1":"0"));
        if(group==null)return;
        double age=Math.max(0,now-t.lastOpen()), d=Math.min(1,age/14);
        d=d*d*(3-2*d);
        float angle=(float)(t.opened()?d:1-d);
        for(String[] e:group){
            GlStateManager.pushMatrix();
            if("chest".equals(key))turn(.5,.519,.806,angle*91,1,0,0);
            else{
                boolean left=(val(e,3)+val(e,6))/2 < ((grand&&"wardrobe".equals(key))?1:.5);
                turn(left?.051:(grand&&"wardrobe".equals(key)?1.95:.95),0,.186,(left?1:-1)*angle*105,0,1,0);
            }
            float spin=Float.parseFloat(e[10]);
            if(spin!=0)turn(val(e,11),val(e,12),val(e,13),spin,e[9].equals("x")?1:0,e[9].equals("y")?1:0,e[9].equals("z")?1:0);
            box(textures.computeIfAbsent(e[2],TavernMotionRenderer::tx),val(e,3),val(e,4),val(e,5),val(e,6),val(e,7),val(e,8));
            GlStateManager.popMatrix();
        }
    }

    private static double val(String[] e,int i){return Double.parseDouble(e[i])/16.0;}
    private void detail(TavernMotion tile,IBlockState s,boolean grand,double now){
        read();
        String key=s.getBlock().getRegistryName().getResourcePath().substring(7);
        double age=tile.age(now), phase=Math.max(0,age);
        double impulse=Math.max(0,1-phase/26);
        double oscillate=Math.sin(phase*.79)*impulse;
        List<String[]> group=parts.get(key+(grand?"1":"0"));
        if(group==null) group=parts.get(key+"0");
        if(group!=null){
            GlStateManager.pushMatrix();
            switch(key){
            case "scales": turn(.5,.546,.5,-(float)(tile.signal()*(11+oscillate*24)),0,0,1);break;
            case "mortar": GlStateManager.translate(.016*oscillate,-.12*Math.abs(oscillate),0);turn(.55,.38,.5,(float)oscillate*42,0,1,0);break;
            case "grindstone": turn(.5,.392,.5,(float)(360*Math.min(2,phase/18)),0,0,1);break;
            case "spinning_wheel":turn(.3506,.388,.5,(float)(360*Math.min(3,phase/16)),0,0,1);break;
            case "loom":GlStateManager.translate(.29*oscillate,-.235*Math.abs(oscillate),0);break;
            case "butcher_block": turn(.756,.754,.5,(float)(65*Math.abs(oscillate)),0,0,1);break;
            case "spit_roast":turn(.5,.59,.5,(float)(360*Math.min(3,phase/18)),1,0,0);break;
            case "globe":turn(.5,.52,.5,(float)(360*Math.min(1,phase/36)),0,1,0);break;
            case "training_dummy":turn(.5,.07,.5,(float)(oscillate*18),1,0,0);break;
            case "banner_pole":turn(.60,.9,.5,(float)(2.1*Math.sin(now*.05)+oscillate*15),1,0,0);break;
            case "herb_bundle":turn(.5,.63,.5,(float)(2.7*Math.sin(now*.053)+oscillate*12),1,0,0);break;
            case "sign_mug":case "sign_sword":turn(.5,grand?1.038:.75,grand?.43:.5,(float)(2*Math.sin(now*.05)+19*oscillate),0,0,1);break;
            default:break;
            }
            for(String[] e:group){
                GlStateManager.pushMatrix();
                float spin=Float.parseFloat(e[10]);
                if(spin!=0)turn(val(e,11),val(e,12),val(e,13),spin,e[9].equals("x")?1:0,e[9].equals("y")?1:0,e[9].equals("z")?1:0);
                box(textures.computeIfAbsent(e[2],TavernMotionRenderer::tx),val(e,3),val(e,4),val(e,5),val(e,6),val(e,7),val(e,8));
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
        }
        if(impulse<=0)return;
        switch(key){
        case "scales":
            if(tile.signal()>0){
                double w=.08+.08*tile.signal(), h=.2+.08*tile.signal();
                box(tx("iron"),.179-w,.265,.5-w,.179+w,h,.5+w);
            }
            break;
        case "alchemy_table":
            for(int i=0;i<5;i++){
                double q=(phase/9+i*.23)%1., a=.738+Math.sin(phase*.19+i)*.086;
                box(tx(i%2==0?"glass":"jade"),a,.81+q*.5,.405,a+.026,.836+q*.5,.434);
            }break;
        case "quest_board":case "menu_board":
            GlStateManager.pushMatrix();turn(.5,.5,.75,(float)(-oscillate*32),0,1,0);
            box(tx("script"),.18,.25,key.equals("quest_board")?.75:.285,.46,.54,key.equals("quest_board")?.79:.3);GlStateManager.popMatrix();break;
        case "wall_mirror":
            double f=.18+phase*.025;
            GlStateManager.pushMatrix();turn(f,.51,.788,16,0,0,1);
            box(tx("silver"),f,.18,.768,f+.028,.86,.784);GlStateManager.popMatrix();break;
        case "forge":case "bread_oven":case "cooking_pot":case "anvil":
            for(int i=0;i<7;i++){
                double q=(phase/13+i*.11)%1,x=.47+(i-3)*q*.082,y=.33+q*.91,z=.45+((i%3)-1)*q*.39;
                box(tx(key.equals("cooking_pot")?"glass":"fire"),x,y,z,x+.018,y+.042,z+.02);
            }break;
        case "bath_tub":case "wash_basin":
            double v=key.equals("bath_tub")?.542:.77;
            for(int i=0;i<8;i++){
                double a=i*Math.PI*.25,j=.12+phase*.012;
                double x=.5+Math.cos(a)*j,z=.49+Math.sin(a)*j;
                box(tx("water"),x,v+Math.abs(oscillate)*.11,z,x+.023,v+.015+Math.abs(oscillate)*.11,z+.024);
            }break;
        case "bed":case "hay_bed":case "rug":
            double top=key.equals("bed")?.48:key.equals("rug")?.043:.246;
            double z=key.equals("rug")?.39:.35;
            double wx=key.equals("rug")?.22+impulse*.1:.38;
            box(tx(key.equals("hay_bed")?"hay":"claret"),wx,top,z,.88,top+.011,z+.29);break;
        case "lute":
            for(int i=0;i<3;i++){
                double x=.5+(i-1)*.037+.014*Math.sin(phase*1.83+i)*impulse;
                box(3,x,.153,.18,x+.01,.161,.928);
            }break;
        case "map_table":
            box(tx("chart"),.25,.875,.23,.87,.896,.88);break;
        case "dice_board":
            for(int n=0;n<2;n++){
                int k=n==0?(int)tile.signal()/8:(int)tile.signal()%8;
                double x=.29+n*.27, y=.134+Math.abs(oscillate)*.17;
                GlStateManager.pushMatrix();turn(x+.05,y+.04,.495,(float)(oscillate*105),1,1,0);
                box(tx("bone"),x,y,.445,x+.10,y+.1,.545);
                for(int i=0;i<k;i++){double a=x+.02+(i%2)*.056,b=.463+(i/2)*.028;box(tx("coal"),a,y+.1,b,a+.014,y+.101,b+.012);}
                GlStateManager.popMatrix();
            }break;
        case "chess_table":
            double xx=.19+.091*tile.signal(),zz=.51+.23*impulse;
            box(tx("bone"),xx,.79,zz,xx+.077,.886,zz+.077);break;
        case "antlers":
            double y=grand?.86:.558;
            box(tx("brass"),.46,y,.56,.54,y+.06,.58);break;
        default:break;
        }
    }
    private static void turn(double x,double y,double z,float ang,int a,int b,int c){
        GlStateManager.translate(x,y,z);GlStateManager.rotate(ang,a,b,c);GlStateManager.translate(-x,-y,-z);
    }

    private void hand(double x,double y,double z,float angle,double length,double thick,int t){
        GlStateManager.pushMatrix();GlStateManager.translate(x,y,z);GlStateManager.rotate(angle,0,0,1);
        box(t,-thick,-.027,-.004,thick,length,.004);GlStateManager.popMatrix();
    }
    private void box(int tex,double a,double b,double c,double d,double e,double f){
        box(TX[tex],a,b,c,d,e,f);
    }
    private void box(ResourceLocation tex,double a,double b,double c,double d,double e,double f){
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
        Tessellator t=Tessellator.getInstance();BufferBuilder q=t.getBuffer();
        q.begin(GL11.GL_QUADS,DefaultVertexFormats.POSITION_TEX_COLOR);
        face(q,a,b,c,a,e,c,d,e,c,d,b,c,.92f);
        face(q,d,b,f,d,e,f,a,e,f,a,b,f,.91f);
        face(q,a,b,f,a,e,f,a,e,c,a,b,c,.75f);
        face(q,d,b,c,d,e,c,d,e,f,d,b,f,.75f);
        face(q,a,e,c,a,e,f,d,e,f,d,e,c,1f);
        face(q,a,b,f,a,b,c,d,b,c,d,b,f,.55f);
        t.draw();
    }
    private static void face(BufferBuilder b,double a,double y,double c,double d,double e,double f,double g,double h,double i,double j,double k,double l,float light){
        b.pos(a,y,c).tex(0,1).color(light,light,light,1).endVertex();b.pos(d,e,f).tex(0,0).color(light,light,light,1).endVertex();
        b.pos(g,h,i).tex(1,0).color(light,light,light,1).endVertex();b.pos(j,k,l).tex(1,1).color(light,light,light,1).endVertex();
    }
}
