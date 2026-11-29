package studio.osx2.necrocraft.client;

import net.minecraft.client.resources.I18n;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.PetOrders;
import studio.osx2.necrocraft.SquadRules;

import java.util.List;
import java.util.UUID;

final class SquadScreen extends PetPanel {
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
            label(SquadClient.text("count",rows.size(),SquadRules.LIMIT),502,17,65,BestiaryStyle.MUTED);
            RitualGilding.button(mc,13,35,201,218,0,true);
            RitualGilding.button(mc,221,35,318,218,0,true);
            java.util.Arrays.fill(displayed,null);
            SquadClient.Row active=SquadClient.find(selected);
            if(active==null) {selected=null;armed=false;}
            for(int i=0;i<rows.size();i++) {
                SquadClient.Row row=rows.get(i);
                int slot=row.number-1;
                displayed[slot]=row;
                int top=45+i*39+(int)((1-WheelMotion.stagger(System.nanoTime(),opened,i))*9);
                button(slot,"",22,top,183,36,true,row==active);
                SquadClient.portrait(mc,row,42,top+17,22,14);
                label("#"+row.number+"  "+row.name(),123,top+5,136,BestiaryStyle.PAPER);
                SquadClient.health(row,60,top+17,134,4);
                String info=row.data.loaded()?SquadClient.order(row)+(row.far()?"  /  "+row.status():""):row.status();
                label(info,126,top+25,135,SquadClient.color(row));
                if(row==active) PetIcons.shine(mc,42,top+17,29,age(),.5F);
            }
            if(rows.isEmpty()) label(SquadClient.text(SquadClient.fresh()?"empty":"sync"),113,132,178,BestiaryStyle.MUTED);
            if(active==null) {
                label(SquadClient.text("select"),380,128,285,BestiaryStyle.MUTED);
            } else {
                long now=System.nanoTime();
                float blink=(float)WheelMotion.pulse(now,changed);
                floor(273,118,25,age(),0xffe5b977);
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
                boolean canRecall=SquadRules.permitted(PetOrders.RECALL,active.data.flags);
                if(!canRecall) armed=false;
                button(9,armed?SquadClient.text("confirm"):SquadClient.command(PetOrders.RECALL),235,190,139,24,canRecall,armed);
                if(armed) button(10,I18n.format("gui.cancel"),380,190,139,24,true,false);
                label(SquadClient.text(canRecall?"addressed":"approach",SquadRules.RANGE),380,231,287,BestiaryStyle.MUTED);
            }
            button(11,SquadClient.text("call"),22,244,183,20,rows.stream().anyMatch(row->row.data.loaded()),false);
            boolean protect=SquadClient.protection;
            button(12,SquadClient.text(protect?"protection_on":"protection_off"),235,244,284,20,SquadClient.fresh(),protect);
        } finally {end();}
    }

    @Override protected void mouseClicked(int x,int y,int button) {
        if(button!=0) return;
        int hovered=hoveredButton();
        pressedNumber=hovered>=0 && hovered<displayed.length?displayed[hovered]:null;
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
            if(SquadClient.rows().stream().anyMatch(row->row.data.loaded())) BestiaryProgressNetwork.callSquad();
            return;
        }
        if(index==12) {
            if(SquadClient.fresh()) BestiaryProgressNetwork.setPetProtection(!SquadClient.protection);
            return;
        }
        if(index<5) {
            SquadClient.Row row=displayed[index];
            if(row==null || row!=pressedNumber || SquadClient.find(row.data.id)!=row) return;
            selected=row.data.id;armed=false;changed=System.nanoTime();return;
        }
        SquadClient.Row row=SquadClient.find(selected);
        if(row==null || row!=pressedTarget) return;
        if(index==10) {armed=false;return;}
        int action=index-5;
        if(!SquadRules.permitted(action,row.data.flags)) return;
        if(action==PetOrders.RECALL && !armed) {armed=true;return;}
        armed=false;
        BestiaryProgressNetwork.squadOrder(row.data.id,action);
    }
}
