package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.FontRenderer;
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
    private long frame;
    private float dt;

    void open() { branch=page=0; selected=null; }
    private static String text(String key,Object... args) { return SummonWheel.text(key,args); }
    private List<ServantType> list() { return SOULS.get(BRANCHES[branch]); }
    private int pages() { return Math.max(1,(list().size()+PAGE_SIZE-1)/PAGE_SIZE); }
    void scroll(int direction) { page=Math.max(0,Math.min(pages()-1,page+direction)); }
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
        button(mc,0,text("root"),83,72,88,20,x,y,true,true,BestiaryStyle.PAPER);
        drawRect(104,92,106,234,0xff8b654c);
        for(int i=0;i<BRANCHES.length;i++) {
            int top=105+i*27, color=SummonWheel.color(BRANCHES[i]);
            drawRect(105,top+10,123,top+12,i==branch?color:0xff896447);
            RitualGilding.gem(105,top+11,3,i==branch?color:0xff8d6a50);
            button(mc,1+i,I18n.format("necrocraft.bestiary.tab."+TITLES[i]),122,top,88,22,x,y,i==branch,true,color);
        }
        drawRect(215,84,216,248,0xff6e5143);
        List<ServantType> list=list();
        for(int i=0;i<PAGE_SIZE && page*PAGE_SIZE+i<list.size();i++) {
            ServantType t=list.get(page*PAGE_SIZE+i);
            boolean available=SummonWheel.known(t);
            int top=78+i*25;
            drawRect(216,top+10,227,top+11,t==selected?accent:0xff79573e);
            button(mc,6+i,SummonWheel.name(t),225,top,79,20,x,y,t==selected,true,available?accent:BestiaryStyle.MUTED);
        }
        button(mc,12,"‹",226,231,22,20,x,y,false,page>0,BestiaryStyle.PAPER);
        button(mc,13,"›",282,231,22,20,x,y,false,page+1<pages(),BestiaryStyle.PAPER);
        label(f,(page+1)+"/"+pages(),265,237,32,BestiaryStyle.BODY_TEXT);
        String title=selected==null?text("pick_soul"):SummonWheel.name(selected);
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
        label(f,text("slots",SummonWheel.KEY.getDisplayName()),454,172,218,BestiaryStyle.PAPER);
        for(int i=0;i<SummonLayout.SLOTS;i++) {
            ServantType assigned=SummonWheel.at(i);
            button(mc,14+i,Integer.toString(i+1),slotX(i),188,38,35,x,y,assigned!=null && assigned==selected,
                    assigned!=null || SummonWheel.known(selected),assigned==null?BestiaryStyle.MUTED:SummonWheel.color(assigned.category));
            if(assigned!=null) {
                RitualGilding.gem(slotX(i)+19,217,2,SummonWheel.color(assigned.category));
                label(f,SummonWheel.name(assigned),slotX(i)+19,228,40,BestiaryStyle.BODY_TEXT);
            }
        }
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
            if(branch!=i) { branch=i; page=0; selected=null; }
            return false;
        }
        if(hit(x,y,226,231,22,20)) scroll(-1);
        else if(hit(x,y,282,231,22,20)) scroll(1);
        else for(int i=0;i<PAGE_SIZE && page*PAGE_SIZE+i<list().size();i++) if(hit(x,y,225,78+i*25,79,20)) {
            selected=list().get(page*PAGE_SIZE+i); break;
        }
        return false;
    }
}
