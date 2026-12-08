package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.PetOrders;
import studio.osx2.necrocraft.PetGear;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.SquadRules;

import java.util.List;
import java.util.UUID;

public final class PetCommandScreen extends PetPanel {
    private static final String[] ORDERS={"follow","stay","guard","passive"};
    private static final EntityEquipmentSlot[] SLOTS={EntityEquipmentSlot.MAINHAND,EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST,EntityEquipmentSlot.LEGS,EntityEquipmentSlot.FEET};
    private static final String[] GEAR={"sword","helmet","chest","legs","boots"};
    private static final int PREVIOUS=15,NEXT=16;
    private static final long ACCESS_GRACE=320_000_000L;
    private final World world;
    private final EntityPlayer player;
    private int id;
    private UUID uuid;
    private int order,mask;
    private boolean recall,ready;
    private long cooldown,nextInspect,lostAccessAt;
    private EntityLiving detachedPortrait;
    private PetCommandScreen(Minecraft mc,int id,UUID uuid,int order,int mask) {
        world=mc.world;player=mc.player;this.id=id;this.uuid=uuid;this.order=order;this.mask=mask;ready=true;
    }

    public static void receive(INetHandler connection,int id,UUID uuid,int order,int mask) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(mc.world==null || mc.player==null || mc.getConnection()!=connection) return;
            Entity e=mc.world.getEntityByID(id);
            if(!(e instanceof EntityLiving) || !uuid.equals(e.getUniqueID())) return;
            if((mask&512)!=0 && mc.currentScreen==null) mc.displayGuiScreen(new PetCommandScreen(mc,id,uuid,order,mask));
            else if((mask&512)==0 && mc.currentScreen instanceof PetCommandScreen) {
                PetCommandScreen gui=(PetCommandScreen)mc.currentScreen;
                if(gui.world==mc.world && gui.player==mc.player && gui.id==id && gui.uuid.equals(uuid)) {
                    if(gui.ready && gui.order!=order) gui.pulsed=System.nanoTime();
                    gui.mask=mask;gui.order=order;gui.ready=true;
                }
            }
        });
    }

    private EntityLiving pet() {
        Entity e=id<0?null:world.getEntityByID(id);
        return e instanceof EntityLiving && e.isEntityAlive() && uuid.equals(e.getUniqueID())? (EntityLiving)e:null;
    }
    private boolean canInspect(EntityLiving pet) {
        SquadClient.Row row=SquadClient.find(uuid);
        return pet!=null && SquadRules.within(player.getDistanceSq(pet)) && player.canEntityBeSeen(pet)
                && (row==null || SquadRules.reachable(row.data.flags));
    }
    private int selected(List<SquadClient.Row> rows) {
        for(int i=0;i<rows.size();i++) if(uuid.equals(rows.get(i).data.id)) return i;
        return -1;
    }
    private void cycle(int direction) {
        List<SquadClient.Row> rows=SquadClient.rows();
        int next=SquadRules.adjacent(selected(rows),rows.size(),direction);
        if(next<0 || rows.get(next).data.id.equals(uuid)) return;
        uuid=rows.get(next).data.id;
        id=-1;order=mask=0;ready=recall=false;nextInspect=pulsed=lostAccessAt=0;
        detachedPortrait=null;
        clearClick();
        updateScreen();
    }
    @Override public void updateScreen() {
        if(mc.world!=world || mc.player!=player || !player.isEntityAlive() || player.isSpectator()) {
            mc.displayGuiScreen(null);return;
        }
        EntityLiving pet=pet();
        long now=System.nanoTime();
        if(pet==null && now>=nextInspect) {
            nextInspect=now+750_000_000L;
            SquadClient.Row row=SquadClient.find(uuid);
            if(row!=null && SquadRules.reachable(row.data.flags)) {
                for(EntityLiving candidate : world.getEntitiesWithinAABB(EntityLiving.class,
                        player.getEntityBoundingBox().grow(SquadRules.RANGE),e->uuid.equals(e.getUniqueID()) && e.isEntityAlive())) {
                    pet=candidate;id=pet.getEntityId();nextInspect=0;break;
                }
            }
        }
        if(canInspect(pet)) lostAccessAt=0;
        else if(lostAccessAt==0) lostAccessAt=now;
        else if(now-lostAccessAt>ACCESS_GRACE && recall) {recall=false;clearClick();}
        if(ready || now<nextInspect) return;
        nextInspect=now+750_000_000L;
        if(canInspect(pet)) BestiaryProgressNetwork.petAction(id,uuid,PetOrders.INSPECT,0);
    }
    @Override public void drawScreen(int x,int y,float partial) {
        EntityLiving pet=pet();
        List<SquadClient.Row> rows=SquadClient.rows();
        int current=selected(rows);
        SquadClient.Row row=current<0?null:rows.get(current);
        start(x,y);
        long now=System.nanoTime();
        double age=age();
        String name=pet!=null?pet.getDisplayName().getUnformattedText():row!=null?row.name():text("unavailable");
        label(text("orders")+"  •  "+name,276,17,485,CYAN);
        drawRect(1,29,551,30,LINE);
        frame(14,35,170,190,0x99122846,LINE);
        frame(194,35,344,190,0x99122846,LINE);
        boolean enabled=ready && (lostAccessAt==0 || now-lostAccessAt<ACCESS_GRACE);
        ServantType type=pet!=null?ServantType.of(pet):row==null?null:row.type();
        EntityLiving portrait=portrait(pet,row,type);
        drawPortrait(portrait,pet,row,type,enabled,age);
        drawCommands(pet==null?portrait:pet,type,enabled);
        button(9,text("close"),30,233,125,23,true,false);
        boolean canCycle=rows.size()>1 || !rows.isEmpty() && current<0;
        button(PREVIOUS,"<",174,233,32,23,canCycle,false);
        button(NEXT,">",313,233,32,23,canCycle,false);
        label(rows.isEmpty()?text("pets"):text("pet_index",current<0?"—":Integer.toString(current+1),rows.size()),260,241,99,PAPER);
        end();
    }
    private EntityLiving portrait(EntityLiving pet,SquadClient.Row row,ServantType type) {
        EntityLiving result;
        if(row!=null) result=SquadClient.preview(mc,row);
        else if(type!=null) {
            if(detachedPortrait==null) detachedPortrait=type.create(world);
            result=detachedPortrait;
        } else result=null;
        if(pet!=null) SquadClient.copyAppearance(pet,result);
        return result;
    }

    private void drawPortrait(EntityLiving portrait,EntityLiving pet,SquadClient.Row row,ServantType type,boolean enabled,double age) {
        int color=0xff7fd2ff;
        int displayedOrder=ready?order:row==null?0:row.data.order;
        label(text(ORDERS[Math.min(3,displayedOrder)]),99,50,160,RitualGilding.mix(color,0xffffffff,
                (float)WheelMotion.pulse(System.nanoTime(),pulsed)));
        floor(99,139,45,age,color);
        modelInFrame(portrait,99,58,124,89,(float)(Math.sin(age*1.6)*24));
        if(pet!=null || row!=null && row.data.loaded()) {
            float hp=pet==null?row.data.health:pet.getHealth(),max=pet==null?row.data.maxHealth:pet.getMaxHealth();
            label(String.format(java.util.Locale.ROOT,"♥ %.1f / %.1f",hp,max),99,160,153,PAPER);
        } else if(row!=null) label(row.status(),99,160,145,MUTED);
        button(0,text("tree"),27,184,144,26,enabled && type!=null,false);
        if(!enabled) label(text(!ready && lostAccessAt==0?"loading":"unavailable"),99,214,155,MUTED);
    }

    private void drawCommands(EntityLiving pet,ServantType type,boolean enabled) {
        int color=0xff7fd2ff;
        int displayedOrder=ready?order:0;
        for(int i=0;i<4;i++) button(i+1,text(ORDERS[i]),206+i%2*160,48+i/2*26,150,23,
                enabled && (i!=2 || (mask&256)!=0),ready && displayedOrder==i);
        button(5,text((mask&1024)!=0?"auto":"manual"),206,102,150,23,enabled,(mask&1024)!=0);
        button(6,text("breath"),366,102,150,23,enabled && (mask&64)!=0,false);
        if(type==ServantType.PARROT) button(7,text("scout"),206,132,310,25,enabled && (mask&128)!=0,false);
        else if(type==ServantType.THIEF) {
            // The vagrant does these only when asked.
            studio.osx2.necrocraft.SoulProgress soul=BestiaryClient.petSoul(type.id);
            label(net.minecraft.client.resources.I18n.format("necrocraft.thief.menu"),361,133,310,color);
            for(int i=0;i<3;i++) button(17+i,net.minecraft.client.resources.I18n.format("necrocraft.thief.menu."+i),206+i*104,144,102,22,enabled && soul.rank(i)>0,false);
            for(int i=0;i<2;i++) button(24+i,net.minecraft.client.resources.I18n.format("necrocraft.thief.menu.raid"+i),206,168+i*24,310,22,enabled,false);
            label(net.minecraft.client.resources.I18n.format("necrocraft.thief.menu.hint"),361,219,320,MUTED);
        } else if(type==ServantType.GOBLIN) {
            label(net.minecraft.client.resources.I18n.format("necrocraft.goblin.menu"),361,133,310,color);
            for(int i=0;i<2;i++) button(20+i,net.minecraft.client.resources.I18n.format("necrocraft.goblin.menu."+i),206+i*156,144,154,22,enabled,false);
            button(26,net.minecraft.client.resources.I18n.format("necrocraft.goblin.menu.4"),206,168,310,22,enabled,false);
            for(int i=0;i<2;i++) button(22+i,net.minecraft.client.resources.I18n.format("necrocraft.goblin.menu."+(2+i)),206+i*156,192,154,22,enabled,false);
            label(net.minecraft.client.resources.I18n.format("necrocraft.goblin.menu.hint"),361,219,320,MUTED);
        } else if(PetGear.supports(type)) {
            label(text("gear"),361,139,310,color);
            for(int i=0;i<SLOTS.length;i++) {
                int left=214+i*61;
                button(10+i,"",left,150,51,34,enabled,(mask&(1<<i))!=0);
                ItemStack stack=pet==null?ItemStack.EMPTY:pet.getItemStackFromSlot(SLOTS[i]);
                ItemStack offer=mc.player==null?ItemStack.EMPTY:PetGear.source(mc.player,i);
                int primary=left+(offer.isEmpty()?25:16);
                if(stack.isEmpty()) PetIcons.icon(mc,10+i,primary-10,157,20,0xff8fb4d8);
                else itemInFrame(stack,primary,167,16);
                if(!offer.isEmpty()) {
                    drawRect(left+30,160,left+46,176,0xff347bb8);
                    drawRect(left+31,161,left+45,175,0xff0a1a31);
                    itemInFrame(offer,left+38,168,12);
                }
                label(text(GEAR[i]),left+25,186,50,PAPER);
            }
            label(text(enabled?"gear_help":"switch_range"),363,204,320,MUTED);
        } else label(text("no_gear"),361,156,312,MUTED);
        button(8,text(recall?"confirm_recall":"recall"),365,233,154,23,enabled,recall);
    }
    @Override protected void keyTyped(char character,int key) throws java.io.IOException {
        if(key==Keyboard.KEY_LEFT || key==Keyboard.KEY_RIGHT) cycle(key==Keyboard.KEY_LEFT?-1:1);
        else super.keyTyped(character,key);
    }
    @Override void choose(int index,int mouseButton) {
        if(index==9) {mc.displayGuiScreen(null);return;}
        if(index==PREVIOUS || index==NEXT) {if(mouseButton==0) cycle(index==PREVIOUS?-1:1);return;}
        EntityLiving pet=pet(); if(!ready || !canInspect(pet)) return;
        if(index==0) {mc.displayGuiScreen(SystemScreen.petTree(this,ServantType.of(pet),null,pet));return;}
        if(index>=17 && index<=19) {
            if(mouseButton==0) {BestiaryProgressNetwork.requestUseSkill(ServantType.THIEF.id,index-17);mc.displayGuiScreen(null);}
            return;
        }
        if(index>=20 && index<=26) {
            // 20-23 are the gatherer's four orders, 24 and 25 the vagrant's two raids.
            if(mouseButton==0) {BestiaryProgressNetwork.petAction(id,uuid,PetOrders.GOBLIN,index==26?4:index<24?index-20:index-24);mc.displayGuiScreen(null);}
            return;
        }
        if(index==8 && !recall) {recall=true;return;}
        if(System.nanoTime()<cooldown) return;
        cooldown=System.nanoTime()+220_000_000L;
        int action=index>=10?(mouseButton==1?PetOrders.REMOVE:PetOrders.EQUIP):index<=4?index-1:index==5?PetOrders.MODE:index==6?PetOrders.BREATH:index==7?PetOrders.SCOUT:PetOrders.RECALL;
        BestiaryProgressNetwork.petAction(id,uuid,action,index>=10?index-10:0);
        if(action==PetOrders.RECALL || action==PetOrders.SCOUT) mc.displayGuiScreen(null);
        recall=false;
    }
}
