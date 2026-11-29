package studio.osx2.necrocraft.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SoulProgress;

final class PetTreeScreen extends PetPanel {
    private static final String[] STATS={"vitality","power","ward","agility","breath"};
    private static final int[] X={61,119,177,235,293}, Y={103,146,163,146,103};
    private static final int[] COLORS={0xfff497a0,0xffecad70,0xffa5c7e7,0xff9bd3ac,0xffd5a8e7};
    private final GuiScreen back;
    private final ServantType type;
    private final BestiaryPreview entry;

    private SoulProgress soul;
    private int node=5,pending=-1,lastRank,rankedNode=-1;
    private boolean abilities,confirm;
    private KeyBinding editing;
    private String bindingError;
    private long previewAt,clickedAt,requestedAt;
    private EntityLivingBase model;

    PetTreeScreen(GuiScreen back,ServantType type,BestiaryPreview entry,EntityLiving live) {
        this.back=back;this.type=type;this.entry=entry;
        if(live!=null && live.world!=null) {
            EntityLiving replica=type.create(live.world);
            for(net.minecraft.inventory.EntityEquipmentSlot slot:net.minecraft.inventory.EntityEquipmentSlot.values())
                replica.setItemStackToSlot(slot,live.getItemStackFromSlot(slot).copy());
            model=replica;
        }
        soul=BestiaryClient.petSoul(type.id);
        if(type.hasSkills()) {node=0;abilities=true;}
    }
    @Override public void initGui() {BestiaryProgressNetwork.requestProgress();}
    @Override public void updateScreen() {
        SoulProgress next=BestiaryClient.petSoul(type.id);
        if(pending>=0 && next.rank(pending)>lastRank) {rankedNode=pending;pending=-1;pulsed=System.nanoTime();}
        if(pending>=0 && System.nanoTime()-requestedAt>2_000_000_000L) pending=-1;
        soul=next;
    }
    @Override public void drawScreen(int x,int y,float partial) {
        start(x,y);
        long now=System.nanoTime();
        double age=age();
        if(model==null && mc.world!=null) model=entry==null?type.create(mc.world):entry.createModel(mc.world);
        label(text("tree")+"  •  "+SummonWheel.name(type),276,17,494,BestiaryStyle.PAPER);
        RitualGilding.panel(mc,14,38,326,187);
        RitualGilding.panel(mc,350,38,188,187);
        button(10,text("traits"),26,48,143,23,true,!abilities);
        button(11,text("abilities"),183,48,143,23,type.hasSkills(),abilities);
        int accent=COLORS[node%5];
        for(int i=0;i<5;i++) {
            int shade=RitualGilding.mix(0xff785240,accent,(float)(.28+.28*Math.sin(age*4-i*.8)));
            drawRect(Math.min(177,X[i]),83,Math.max(177,X[i])+1,84,shade);
            drawRect(X[i],84,X[i]+1,Y[i]-11,shade);
            RitualGilding.gem(X[i],83,2,shade);
        }
        int branch=node%5;
        double path=(age*.85)%1;
        double horizontal=Math.abs(X[branch]-177), vertical=Y[branch]-94;
        double distance=(horizontal+vertical)*path;
        double sx=177+Math.signum(X[branch]-177)*Math.min(horizontal,distance);
        double sy=83+Math.max(0,distance-horizontal);
        GlStateManager.pushMatrix();
        GlStateManager.translate(sx,sy,0);
        RitualGilding.gem(0,0,1,RitualGilding.mix(accent,0xffffedc4,(float)Math.sin(Math.PI*path)));
        GlStateManager.popMatrix();
        for(int i=0;i<5;i++) {
            int index=abilities?i:5+i;
            boolean selected=node==index;
            int px=X[i],py=Y[i];
            button(i,"",px-23,py-16,46,39,true,selected);
            boolean unlocked=soul.level()>=SoulProgress.requiredLevel(index);
            double pop=selected?Math.sin(Math.PI*WheelMotion.ease(WheelMotion.seconds(now-clickedAt)/.30))*.09:0;
            float flash=index==rankedNode?(float)WheelMotion.pulse(now,pulsed):0;
            float glow=unlocked?Math.max(flash,highlight(i)*(selected?.92F:.48F)):0;
            GlStateManager.pushMatrix();
            GlStateManager.translate(px,py+2,0);
            double zoom=1+pop+highlight(i)*.08+flash*.12;
            GlStateManager.scale(zoom,zoom,1);
            PetIcons.icon(mc,abilities?5+i:i,-15,-15,30,unlocked?0xffffffff:0xffa89890);
            PetIcons.shine(mc,0,0,34,age+i*.49,glow);
            GlStateManager.popMatrix();
            label(soul.rank(index)+" / "+SoulProgress.maxRank(index),px,py+25,49,selected?accent:BestiaryStyle.PAPER);
        }
        label(text("points",soul.level(),soul.freePoints()),177,207,305,BestiaryStyle.PAPER);
        label(title(),444,49,166,accent);
        if(previewAt!=0) {
            double clock=WheelMotion.seconds(now-previewAt);
            double p=Math.min(1,clock/2.5);
            preview(p,accent);
            if(p==1) previewAt=0;
        } else {
            String description=description();
            java.util.List<String> lines=fontRenderer.listFormattedStringToWidth(description,158);
            float factor=Math.min(1,83F/Math.max(1,10*lines.size()));
            GlStateManager.pushMatrix();GlStateManager.translate(444,66,0);GlStateManager.scale(factor,factor,1);
            for(int i=0;i<lines.size();i++) label(lines.get(i),0,i*10,158,BestiaryStyle.PAPER);
            GlStateManager.popMatrix();
        }
        label(text("rank_cost",SoulProgress.requiredLevel(node),SoulProgress.cost(node)),444,156,168,BestiaryStyle.MUTED);
        button(12,text("preview"),361,171,166,21,true,previewAt!=0);
        boolean can=soul.canRaise(node) && pending<0;
        button(13,text(pending>=0?"pending":confirm?"confirm":"improve"),361,196,166,21,can,confirm);
        if(pulsed!=0 && WheelMotion.pulse(now,pulsed)>0) {
            int r=(int)(4*WheelMotion.pulse(now,pulsed));
            RitualGilding.gem(444,220,r,0xffffe8ad);
        }
        button(14,text("back"),26,234,132,23,true,false);
        KeyBinding binding=abilities?BestiaryClient.skillBinding(type,node):null;
        if(binding!=null) button(16,editing!=null?text("press_key"):text("bind_key",binding.getDisplayName()),174,234,215,23,true,editing!=null);
        else if(back instanceof BestiaryScreen && type.hasSkills()) button(15,text("bindings"),174,234,152,23,true,false);
        if(bindingError!=null) label(bindingError,466,241,138,0xffffa58e);
        end();
    }
    private void preview(double p,int color) {
        double wave=Math.sin(p*Math.PI);
        int mode=node%5, x=436;
        boolean flight=abilities && type==ServantType.PARROT && node==1;
        if(mode==3 || flight) x+= (int)(wave*25);
        int y=140-(int)(flight?wave*35:mode==3?wave*9:0);
        floor(442,141,36,p*10,color);
        model(model,x,y,flight?25:40,(float)(-28+wave*54));
        if(!abilities && (mode==0 || mode==4)) {
            int fill=mode==0?32+(int)(p*24):23+(int)(p*20);
            drawRect(415,77,474,82,0xff3d2934);
            drawRect(416,78,416+fill,81,color);
        }
        if(!abilities && mode==2) {
            double impact=Math.max(0,1-Math.abs(p-.60)*6);
            PetIcons.icon(mc,2,x+17-(int)(impact*3),y-36-(int)(impact*3),20+(int)(impact*7),0xffffffff);
        }
        if(flight) {
            int mark=446+(int)(wave*19);
            drawRect(mark-7,128,mark+8,129,color);
            drawRect(mark,123,mark+1,134,color);
        }
        for(int i=0;i<7;i++) {
            double a=i*2*Math.PI/7+p*8;
            int r=(int)(19+wave*19);
            int px=x+(int)(Math.cos(a)*r), py=y-22+(int)(Math.sin(a)*r*.46);
            if(mode==1 && !flight) {px=x+(int)(18+p*51);py=y-17+i*2;}
            if(mode==0 || mode==4) py-= (int)(wave*15);
            RitualGilding.gem(px,py,1+i%2,color);
        }
        label(text("simulation"),444,66,168,BestiaryStyle.MUTED);
    }
    private String skillKey() {
        return "necrocraft.bestiary.skill."+(type.isQueen()?QueenVariant.CRIMSON.soulId:type.id).getResourcePath()+"."+(node+1);
    }
    private String title() {return abilities?I18n.format(skillKey()):text(STATS[node-5]);}
    private String description() {
        if(!abilities) return text(STATS[node-5]+"_desc");
        String key=skillKey()+".description";
        return I18n.format(I18n.hasKey(key)?key:"necrocraft.bestiary.skill.description_missing");
    }
    @Override void choose(int index,int button) {
        if(button!=0) return;
        if(index==16 && abilities) {
            editing=BestiaryClient.skillBinding(type,node);bindingError=null;KeyBinding.unPressAllKeys();return;
        }
        editing=null;bindingError=null;
        if(index<5 || index==10 || index==11) {
            if(index>=10) {abilities=index==11;node=abilities?0:5;}
            else node=index+(abilities?0:5);
            clickedAt=System.nanoTime();confirm=false;previewAt=0;
        } else if(index==12) {previewAt=System.nanoTime();confirm=false;}
        else if(index==13 && pending<0 && soul.canRaise(node)) {
            if(!confirm) {confirm=true;return;}
            confirm=false;pending=node;lastRank=soul.rank(node);requestedAt=System.nanoTime();
            BestiaryProgressNetwork.requestRank(type.id,node);
        } else if(index==14) mc.displayGuiScreen(back);
        else if(index==15 && back instanceof BestiaryScreen) {
            ((BestiaryScreen)back).openLegacyPetSkills(abilities?node:0);mc.displayGuiScreen(back);
        }
    }
    @Override protected void keyTyped(char ch,int code) throws java.io.IOException {
        if(editing!=null) {
            if(code==Keyboard.KEY_ESCAPE) {editing=null;bindingError=null;KeyBinding.unPressAllKeys();}
            else if(code!=Keyboard.KEY_NONE && !KeyModifier.isKeyCodeModifier(code)) {
                KeyModifier modifier=KeyModifier.getActiveModifier();
                bindingError=BestiaryKeyConflicts.problem(mc.gameSettings,editing,code,modifier);
                if(bindingError==null) {
                    editing.setKeyModifierAndCode(modifier,code);
                    KeyBinding.resetKeyBindingArrayAndHash();mc.gameSettings.saveOptions();
                    KeyBinding.unPressAllKeys();editing=null;
                }
            }
        } else if(code==Keyboard.KEY_ESCAPE) {if(confirm) confirm=false;else mc.displayGuiScreen(back);}
        else super.keyTyped(ch,code);
    }
}
