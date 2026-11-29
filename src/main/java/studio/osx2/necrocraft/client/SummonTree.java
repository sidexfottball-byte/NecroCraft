package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.BestiaryKills;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.ServantType.Category;
import studio.osx2.necrocraft.SummonLayout;
import net.minecraft.util.ResourceLocation;

final class SummonTree extends Gui {
    private static final Category[] BRANCHES=Category.values();
    private static final String[] TITLES={"animals","companions","undead","monsters","bosses"};
    private static final int PAGE_SIZE=6;
    private static final EnumMap<Category,List<ServantType>> SOULS=new EnumMap<>(Category.class);
    static {
        for(Category c:BRANCHES) SOULS.put(c,new ArrayList<>());
        for(ServantType t:ServantType.values()) SOULS.get(t.category).add(t);
    }
    private int branch,page;
    private ServantType selected;
    private final float[] lights=new float[20];
    private final ServantType[] shownSlots=new ServantType[SummonLayout.SLOTS];
    private final long[] slotEffects=new long[SummonLayout.SLOTS];
    private boolean captureSlots;
    private long opened,branchAt,detailAt;
    private double cursorY;
    private int pageDirection=1;
    private long frame;
    private float dt;

    void open() {
        branch=page=0; selected=null; opened=branchAt=detailAt=System.nanoTime();
        cursorY=116; captureSlots=true; pageDirection=1;
        java.util.Arrays.fill(lights,0);
    }
    private static String text(String key,Object... args) { return SummonWheel.text(key,args); }
    private List<ServantType> list() { return SOULS.get(BRANCHES[branch]); }
    private int pages() { return Math.max(1,(list().size()+PAGE_SIZE-1)/PAGE_SIZE); }
    void scroll(int direction) {
        int next=Math.max(0,Math.min(pages()-1,page+direction));
        if(next!=page) { page=next; pageDirection=Integer.signum(direction); branchAt=System.nanoTime(); }
    }
    private static int slotX(int i) { return 349+i*43; }
    private static boolean hit(int x,int y,int l,int top,int w,int h) { return x>=l && x<l+w && y>=top && y<top+h; }
    private void label(FontRenderer f,String text,int x,int y,int max,int color) {
        if(f.getStringWidth(text)>max) text=f.trimStringToWidth(text,max-f.getStringWidth("…"))+"…";
        drawCenteredString(f,text,x,y,color);
    }
    private void button(Minecraft mc,int id,String title,int l,int y,int w,int h,int x,int my,boolean active,boolean enabled,int color) {
        lights[id]=RitualGilding.ease(lights[id],hit(x,my,l,y,w,h)&&enabled?1:active?.55F:0,dt,15);
        RitualGilding.button(mc,l,y,w,h,lights[id],enabled);
        label(mc.fontRenderer,title,l+w/2,y+(h-8)/2,w-12,color);
    }
    void draw(Minecraft mc,int x,int y,Map<ResourceLocation,Integer> counts) {
        long now=System.nanoTime(); dt=(float)Math.min(.06,WheelMotion.seconds(now-frame)); frame=now;
        FontRenderer f=mc.fontRenderer;
        int accent=SummonWheel.color(BRANCHES[branch]);
        label(f,text("tree"),320,36,340,BestiaryStyle.PAPER);
        RitualGilding.panel(mc,75,59,239,209);
        RitualGilding.panel(mc,333,59,242,209);
        cursorY=RitualGilding.ease((float)cursorY,116+branch*27,dt,13);
        double age=WheelMotion.seconds(now-opened);
        button(mc,0,text("root"),83,72,88,20,x,y,true,true,BestiaryStyle.PAPER);
        drawRect(104,92,106,234,0xff8b654c);
        for(int i=0;i<BRANCHES.length;i++) {
            int top=105+i*27, color=SummonWheel.color(BRANCHES[i]);
            button(mc,1+i,I18n.format("necrocraft.bestiary.tab."+TITLES[i]),122,top,88,22,x,y,i==branch,true,color);
            float shine=lights[1+i];
            drawRect(105,top+10,123,top+12,RitualGilding.mix(0xff896447,color,shine));
            RitualGilding.gem(105,top+11,3,RitualGilding.mix(0xff8d6a50,color,shine));
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(105,cursorY,0);
        RitualGilding.gem(0,0,2,RitualGilding.mix(accent,0xfffff0bf,(float)(.54+.24*Math.sin(age*5))));
        GlStateManager.popMatrix();
        double spark=WheelMotion.ease((Math.sin(age*3.6)+1)*.5);
        GlStateManager.pushMatrix();
        GlStateManager.translate(108+spark*10,cursorY,0);
        RitualGilding.gem(0,0,1,0xffefd194);
        GlStateManager.popMatrix();
        drawRect(215,84,216,248,0xff6e5143);
        List<ServantType> list=list();
        for(int i=0;i<PAGE_SIZE && page*PAGE_SIZE+i<list.size();i++) {
            ServantType t=list.get(page*PAGE_SIZE+i);
            boolean available=SummonWheel.known(t);
            int top=78+i*25;
            double reveal=WheelMotion.stagger(now,branchAt,i);
            drawRect(216,top+10,217+(int)(10*reveal),top+11,t==selected?accent:0xff79573e);
            GlStateManager.pushMatrix();
            GlStateManager.translate((reveal-1)*7*pageDirection,0,0);
            button(mc,6+i,SummonWheel.name(t),225,top,79,20,x,y,t==selected,true,
                    RitualGilding.mix(0xffa58d7e,available?accent:BestiaryStyle.MUTED,(float)reveal));
            GlStateManager.popMatrix();
        }
        button(mc,12,"‹",226,231,22,20,x,y,false,page>0,BestiaryStyle.PAPER);
        button(mc,13,"›",282,231,22,20,x,y,false,page+1<pages(),BestiaryStyle.PAPER);
        label(f,(page+1)+"/"+pages(),265,237,32,BestiaryStyle.BODY_TEXT);
        String title=selected==null?text("pick_soul"):SummonWheel.name(selected);
        double detail=WheelMotion.stagger(now,detailAt,0);
        GlStateManager.pushMatrix();
        GlStateManager.translate((1-detail)*6*pageDirection,0,0);
        label(f,title,454,81,213,accent);
        if(selected==null) {
            label(f,text("select_branch"),454,111,212,BestiaryStyle.BODY_TEXT);
        } else {
            int goal=BestiaryKills.requiredKills(selected.id), kills=counts.getOrDefault(selected.id,0);
            boolean available=SummonWheel.known(selected);
            label(f,text("detail",selected.manaCost,selected.armySlots),454,106,212,BestiaryStyle.PAPER);
            label(f,text(available?"assign":"locked"),454,126,212,available?accent:BestiaryStyle.MUTED);
            if(!available) label(f,text(selected.isQueen()&&kills>=goal?"tame":"kills",Math.min(kills,goal),goal),454,141,212,BestiaryStyle.BODY_TEXT);
        }
        GlStateManager.popMatrix();
        label(f,text("slots",SummonWheel.KEY.getDisplayName()),454,172,218,BestiaryStyle.PAPER);
        for(int i=0;i<SummonLayout.SLOTS;i++) {
            ServantType assigned=SummonWheel.at(i);
            if(captureSlots) { shownSlots[i]=assigned; slotEffects[i]=0; }
            else if(shownSlots[i]!=assigned) { shownSlots[i]=assigned; slotEffects[i]=now; }
            double pulse=slotEffects[i]==0?0:WheelMotion.pulse(now,slotEffects[i]);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0,-2*Math.sin(pulse*Math.PI),0);
            button(mc,14+i,Integer.toString(i+1),slotX(i),188,38,35,x,y,assigned!=null && assigned==selected,
                    assigned!=null || SummonWheel.known(selected),assigned==null?BestiaryStyle.MUTED:SummonWheel.color(assigned.category));
            if(assigned!=null) {
                RitualGilding.gem(slotX(i)+19,217,2,SummonWheel.color(assigned.category));
                label(f,SummonWheel.name(assigned),slotX(i)+19,228,40,BestiaryStyle.BODY_TEXT);
            }
            if(pulse>0) {
                int rim=RitualGilding.mix(0xff655041,0xffffe0a1,(float)pulse);
                GlStateManager.pushMatrix();
                GlStateManager.translate(slotX(i)+19,188,0);
                GlStateManager.scale(pulse,pulse,1);
                RitualGilding.gem(0,0,2,rim);
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
        }
        captureSlots=false;
        label(f,text("slot_hint"),454,249,223,BestiaryStyle.BODY_TEXT);
        button(mc,19,I18n.format("necrocraft.bestiary.reference.back"),76,279,106,20,x,y,false,true,BestiaryStyle.PAPER);
        RitualGilding.button(mc,333,279,242,24,.25F,true);
        label(f,text("wheel_hint",SummonWheel.KEY.getDisplayName()),454,287,228,BestiaryStyle.PAPER);
    }
    boolean click(int x,int y,int mouse) {
        if(mouse!=0 && mouse!=1) return false;
        for(int i=0;i<SummonLayout.SLOTS;i++) if(hit(x,y,slotX(i),188,38,35)) {
            if(mouse==1 && SummonWheel.at(i)!=null) BestiaryProgressNetwork.assignSummonSlot(i,null);
            else if(mouse==0 && SummonWheel.known(selected)) BestiaryProgressNetwork.assignSummonSlot(i,selected);
            return false;
        }
        if(mouse!=0) return false;
        if(hit(x,y,76,279,106,20)) return true;
        for(int i=0;i<BRANCHES.length;i++) if(hit(x,y,122,105+i*27,88,22)) {
            if(branch!=i) { pageDirection=Integer.signum(i-branch); branch=i; page=0; selected=null; branchAt=detailAt=System.nanoTime(); }
            return false;
        }
        if(hit(x,y,226,231,22,20)) scroll(-1);
        else if(hit(x,y,282,231,22,20)) scroll(1);
        else for(int i=0;i<PAGE_SIZE && page*PAGE_SIZE+i<list().size();i++) if(hit(x,y,225,78+i*25,79,20)) {
            ServantType choice=list().get(page*PAGE_SIZE+i);
            if(choice!=selected) { selected=choice; detailAt=System.nanoTime(); }
            break;
        }
        return false;
    }
}
