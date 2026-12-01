package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.GlStateManager;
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

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class PetCommandScreen extends PetPanel {
    private static final String[] ORDERS={"follow","stay","guard","passive"};
    private static final EntityEquipmentSlot[] SLOTS={EntityEquipmentSlot.MAINHAND,EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST,EntityEquipmentSlot.LEGS,EntityEquipmentSlot.FEET};
    private static final String[] GEAR={"sword","helmet","chest","legs","boots"};
    private static final int PREVIOUS=15,NEXT=16;
    private final World world;
    private final EntityPlayer player;
    private int id;
    private UUID uuid;
    private int order,mask;
    private boolean recall,ready;
    private long cooldown,nextInspect;
    private final ItemStack[] gearSnapshot={ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY};
    private final long[] gearChanged=new long[SLOTS.length];
    private boolean gearSeen;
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
                if(gui.world==mc.world && gui.player==mc.player && gui.id==id && gui.uuid.equals(uuid) && gui.canInspect(gui.pet())) {
                    gui.mask=mask;gui.order=order;gui.pulsed=System.nanoTime();gui.ready=true;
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
        id=-1;order=mask=0;ready=recall=false;nextInspect=pulsed=0;
        gearSeen=false;
        Arrays.fill(gearSnapshot,ItemStack.EMPTY);
        Arrays.fill(gearChanged,0);
        clearClick();
        updateScreen();
    }
    @Override public void updateScreen() {
        if(mc.world!=world || mc.player!=player || !player.isEntityAlive() || player.isSpectator()) {
            mc.displayGuiScreen(null);return;
        }
        EntityLiving pet=pet();
        if(!canInspect(pet) && ready) {ready=recall=false;clearClick();}
        long now=System.nanoTime();
        if(ready || now<nextInspect) return;
        nextInspect=now+750_000_000L;
        SquadClient.Row row=SquadClient.find(uuid);
        if(row!=null && !SquadRules.reachable(row.data.flags)) return;
        if(pet==null && row!=null) {
            for(EntityLiving candidate : world.getEntitiesWithinAABB(EntityLiving.class,
                    player.getEntityBoundingBox().grow(SquadRules.RANGE),e->uuid.equals(e.getUniqueID()) && e.isEntityAlive())) {
                pet=candidate;id=pet.getEntityId();break;
            }
        }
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
        label(text("orders")+"  •  "+name,276,17,485,BestiaryStyle.PAPER);
        RitualGilding.panel(mc,14,35,170,190);
        RitualGilding.panel(mc,194,35,344,190);
        if(pet!=null && ready) drawCommands(pet,now,age);
        else {
            if(row!=null) {
                SquadClient.portrait(mc,row,99,111,72,(float)(Math.sin(age*1.6)*24));
                label(row.status(),99,164,145,BestiaryStyle.MUTED);
                if(row.data.loaded()) SquadClient.health(row,41,182,116,5);
                label(SquadClient.order(row),365,86,309,BestiaryStyle.PAPER);
            }
            label(text(row!=null && SquadRules.reachable(row.data.flags)?"loading":"unavailable"),365,122,309,BestiaryStyle.PAPER);
            label(text("switch_range"),365,148,309,BestiaryStyle.MUTED);
        }
        button(9,text("close"),30,233,125,23,true,false);
        boolean canCycle=rows.size()>1 || !rows.isEmpty() && current<0;
        button(PREVIOUS,"<",174,233,32,23,canCycle,false);
        button(NEXT,">",313,233,32,23,canCycle,false);
        label(rows.isEmpty()?text("pets"):text("pet_index",current<0?"—":Integer.toString(current+1),rows.size()),260,241,99,BestiaryStyle.PAPER);
        end();
    }
    private void drawCommands(EntityLiving pet,long now,double age) {
        int color=0xffdfae6e;
        label(text(ORDERS[Math.min(3,order)]),99,50,160,RitualGilding.mix(color,0xfffff0b6,
                (float)WheelMotion.pulse(System.nanoTime(),pulsed)));
        floor(99,138,45,age,color);
        model(pet,99,141,58,(float)(Math.sin(age*1.6)*24));
        label(String.format(java.util.Locale.ROOT,"♥ %.1f / %.1f",pet.getHealth(),pet.getMaxHealth()),99,160,153,BestiaryStyle.PAPER);
        button(0,text("tree"),27,184,144,26,ServantType.of(pet)!=null,false);
        for(int i=0;i<4;i++) button(i+1,text(ORDERS[i]),206+i%2*160,48+i/2*26,150,23,i!=2 || (mask&256)!=0,order==i);
        button(5,text((mask&1024)!=0?"auto":"manual"),206,102,150,23,true,(mask&1024)!=0);
        button(6,text("breath"),366,102,150,23,(mask&64)!=0,false);
        if(ServantType.of(pet)==ServantType.PARROT) button(7,text("scout"),206,132,310,25,(mask&128)!=0,false);
        else if((mask&32)!=0) {
            label(text("gear"),361,139,310,color);
            for(int i=0;i<SLOTS.length;i++) {
                int left=214+i*61;
                button(10+i,"",left,150,51,34,true,(mask&(1<<i))!=0);
                ItemStack stack=pet.getItemStackFromSlot(SLOTS[i]);
                ItemStack offer=mc.player==null?ItemStack.EMPTY:PetGear.source(mc.player,i);
                if(!ItemStack.areItemStacksEqual(stack,gearSnapshot[i])) {
                    if(gearSeen) gearChanged[i]=now;
                    gearSnapshot[i]=stack.copy();
                }
                float flash=gearChanged[i]==0?0:(float)WheelMotion.pulse(now,gearChanged[i]);
                float glow=Math.max(flash,highlight(10+i)*.8F);
                PetIcons.icon(mc,10+i,left+14,155,23,stack.isEmpty()?0xffc6ae99:0xff887579);
                if(!stack.isEmpty()) {
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(left+25.5F,166.5F-2*flash,0);
                    GlStateManager.scale(1+.12*flash,1+.12*flash,1);
                    net.minecraft.client.renderer.RenderHelper.enableGUIStandardItemLighting();
                    itemRender.renderItemAndEffectIntoGUI(stack,-8,-8);
                    net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
                    GlStateManager.disableDepth();
                    GlStateManager.popMatrix();
                }
                if(!offer.isEmpty()) {
                    drawRect(left+32,166,left+46,180,0xff493449);
                    drawRect(left+33,167,left+45,179,0xff231a2c);
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(left+39,173,0);
                    GlStateManager.scale(.65F,.65F,1);
                    net.minecraft.client.renderer.RenderHelper.enableGUIStandardItemLighting();
                    itemRender.renderItemAndEffectIntoGUI(offer,-8,-8);
                    net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
                    GlStateManager.disableDepth();
                    GlStateManager.popMatrix();
                }
                PetIcons.shine(mc,left+25.5F,166.5F,27,age+i*.3,glow);
                label(text(GEAR[i]),left+25,186,50,BestiaryStyle.PAPER);
            }
            gearSeen=true;
            label(text("gear_help"),363,204,320,BestiaryStyle.MUTED);
        } else label(text("no_gear"),361,156,312,BestiaryStyle.MUTED);
        button(8,text(recall?"confirm_recall":"recall"),365,233,154,23,true,recall);
    }
    @Override protected void keyTyped(char character,int key) throws java.io.IOException {
        if(key==Keyboard.KEY_LEFT || key==Keyboard.KEY_RIGHT) cycle(key==Keyboard.KEY_LEFT?-1:1);
        else super.keyTyped(character,key);
    }
    @Override void choose(int index,int mouseButton) {
        if(index==9) {mc.displayGuiScreen(null);return;}
        if(index==PREVIOUS || index==NEXT) {if(mouseButton==0) cycle(index==PREVIOUS?-1:1);return;}
        EntityLiving pet=pet(); if(!ready || !canInspect(pet)) return;
        if(index==0) {mc.displayGuiScreen(new PetTreeScreen(this,ServantType.of(pet),null,pet));return;}
        if(index==8 && !recall) {recall=true;return;}
        if(System.nanoTime()<cooldown) return;
        cooldown=System.nanoTime()+220_000_000L;
        int action=index>=10?(mouseButton==1?PetOrders.REMOVE:PetOrders.EQUIP):index<=4?index-1:index==5?PetOrders.MODE:index==6?PetOrders.BREATH:index==7?PetOrders.SCOUT:PetOrders.RECALL;
        BestiaryProgressNetwork.petAction(id,uuid,action,index>=10?index-10:0);
        if(action==PetOrders.RECALL || action==PetOrders.SCOUT) mc.displayGuiScreen(null);
        recall=false;
    }
}
