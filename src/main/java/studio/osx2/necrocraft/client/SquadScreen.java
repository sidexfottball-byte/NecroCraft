package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.PetGear;
import studio.osx2.necrocraft.PetOrders;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SquadRules;
import studio.osx2.necrocraft.SquadStatus;

import java.util.List;
import java.util.UUID;

/**
 * The one window of the servants: the squad on the left, everything about the chosen one on the right and the orders for
 * all of them below. It opens by its key and by a click on a servant in the world.
 */
public final class SquadScreen extends PetPanel {
    private static final int TREE=0,MODE=5,BREATH=6,SCOUT=7,RECALL=8,CALL=9,GEAR=10,CALL_ALL=15,RECALL_ALL=16,THIEF=17,
            GOBLIN=20,PROTECT=27,FOREIGN=28,ROW=32;
    private static final EntityEquipmentSlot[] SLOTS={EntityEquipmentSlot.MAINHAND,EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST,EntityEquipmentSlot.LEGS,EntityEquipmentSlot.FEET};
    private static final String[] GEAR_NAMES={"sword","helmet","chest","legs","boots"};
    private final long opened=System.nanoTime();
    private final Object world, player;
    private final SquadClient.Row[] displayed=new SquadClient.Row[SquadRules.LIMIT];
    private UUID selected,pressedTarget;
    private SquadClient.Row pressedNumber;
    private long changed,cooldown,nextInspect;
    /** What the server told about the chosen servant: its entity number, its order and what it can do. */
    private int petId=-1,petOrder,mask;
    private boolean ready;

    SquadScreen(Object world,Object player) {this.world=world;this.player=player;}

