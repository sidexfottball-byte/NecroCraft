package studio.osx2.necrocraft.client;

import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.PetOrders;
import studio.osx2.necrocraft.SquadRules;

import java.util.List;
import java.util.UUID;

final class SquadScreen extends PetPanel {
    /** Button ids of the squad rows, clear of the order buttons. */
    private static final int ROW=20;
    private final long opened=System.nanoTime();
    private final Object world, player;
    private final SquadClient.Row[] displayed=new SquadClient.Row[SquadRules.LIMIT];
    private UUID selected;
    private SquadClient.Row pressedNumber,pressedTarget;
    private boolean armed;
    private long changed;

    SquadScreen(Object world,Object player) {this.world=world;this.player=player;}

    @Override public void updateScreen() {
        if(mc.world!=world || mc.player!=player || mc.player==null || !mc.player.isEntityAlive()) mc.displayGuiScreen(null);
    }

    @Override public void drawScreen(int x,int y,float partial) {
        start(x,y);
        try {
            List<SquadClient.Row> rows=SquadClient.rows();
            label(SquadClient.text("title"),276,17,280,BestiaryStyle.PAPER);
            label(SquadClient.text("count",rows.size(),Math.max(rows.size(),SystemClient.slotLimit())),502,17,65,BestiaryStyle.MUTED);
            frame(13,35,201,205,0x99122846,LINE);
            frame(221,35,318,205,0x99122846,LINE);
            java.util.Arrays.fill(displayed,null);
            SquadClient.Row active=SquadClient.find(selected);
            if(active==null) {selected=null;armed=false;}
            for(int i=0;i<rows.size();i++) {
                SquadClient.Row row=rows.get(i);
                int slot=row.number-1;
                displayed[slot]=row;
                // More than five rows are drawn closer together.
                boolean tight=rows.size()>SquadRules.BASE;
                int middle=tight?13:17;
                int top=45+i*(tight?28:39)+(int)((1-WheelMotion.stagger(System.nanoTime(),opened,i))*9);
                button(ROW+slot,"",22,top,183,tight?27:36,true,row==active);
                SquadClient.portrait(mc,row,42,top+middle,22,14);
                label("#"+row.number+"  "+row.name(),123,top+(tight?2:5),136,BestiaryStyle.PAPER);
                SquadClient.health(row,60,top+(tight?12:17),134,4);
                String info=row.data.loaded()?SquadClient.order(row)+(row.far()?"  /  "+row.status():""):row.status();
                label(info,126,top+(tight?18:25),135,SquadClient.color(row));
                if(row==active) PetIcons.shine(mc,42,top+middle,29,age(),.5F);
            }
            if(rows.isEmpty()) label(SquadClient.text(SquadClient.fresh()?"empty":"sync"),113,132,178,BestiaryStyle.MUTED);
            if(active==null) {
                label(SquadClient.text("select"),380,128,285,BestiaryStyle.MUTED);
            } else {
                long now=System.nanoTime();
                float blink=(float)WheelMotion.pulse(now,changed);
                floor(273,118,25,age(),CYAN);
                SquadClient.portrait(mc,active,273,86,58,(float)(18+Math.sin(age()*1.8)*22));
                PetIcons.shine(mc,273,86,68,age(),.47F+.38F*blink);
                label("#"+active.number+"  "+active.name(),423,51,207,BestiaryStyle.PAPER);
                label(active.status(),423,67,207,SquadClient.color(active));
                if(active.data.loaded()) {
                    label(String.format(java.util.Locale.ROOT,"♥ %.1f / %.1f",active.data.health,active.data.maxHealth),423,82,206,BestiaryStyle.PAPER);
                    SquadClient.health(active,328,96,190,5);
                    label(SquadClient.order(active),423,107,206,RitualGilding.mix(SquadClient.color(active),0xffffdf96,
                            (float)WheelMotion.pulse(now,active.orderChanged)));
                }
                for(int action=PetOrders.FOLLOW;action<=PetOrders.PASSIVE;action++) {
                    button(5+action,SquadClient.command(action),235+action%2*145,131+action/2*27,139,23,
                            SquadRules.permitted(action,active.data.flags),active.data.loaded()&&active.data.order==action);
                }
                // Recall and call work at any distance; the other orders still need the pet close by.
                button(9,armed?SquadClient.text("confirm"):SquadClient.command(PetOrders.RECALL),235,190,139,24,true,armed);
                if(armed) button(10,I18n.format("gui.cancel"),380,190,139,24,true,false);
                else button(13,SquadClient.text("call_one"),380,190,139,24,true,false);
                label(SquadClient.text(SquadRules.reachable(active.data.flags)?"addressed":"approach",SquadRules.RANGE),380,231,287,BestiaryStyle.MUTED);
            }
            button(11,SquadClient.text("call"),22,244,183,20,!rows.isEmpty(),false);
            boolean protect=SquadClient.protection;
            button(12,SquadClient.text(protect?"protection_on":"protection_off"),235,244,284,20,SquadClient.fresh(),protect);
        } finally {end();}
    }

    @Override protected void mouseClicked(int x,int y,int button) {
        if(button!=0) return;
        int hovered=hoveredButton();
        pressedNumber=hovered>=ROW && hovered<ROW+displayed.length?displayed[hovered-ROW]:null;
        // Freeze the identities shown at mouse-down; a roster packet may arrive before release.
        pressedTarget=SquadClient.find(selected);
        super.mouseClicked(x,y,button);
    }

    @Override protected void mouseReleased(int x,int y,int button) {
        if(button!=0) return;
        super.mouseReleased(x,y,button);
        pressedNumber=pressedTarget=null;
    }

    @Override void choose(int index,int mouseButton) {
        if(mouseButton!=0) return;
        if(index==11) {
            if(!SquadClient.rows().isEmpty()) BestiaryProgressNetwork.callSquad();
            return;
        }
        if(index==12) {
            if(SquadClient.fresh()) BestiaryProgressNetwork.setPetProtection(!SquadClient.protection);
            return;
        }
        if(index>=ROW) {
            SquadClient.Row row=displayed[index-ROW];
            if(row==null || row!=pressedNumber || SquadClient.find(row.data.id)!=row) return;
            selected=row.data.id;armed=false;changed=System.nanoTime();return;
        }
        SquadClient.Row row=SquadClient.find(selected);
        if(row==null || row!=pressedTarget) return;
        if(index==10) {armed=false;return;}
        if(index==13) {armed=false;BestiaryProgressNetwork.squadOrder(row.data.id,studio.osx2.necrocraft.SquadStatus.CALL);return;}
        int action=index-5;
        if(action!=PetOrders.RECALL && !SquadRules.permitted(action,row.data.flags)) return;
        if(action==PetOrders.RECALL && !armed) {armed=true;return;}
        armed=false;
        BestiaryProgressNetwork.squadOrder(row.data.id,action);
    }
}
