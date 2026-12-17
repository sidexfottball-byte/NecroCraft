package studio.osx2.necrocraft.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PlayerStats;

/**
 * A hint at the moment it is needed: what to press when the first shadow rises, the first soul is won, and so on. Each is
 * shown once for this copy of the game, stays long enough to be read and never lies over an open window.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class PlayHints {
    private static final int SHOWN_TICKS = 280, WIDTH = 170;
    private static final int ACCENT=0x87dcff, TEXT=0xeaf5ff;
    private static final float BODY_SCALE=.90F;
    /** The keys named in the texts, in the order of their numbers there. */
    private static final String[] KEYS = {"key.necrocraft.bestiary", "key.necrocraft.boost", "key.necrocraft.recall",
            "key.necrocraft.mode", "key.necrocraft.squad", "key.necrocraft.ritual_wheel",
            "key.necrocraft.mark"};

    private static Set<String> seen;
    private static String current;
    private static int left;

    private PlayHints() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            current = null;
            return;
        }
        // The time runs only while the card can be seen.
        if (mc.currentScreen != null) return;
        if (current != null) {
            if (--left <= 0) current = null;
            return;
        }
        if (mc.player.ticksExisted < 100 || mc.player.ticksExisted % 10 != 0) return;
        if (seen == null) load(mc);
        if (fresh("shadow") && ShadowGhosts.any()) show(mc, "shadow");
        else if (fresh("squad") && !SquadClient.rows().isEmpty()) show(mc, "squad");
        else if (fresh("soul") && SummonWheel.hasSoul()) show(mc, "soul");
        else if (fresh("points") && PlayerStats.free(SystemClient.level(), SystemClient.stats, SystemClient.statLegacyBonus) > 0) show(mc, "points");
    }

    private static boolean fresh(String hint) { return !seen.contains(hint); }

    private static File file(Minecraft mc) { return new File(mc.mcDataDir, "config/necrocraft-hints.txt"); }

    private static void load(Minecraft mc) {
        seen = new HashSet<>();
        try {
            if (file(mc).exists()) seen.addAll(Files.readAllLines(file(mc).toPath(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // An unreadable file only means that the hints come again.
        }
    }

    private static boolean sounded;
    private static net.minecraft.world.World hintWorld;

    private static void show(Minecraft mc, String hint) {
        sounded=false; hintWorld=mc.world;
        current = hint;
        left = SHOWN_TICKS;
        seen.add(hint);
        try {
            file(mc).getParentFile().mkdirs();
            Files.write(file(mc).toPath(), java.util.Collections.singletonList(hint), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // The hint is remembered until the game is closed.
        }
    }

    private static String key(String name) {
        for (KeyBinding binding : Minecraft.getMinecraft().gameSettings.keyBindings)
            if (binding.getKeyDescription().equals(name)) return "§e[" + binding.getDisplayName() + "]§r";
        return "?";
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || current == null || mc.currentScreen != null
                || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;
        float remainingTicks=Math.max(0F,left-Math.max(0F,Math.min(1F,event.getPartialTicks())));
        GlassMotion.Pose pose=GlassMotion.popup((SHOWN_TICKS-remainingTicks)/20F,remainingTicks/20F,5,0,5,0);
        if(!pose.visible())return;
        Object[] keys = new Object[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) keys[i] = key(KEYS[i]);
        FontRenderer f=SmoothFont.get();
        int screenW=event.getResolution().getScaledWidth(),screenH=event.getResolution().getScaledHeight();
        int width=Math.min(WIDTH,screenW-10);
        if(width<32)return;
        List<String> lines = new ArrayList<>();
        int wrap=(int)Math.floor((width-20)/BODY_SCALE);
        for (String step : I18n.format("necrocraft.hint." + current, keys).split("\\|"))
            lines.addAll(f.listFormattedStringToWidth(step.trim(),wrap));
        int height=27+lines.size()*10;
        int x=screenW-width-5+pose.dx;
        // Leave room above for the tracker and its sliding task announcement, and below for the game HUD.
        int top=Math.max(5,Math.max(QuestNoticeOverlay.glassBossBottom()+5,QuestNoticeOverlay.glassStackBottom(screenH)+8));
        int y=Math.max(3,Math.min(Math.max(top,(screenH-height)/2),screenH-height-25))+pose.dy;
        if(!sounded) {sounded=true; if(mc.world==hintWorld)NoticeAudioClient.popup();}
        GlassNotice.popup(x,y,width,height,ACCENT,pose);
        GlassNotice.glyph("hint",x+13,y+11,ACCENT,pose.alpha);
        String title=I18n.format("points".equals(current)?"necrocraft.glass.hint.points.title":"necrocraft.hint.title");
        GlassNotice.label(f,title,x+24,y+6,1F,ACCENT,pose.alpha);
        for(int i=0;i<lines.size();i++)GlassNotice.label(f,lines.get(i),x+10,y+19+i*10,BODY_SCALE,TEXT,pose.alpha);
        // Keep the remaining-time cue, inset so it cannot intrude on the rounded corners.
        int fill=(int)((width-20)*remainingTicks/SHOWN_TICKS);
        if(fill>0)Gui.drawRect(x+10,y+height-5,x+10+fill,y+height-4,GlassNotice.ink(ACCENT,.78F*pose.alpha));
    }
}