    /** The server's answer about a servant: the first one after a click on it opens the window. */
    public static void receive(INetHandler connection,int id,UUID uuid,int order,int mask) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.world==null || mc.player==null || mc.getConnection()!=connection) return;
            Entity e=mc.world.getEntityByID(id);
            if(!(e instanceof EntityLiving) || !uuid.equals(e.getUniqueID())) return;
            if((mask&512)!=0 && mc.currentScreen==null) {
                SquadScreen screen=new SquadScreen(mc.world,mc.player);
                screen.select(uuid);
                screen.learn(id,order,mask);
                mc.displayGuiScreen(screen);
            } else if((mask&512)==0 && mc.currentScreen instanceof SquadScreen) {
                SquadScreen screen=(SquadScreen)mc.currentScreen;
                if(screen.world==mc.world && uuid.equals(screen.selected)) screen.learn(id,order,mask);
            }
        });
    }

    private void learn(int id,int order,int flags) {petId=id;petOrder=order;mask=flags;ready=true;}

    private void select(UUID id) {
        selected=id;changed=System.nanoTime();
        petId=-1;petOrder=mask=0;ready=false;nextInspect=0;
    }

    private EntityLiving pet() {
        Entity e=petId<0?null:mc.world.getEntityByID(petId);
        return e instanceof EntityLiving && e.isEntityAlive() && e.getUniqueID().equals(selected)?(EntityLiving)e:null;
    }

    /** Whether the chosen servant is close and in sight, as the server demands for most orders. */
    private boolean near(EntityLiving pet) {
        SquadClient.Row row=SquadClient.find(selected);
        return pet!=null && SquadRules.within(mc.player.getDistanceSq(pet)) && mc.player.canEntityBeSeen(pet)
                && (row==null || SquadRules.reachable(row.data.flags));
    }

    @Override public void updateScreen() {
        if(mc.world!=world || mc.player!=player || !mc.player.isEntityAlive() || mc.player.isSpectator()) {
            mc.displayGuiScreen(null);return;
        }
        // With a single servant there is nothing to choose.
        List<SquadClient.Row> rows=SquadClient.rows();
        if(selected==null && rows.size()==1) select(rows.get(0).data.id);
        if(selected==null || System.nanoTime()<nextInspect) return;
        EntityLiving pet=pet();
        if(pet==null) {
            ready=false;
            for(EntityLiving candidate:mc.world.getEntitiesWithinAABB(EntityLiving.class,
                    mc.player.getEntityBoundingBox().grow(SquadRules.RANGE),e->selected.equals(e.getUniqueID()) && e.isEntityAlive())) {
                pet=candidate;petId=candidate.getEntityId();break;
            }
        }
        if(!ready && near(pet)) {
            nextInspect=System.nanoTime()+750_000_000L;
            BestiaryProgressNetwork.petAction(petId,selected,PetOrders.INSPECT,0);
        }
    }

    @Override public void drawScreen(int x,int y,float partial) {
        start(x,y);
        try {
            List<SquadClient.Row> rows=SquadClient.rows();
            label(SquadClient.text("title"),276,17,280,BestiaryStyle.PAPER);
            label(SquadClient.text("count",rows.size(),Math.max(rows.size(),SystemClient.slotLimit())),502,17,65,BestiaryStyle.MUTED);
            frame(13,35,201,205,0x99122846,LINE);
            frame(221,35,318,205,0x99122846,LINE);
            drawList(rows);
            SquadClient.Row active=SquadClient.find(selected);
            if(active==null) label(rows.isEmpty()?SquadClient.text("empty_hint",SummonWheel.KEY.getDisplayName()):SquadClient.text("select"),380,128,300,BestiaryStyle.MUTED);
            else drawServant(active);
            button(CALL_ALL,SquadClient.text("call"),22,244,90,20,!rows.isEmpty(),false);
            button(RECALL_ALL,SquadClient.text("recall_all"),115,244,90,20,!rows.isEmpty(),false);
            boolean protect=SquadClient.protection;
            button(PROTECT,SquadClient.text(protect?"mine_safe":"mine_hit"),227,244,152,20,SquadClient.fresh(),protect);
            button(FOREIGN,SquadClient.text(SquadClient.foreign?"others_hit":"others_safe"),383,244,152,20,SquadClient.fresh(),SquadClient.foreign);
        } finally {end();}
    }

    private void drawList(List<SquadClient.Row> rows) {
        java.util.Arrays.fill(displayed,null);
        if(rows.isEmpty()) {
            label(SquadClient.text(SquadClient.fresh()?"empty":"sync"),113,132,178,BestiaryStyle.MUTED);
            return;
        }
        // More than five rows are drawn closer together.
        boolean tight=rows.size()>SquadRules.BASE;
        int middle=tight?13:17;
        for(int i=0;i<rows.size();i++) {
            SquadClient.Row row=rows.get(i);
            int slot=row.number-1;
            displayed[slot]=row;
            boolean chosen=row.data.id.equals(selected);
            int top=45+i*(tight?28:39)+(int)((1-WheelMotion.stagger(System.nanoTime(),opened,i))*9);
            button(ROW+slot,"",22,top,183,tight?27:36,true,chosen);
            SquadClient.portrait(mc,row,42,top+middle,22,14);
            label("#"+row.number+"  "+row.name(),123,top+(tight?2:5),136,BestiaryStyle.PAPER);
            SquadClient.health(row,60,top+(tight?12:17),134,4);
            String info=row.data.loaded()?SquadClient.order(row)+(row.far()?"  /  "+row.status():""):row.status();
            label(info,126,top+(tight?18:25),135,SquadClient.color(row));
            if(chosen) PetIcons.shine(mc,42,top+middle,29,age(),.5F);
        }
    }

    private void drawServant(SquadClient.Row row) {
        EntityLiving pet=pet();
        boolean enabled=ready && near(pet);
        float blink=(float)WheelMotion.pulse(System.nanoTime(),changed);
        if(pet!=null) SquadClient.copyAppearance(pet,SquadClient.preview(mc,row));
        SquadClient.portrait(mc,row,256,68,52,(float)(18+Math.sin(age()*1.8)*22));
        PetIcons.shine(mc,256,68,60,age(),.4F+.4F*blink);
        label("#"+row.number+"  "+row.name(),408,42,236,BestiaryStyle.PAPER);
        label(row.status(),408,54,236,SquadClient.color(row));
        if(row.data.loaded()) {
            label(String.format(java.util.Locale.ROOT,"♥ %.1f / %.1f",row.data.health,row.data.maxHealth),408,66,236,BestiaryStyle.PAPER);
            SquadClient.health(row,296,77,224,5);
            label(SquadClient.order(row),408,86,236,SquadClient.color(row));
        }
        int order=enabled?petOrder:row.data.order;
        for(int action=PetOrders.FOLLOW;action<=PetOrders.PASSIVE;action++)
            button(1+action,SquadClient.command(action),227+action*78,99,74,20,
                    SquadRules.permitted(action,row.data.flags),row.data.loaded()&&order==action);
        button(MODE,text(enabled && (mask&1024)==0?"manual":"auto"),227,122,152,20,enabled,enabled && (mask&1024)!=0);
        button(BREATH,text("breath"),383,122,152,20,enabled && (mask&64)!=0,false);
        if(enabled) drawSpecial(pet,row.type());
        else {
            label(SquadClient.text("approach_near",SquadRules.RANGE),380,166,300,BestiaryStyle.MUTED);
            label(SquadClient.text("approach_always"),380,179,300,BestiaryStyle.MUTED);
        }
        // Calling and recalling work at any distance.
        button(CALL,SquadClient.text("call_one"),227,215,100,20,true,false);
        button(RECALL,SquadClient.command(PetOrders.RECALL),331,215,100,20,true,false);
        button(TREE,text("tree"),435,215,100,20,enabled && row.type()!=null,false);
    }

    /** What only this kind of servant has: gear, the errands of the thief and the goblin, the parrot's flight. */
    private void drawSpecial(EntityLiving pet,ServantType type) {
        if(type==ServantType.PARROT) button(SCOUT,text("scout"),227,150,308,24,(mask&128)!=0,false);
        else if(type==ServantType.THIEF) {
            studio.osx2.necrocraft.SoulProgress soul=BestiaryClient.petSoul(type.id);
            for(int i=0;i<3;i++) button(THIEF+i,I18n.format("necrocraft.thief.menu."+i),227+i*104,146,100,20,soul.thiefRank(i)>0,false);
            // 24 and 25 are the vagrant's two raids.
            for(int i=0;i<2;i++) button(GOBLIN+4+i,I18n.format("necrocraft.thief.menu.raid"+i),227,168+i*22,308,20,true,false);
        } else if(type==ServantType.GOBLIN) {
            for(int i=0;i<2;i++) button(GOBLIN+i,I18n.format("necrocraft.goblin.menu."+i),227+i*156,146,152,20,true,false);
            button(GOBLIN+6,I18n.format("necrocraft.goblin.menu.4"),227,168,308,20,true,false);
            for(int i=0;i<2;i++) button(GOBLIN+2+i,I18n.format("necrocraft.goblin.menu."+(2+i)),227+i*156,190,152,20,true,false);
        } else if(PetGear.supports(type)) {
            for(int i=0;i<SLOTS.length;i++) {
                int left=232+i*61;
                button(GEAR+i,"",left,148,51,34,true,(mask&(1<<i))!=0);
                ItemStack stack=pet.getItemStackFromSlot(SLOTS[i]);
                ItemStack offer=PetGear.source(mc.player,i);
                int primary=left+(offer.isEmpty()?25:16);
                if(stack.isEmpty()) PetIcons.icon(mc,10+i,primary-10,155,20,0xff8fb4d8);
                else itemInFrame(stack,primary,165,16);
                if(!offer.isEmpty()) {
                    drawRect(left+30,158,left+46,174,0xff347bb8);
                    drawRect(left+31,159,left+45,173,0xff0a1a31);
                    itemInFrame(offer,left+38,166,12);
                }
                label(text(GEAR_NAMES[i]),left+25,185,52,PAPER);
            }
            label(text("gear_help"),380,200,306,MUTED);
        } else label(text("no_gear"),380,170,306,MUTED);
    }

    @Override protected void mouseClicked(int x,int y,int button) {
        if(button!=0 && button!=1) return;
        int hovered=hoveredButton();
        pressedNumber=hovered>=ROW && hovered<ROW+displayed.length?displayed[hovered-ROW]:null;
        // Freeze the identities shown at mouse-down; a roster packet may arrive before release.
        pressedTarget=selected;
        super.mouseClicked(x,y,button);
    }

    @Override protected void mouseReleased(int x,int y,int button) {
        super.mouseReleased(x,y,button);
        pressedNumber=null;
        pressedTarget=null;
    }

    @Override protected void keyTyped(char character,int key) throws java.io.IOException {
        if(key==SquadClient.KEY.getKeyCode()) {mc.displayGuiScreen(null);return;}
        if(key==Keyboard.KEY_UP || key==Keyboard.KEY_DOWN) {
            List<SquadClient.Row> rows=SquadClient.rows();
            int current=-1;
            for(int i=0;i<rows.size();i++) if(rows.get(i).data.id.equals(selected)) current=i;
            int next=SquadRules.adjacent(current,rows.size(),key==Keyboard.KEY_UP?-1:1);
            if(next>=0) select(rows.get(next).data.id);
            return;
        }
        super.keyTyped(character,key);
    }

    @Override void choose(int index,int mouseButton) {
        boolean gear=index>=GEAR && index<GEAR+SLOTS.length;
        if(mouseButton!=0 && !gear) return;
        if(index==CALL_ALL) {
            if(!SquadClient.rows().isEmpty()) BestiaryProgressNetwork.callSquad();
            return;
        }
        if(index==RECALL_ALL) {
            if(!SquadClient.rows().isEmpty()) {selected=null;BestiaryProgressNetwork.requestRecall();}
            return;
        }
        if(index==PROTECT) {
            if(SquadClient.fresh()) BestiaryProgressNetwork.setPetProtection(!SquadClient.protection);
            return;
        }
        if(index==FOREIGN) {
            if(SquadClient.fresh()) BestiaryProgressNetwork.setForeignPetHits(!SquadClient.foreign);
            return;
        }
        if(index>=ROW) {
            SquadClient.Row row=displayed[index-ROW];
            if(row!=null && row==pressedNumber && SquadClient.find(row.data.id)==row) select(row.data.id);
            return;
        }
        SquadClient.Row row=SquadClient.find(selected);
        if(row==null || !row.data.id.equals(pressedTarget)) return;
        if(index==CALL) {BestiaryProgressNetwork.squadOrder(selected,SquadStatus.CALL);return;}
        if(index==RECALL) {
            BestiaryProgressNetwork.squadOrder(selected,PetOrders.RECALL);
            selected=null;
            return;
        }
        if(index>=1 && index<=4) {
            if(SquadRules.permitted(index-1,row.data.flags)) {
                BestiaryProgressNetwork.squadOrder(selected,index-1);
                // Ask again, so that the lit order is the new one.
                ready=false;nextInspect=System.nanoTime()+250_000_000L;
            }
            return;
        }
        EntityLiving pet=pet();
        if(!ready || !near(pet)) return;
        if(index==TREE) {mc.displayGuiScreen(SystemScreen.petTree(this,ServantType.of(pet),null,pet));return;}
        if(index>=THIEF && index<THIEF+3) {
            BestiaryProgressNetwork.requestUseSkill(ServantType.THIEF.id,index-THIEF);mc.displayGuiScreen(null);
            return;
        }
        if(index>=GOBLIN && index<=GOBLIN+6) {
            // 20-23 are the gatherer's four orders, 26 its fifth, 24 and 25 the vagrant's two raids.
            BestiaryProgressNetwork.petAction(petId,selected,PetOrders.GOBLIN,index==GOBLIN+6?4:index<GOBLIN+4?index-GOBLIN:index-GOBLIN-4);
            mc.displayGuiScreen(null);
            return;
        }
        if(System.nanoTime()<cooldown) return;
        cooldown=System.nanoTime()+220_000_000L;
        if(gear) BestiaryProgressNetwork.petAction(petId,selected,mouseButton==1?PetOrders.REMOVE:PetOrders.EQUIP,index-GEAR);
        else if(index==MODE) BestiaryProgressNetwork.petAction(petId,selected,PetOrders.MODE,0);
        else if(index==BREATH) BestiaryProgressNetwork.petAction(petId,selected,PetOrders.BREATH,0);
        else if(index==SCOUT) {
            BestiaryProgressNetwork.petAction(petId,selected,PetOrders.SCOUT,0);
            mc.displayGuiScreen(null);
        }
    }
}
