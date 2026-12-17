package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.HookSpiderShot;
import studio.osx2.necrocraft.ExecutionerParry;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class QueenGripOverlay {
    private static long gripId;
    private static int parryFrame;
    private static int progress, ticksLeft, duration, age;
    private static float previousFill, fill, tempo, previousTempo;
    private static boolean steady, expired, taming, tethered, choked, piled, parrying;
    private static long lastClick, successAt;
    private static WorldClient gripWorld;
    private static EntityPlayerSP gripPlayer;

    private QueenGripOverlay() {}

    public static void receive(INetHandler connection, long id, int meter, int time, boolean rhythm) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection) return;
            if (time < 0) {
                if (gripId == id && held(client)) {
                    if (progress == 100) {gripId=0; successAt=System.nanoTime();}
                    else clear();
                }
            } else if (client.world != null && client.player != null && client.player.isEntityAlive()) {
                boolean newGrip=gripId!=id||!held(client);
                if (newGrip) {
                    duration = Math.max(1, time);
                    parryFrame=0;
                    age = 0;
                    lastClick = successAt = 0;
                    tempo = previousTempo = 0;
                    previousFill = fill = MathHelper.clamp(meter, 0, 100);
                }
                gripId = id;
                taming = id < 0;
                tethered = HookSpiderShot.isEscapeInput(id);
                choked = studio.osx2.necrocraft.EntityIgris.isChokeInput(id);
                piled = studio.osx2.necrocraft.GoblinTactics.isPileInput(id);
                parrying = ExecutionerParry.isInput(id);
                gripWorld = client.world;
                gripPlayer = client.player;
                progress = MathHelper.clamp(meter, 0, 100);
                steady = rhythm;
                expired = time == 0 && progress < 100;
                if (progress == 100) previousFill = fill = 100;
                ticksLeft = parrying&&!newGrip&&progress<100?ticksLeft:time;
                suppressActions(client);
            }
        });
    }

    private static boolean held(Minecraft client) {
        return gripId != 0 && sameSession(client);
    }

    private static boolean sameSession(Minecraft client) {
        return gripPlayer != null && client.world == gripWorld && client.player == gripPlayer && gripPlayer.isEntityAlive();
    }

    private static void clear() {
        gripId = 0;
        successAt = 0;
        gripWorld = null;
        gripPlayer = null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client) && (successAt==0 || !sameSession(client) || WheelMotion.seconds(System.nanoTime()-successAt)>.76)) {
            clear();
        } else if (held(client) && event.phase == TickEvent.Phase.START) {
            ++age;
            if (ticksLeft > 0) --ticksLeft;
            previousFill = fill;
            fill = Math.abs(progress - fill) < .25F ? progress : fill + (progress - fill) * .48F;
            previousTempo=tempo;
            tempo+=((steady?1F:0F)-tempo)*.38F;
            suppressActions(client);
        }
    }

    @SubscribeEvent
    public static void mouse(MouseEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        int button = event.getButton();
        if (!held(client) || client.currentScreen != null || button < 0) return;
        // LWJGL emits button press/release events, not repeats while a button is held.
        boolean escapeButton = tethered && button - 100 == client.gameSettings.keyBindBack.getKeyCode();
        boolean attack=button-100==client.gameSettings.keyBindAttack.getKeyCode();
        if (event.isButtonstate() && (parrying ? attack : escapeButton || !tethered && button == 0)) sendInput();
        if (button == 0 || button - 100 == client.gameSettings.keyBindAttack.getKeyCode()
                || button - 100 == client.gameSettings.keyBindUseItem.getKeyCode()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.KeyInputEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client)) return;
        if ((tethered||parrying) && client.currentScreen == null && Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) {
            int key = Keyboard.getEventKey();
            if (key == 0) key = Keyboard.getEventCharacter() + 256;
            if (key == (parrying?client.gameSettings.keyBindAttack:client.gameSettings.keyBindBack).getKeyCode()) sendInput();
        }
        suppressActions(client);
    }

    private static void sendInput() {
        if (progress >= 100 || expired) return;
        lastClick = System.nanoTime();
        if(parrying) BestiaryProgressNetwork.sendParryClick(gripId,parryFrame);
        else BestiaryProgressNetwork.sendQueenGripClick(gripId);
    }

    private static void suppressActions(Minecraft client) {
        suppress(client.gameSettings.keyBindAttack);
        suppress(client.gameSettings.keyBindUseItem);
    }

    private static void suppress(KeyBinding binding) {
        KeyBinding.setKeyBindState(binding.getKeyCode(), false);
        while (binding.isPressed()) { /* Discard queued gameplay input. */ }
    }

    @SubscribeEvent
    public static void movement(InputUpdateEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (!held(client) || client.player != event.getEntityPlayer()) return;
        if (tethered) {
            event.getMovementInput().moveForward = Math.max(0, event.getMovementInput().moveForward);
            return;
        }
        event.getMovementInput().moveForward = 0;
        event.getMovementInput().moveStrafe = 0;
        event.getMovementInput().jump = false;
        event.getMovementInput().sneak = false;
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft client = Minecraft.getMinecraft();
        long clock=System.nanoTime();
        double release=successAt==0?1:WheelMotion.seconds(clock-successAt);
        boolean freed=progress==100 && (held(client)||sameSession(client)&&release<.76);
        if (client.gameSettings.hideGUI || !held(client)&&!freed) return;
        ScaledResolution screen = event.getResolution();
        if (parrying) {
            drawParry(client,screen,event.getPartialTicks(),freed);
            return;
        }
        float partial = event.getPartialTicks();
        float elapsed = age + partial;
        float entry = (float)(1-WheelMotion.ease(elapsed/5));
        float press = lastClick==0?0:(float)(1-WheelMotion.ease(WheelMotion.seconds(clock-lastClick)/.22));
        float time = MathHelper.clamp(ticksLeft - partial, 0F, duration);
        float urgency = !freed && time <= 20 ? (.5F + .5F * MathHelper.sin(elapsed * .65F)) : 0F;
        float beat = previousTempo+(tempo-previousTempo)*partial;

        int width = Math.min(212, screen.getScaledWidth() - 10);
        if (width < 80) return;
        int left = (screen.getScaledWidth() - width) / 2;
        int right = left + width;
        int y = Math.max(2, Math.min(screen.getScaledHeight()*2/3-14,screen.getScaledHeight()-94));
        int x=left+13,w=width-26,bar=y+26;
        int filled=Math.round(w*(previousFill+(fill-previousFill)*partial)/100F);
        int energy=freed?0xff92e3c4:RitualGilding.mix(0xffc65367,0xffffc275,beat);
        float finish=freed&&successAt!=0?(float)WheelMotion.ease(release/.76):0;
        if(freed&&successAt!=0) elapsed+=release*20;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0,9*entry+15*finish,0);
        try {
            Gui.drawRect(left+6,y+4,right-3,y+58,0x810b0710);
            RitualGilding.button(client,left,y,width,53,Math.min(1,.30F*beat+.55F*press+.35F*urgency+(freed?.5F:0)),true);
            Gui.drawRect(left+7,y+5,right-7,y+48,0xc61e1421);
            RitualGilding.gem(left+10,y+8,2,energy);
            RitualGilding.gem(right-11,y+8,2,energy);
            String title = piled ? I18n.format("necrocraft.goblin.pile." + (freed ? "free" : "title"))
                    : choked ? I18n.format("necrocraft.igris." + (freed ? "hud_free" : "hud"))
                    : tethered ? I18n.format("necrocraft.hook_escape." + (freed ? "free" : "title"))
                    : taming ? I18n.format("necrocraft.queen.tame." + (freed ? "hud_success" : "hud"))
                    : I18n.format("necrocraft.queen.grab."+(freed?"hud_free":expired?"hud_locked":"hud"));
            centered(client,title,left+width/2,y+8,width-30,freed?energy:0xffffe1c8);
            String percent=progress+"%";
            SmoothFont.get().drawStringWithShadow(percent,right-13-SmoothFont.get().getStringWidth(percent),y+17,0xffffd9b8);
            int gap=freed?5+Math.round(finish*6):Math.round(2*press);
            fang(x+6-gap,bar-1,1,energy);
            fang(x+w-6+gap,bar-1,-1,energy);
            Gui.drawRect(x-1,bar-1,x+w+1,bar+8,0xff99735e);
            Gui.drawRect(x,bar,x+w,bar+7,0xff452d3d);
            if(filled>0) {
                Gui.drawRect(x,bar,x+filled,bar+7,RitualGilding.mix(energy,0xff391927,.35F));
                Gui.drawRect(x,bar,x+filled,bar+2,energy);
                for(int i=0;i<3;i++) {
                    int wave=x+(int)(elapsed*(2+beat*1.8F)+i*36)%(w+24)-18;
                    int begin=Math.max(x,wave),end=Math.min(x+filled,wave+14);
                    if(end>begin) Gui.drawRect(begin,bar+2,end,bar+6,RitualGilding.mix(energy,0xffffecd0,.14F+i*.10F));
                }
                RitualGilding.gem(x+filled-1,bar+3,2,0xffffe5bd);
                if(press>.1F || freed) for(int i=0;i<6;i++) {
                    float f=freed?finish:1-press;
                    RitualGilding.gem(MathHelper.clamp(x+filled-2+(int)((i-2.5)*f*5),x-2,x+w+3),
                            bar+3+(int)((i%2==0?-1:1)*(3+i%3)*f),i%3==0?2:1,energy);
                }
            }
            if(!freed) {
                String status=tethered ? I18n.format("necrocraft.hook_escape.press",client.gameSettings.keyBindBack.getDisplayName())
                        : (choked || piled) && !expired && !steady ? I18n.format(piled ? "necrocraft.goblin.pile.faster" : "necrocraft.igris.hud_faster")
                        : I18n.format("necrocraft.queen.grab."+(expired?"hud_failed":steady?"hud_steady":"hud_faster"));
                String timer=I18n.format("necrocraft.queen.grab.timer",(ticksLeft+19)/20);
                int tx=right-12-SmoothFont.get().getStringWidth(timer);
                SmoothFont.get().drawStringWithShadow(SmoothFont.get().trimStringToWidth(status,Math.max(0,tx-x-4)),x,y+38,energy);
                SmoothFont.get().drawStringWithShadow(timer,tx,y+38,RitualGilding.mix(0xffffe6c9,0xffff666c,urgency));
                Gui.drawRect(x,y+47,x+w,y+49,0xff4e3543);
                int remaining=Math.round(w*time/duration);
                if(remaining>0) Gui.drawRect(x,y+47,x+remaining,y+49,RitualGilding.mix(0xffc9996e,0xffff666c,urgency));
            }
        } finally {GlStateManager.popMatrix();}
    }

    private static void drawParry(Minecraft mc,ScaledResolution screen,float partial,boolean won) {
        int w=Math.min(206,screen.getScaledWidth()-12);
        if(w<90)return;
        int x=(screen.getScaledWidth()-w)/2, y=screen.getScaledHeight()*2/3-18;
        final int l=x+14, r=x+w-14, track=y+28;
        double age=MathHelper.clamp(ExecutionerParry.TIMEOUT-ticksLeft+partial,0,ExecutionerParry.TIMEOUT);
        parryFrame=(int)age;
        int next=Math.min(ExecutionerParry.BEATS,progress*ExecutionerParry.BEATS/100);
        boolean now=!won&&ExecutionerParry.inWindow(age,next);
        int title=won||now?0xffdeffe0:0xffffdeb6;
        RitualGilding.button(mc,x,y,w,42,won?.60F:now?.33F:.14F,true);
        Gui.drawRect(x+7,y+6,x+w-7,y+36,0xe719161d);
        int key=mc.gameSettings.keyBindAttack.getKeyCode();
        String binding=key==-100?I18n.format("necrocraft.executioner.parry.left"):net.minecraft.client.settings.GameSettings.getKeyDisplayString(key);
        String status=I18n.format("necrocraft.executioner.parry."+(won?"open":now?"press":age<ExecutionerParry.FIRST?"ready":"hold"),binding);
        centered(mc,status,x+w/2,y+7,w-48,title);
        String count=next+"/"+ExecutionerParry.BEATS;
        SmoothFont.get().drawStringWithShadow(count,x+w-13-SmoothFont.get().getStringWidth(count),y+9,title);
        Gui.drawRect(l-1,track-1,r+1,track+7,0xff715b54);
        Gui.drawRect(l,track,r,track+6,0xff2a212d);
        for(int beat=0;beat<ExecutionerParry.BEATS;beat++){
            int first=l+Math.round((r-l)*ExecutionerParry.first(beat)/(float)ExecutionerParry.TIMEOUT);
            int last=l+Math.round((r-l)*(ExecutionerParry.last(beat)+1)/(float)ExecutionerParry.TIMEOUT);
            boolean cleared=beat<next;
            int base=cleared?0xff65c687:beat==next?0xff509e69:0xff385846;
            Gui.drawRect(first,track,last,track+6,base);
            Gui.drawRect(first,track,last,track+1,cleared?0xffc7ffe4:beat==next?0xff9bf0a9:0xff60856b);
            RitualGilding.gem((first+last)/2,track-5,cleared?2:1,cleared?0xffc7ffe4:0xff789380);
        }
        if(!won){
            int cursor=l+(int)Math.round((r-l)*age/ExecutionerParry.TIMEOUT);
            Gui.drawRect(cursor-1,track-2,cursor+1,track+8,0xfff5ffeb);
        }
    }

    private static void centered(Minecraft mc,String text,int x,int y,int width,int color) {
        String fits=SmoothFont.get().trimStringToWidth(text,width);
        SmoothFont.get().drawStringWithShadow(fits,x-SmoothFont.get().getStringWidth(fits)/2F,y,color);
    }

    private static void fang(int x,int y,int side,int tint) {
        for(int i=0;i<7;i++) {
            int middle=x+side*(i/2),size=(6-i)/2;
            Gui.drawRect(middle-size,y-6+i,middle+size+1,y-5+i,RitualGilding.mix(0xfff9dfc0,tint,i/11F));
        }
    }
    static boolean trackingConflict(Minecraft mc) {
        return held(mc) || progress == 100 && sameSession(mc) && successAt != 0
                && WheelMotion.seconds(System.nanoTime()-successAt) < .76;
    }
}
