package studio.osx2.necrocraft.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;

/** Only recognized fight bars are replaced: timers, raid waves and vanilla bosses keep their renderer. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class EncounterHealthOverlay extends Gui {
    private static final EncounterHealthOverlay INSTANCE = new EncounterHealthOverlay();
    private static final ResourceLocation ATLAS = new ResourceLocation(NecroCraft.ID, "textures/gui/encounter_health.png");
    private static final int ATLAS_WIDTH = 512, ATLAS_HEIGHT = 768, ROW_HEIGHT = 64;
    private static final int LEFT = 39, RIGHT = 31, TITLE_WIDTH = 256;
    private final Map<UUID, QueenBarMotion> motion = new HashMap<>();
    private World world;

    private enum Style {
        E(0x75dafa, 0x166a92), D(0xa6ec99, 0x3c854b), KING(0xffcc66, 0x9b622f), B(0xf293b0, 0x92365d),
        A(0xff9358, 0xa82d21), IGRIS(0xf16d83, 0x6e274f), KEEPER(0xe4cceb, 0x7d638e),
        BELLION(0xc7b5ff, 0x6249a3), NECROMANCER(0xbc8bf2, 0x623993), WORM(0xffd66f, 0xae572a),
        EXECUTIONER(0xff796f, 0x9d293d), HUNTER(0xc59cff, 0x493183),
        WATCHER(0xbde2d1, 0x407567), FROST_ELF(0x9fe5fa, 0x345892), RAIL_ASP(0x91ead2, 0x295a72), DARK_ELF(0xdf94f2, 0x5b2070);
        final int light, dark;
        Style(int light, int dark) { this.light = light; this.dark = dark; }
    }

    private static Style style(String key, Object[] args) {
        switch (key) {
            case "necrocraft.gate.boss":
                if (args.length != 1) return null;
                switch (String.valueOf(args[0])) {
                    case "E": return Style.E;
                    case "D": return Style.D;
                    case "C": return Style.KING;
                    case "B": return Style.B;
                    case "A": return Style.A;
                    case "S": return Style.IGRIS;
                    default: return null;
                }
            case "entity.hollow_moon.name": return Style.D;
            case "entity.goblin_king.name": return Style.KING;
            case "entity.necrocraft.igris.name": return Style.IGRIS;
            case "necrocraft.monarch.keeper": return Style.KEEPER;
            case "necrocraft.bellion.name": return Style.BELLION;
            case "entity.necrocraft.necromancer.name": return Style.NECROMANCER;
            case "entity.sand_worm.name": return Style.WORM;
            case "entity.necrocraft.crimson_executioner.name": return Style.EXECUTIONER;
            case "necrocraft.penalty.hunter": return Style.HUNTER;
            case "entity.necrocraft.stone_watcher.name": return Style.WATCHER;
            case "entity.necrocraft.frost_elf.name": return Style.FROST_ELF;
            case "entity.necrocraft.rail_asp.name": return Style.RAIL_ASP;
            case "entity.necrocraft.dark_elf.name": return Style.DARK_ELF;
            default: return null;
        }
    }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.BossInfo event) {
        BossInfo boss = event.getBossInfo();
        ITextComponent name = boss.getName();
        if (!(name instanceof TextComponentTranslation)) return;
        TextComponentTranslation translated = (TextComponentTranslation) name;
        Style style = style(translated.getKey(), translated.getFormatArgs());
        int width = Math.min(TITLE_WIDTH, event.getResolution().getScaledWidth() - 12);
        if (style == null || width < 104) return;
        String title = style == Style.IGRIS && "necrocraft.gate.boss".equals(translated.getKey())
                ? new TextComponentTranslation("entity.necrocraft.igris.name").getUnformattedText() + "  [S]"
                : name.getUnformattedText();
        event.setCanceled(true);
        event.setIncrement(Math.max(32, event.getIncrement()));
        INSTANCE.drawBoss(boss, style, title, (event.getResolution().getScaledWidth() - width) / 2, event.getY() - 4, width);
    }

    private void drawBoss(BossInfo info, Style style, String title, int x, int y, int width) {
        Minecraft client = Minecraft.getMinecraft();
        if (world != client.world) { world = client.world; motion.clear(); }
        double now = System.nanoTime() * 1e-9;
        motion.values().removeIf(bar -> now - bar.last() > 5);
        float hp = MathHelper.clamp(info.getPercent(), 0, 1);
        QueenBarMotion anim = motion.computeIfAbsent(info.getUniqueId(), id -> new QueenBarMotion(hp, now));
        anim.update(hp, now);
        int start = x + LEFT - 1, span = width - LEFT - RIGHT + 3;
        int fill = start + MathHelper.ceil(anim.fill() * span), trail = start + MathHelper.ceil(anim.trail() * span);
        int row = style.ordinal() * ROW_HEIGHT;
        int bright = 0xff000000 | style.light, dark = 0xff000000 | style.dark;
        // The necromancer's live ward/ritual state still changes the fill, not his frame.
        if (style == Style.NECROMANCER) {
            switch (info.getColor()) {
                case BLUE: bright = 0xff89c9f8; dark = 0xff3166a2; break;
                case GREEN: bright = 0xff98e9a1; dark = 0xff387659; break;
                case RED: bright = 0xfff993a3; dark = 0xff974058; break;
                default: break;
            }
        }
        if (style == Style.WATCHER) {
            switch(info.getColor()) {
                case GREEN: bright=0xffa6efc9; dark=0xff416e59; break;
                case YELLOW: bright=0xfff6d280; dark=0xffac713e; break;
                case RED: bright=0xffff6860; dark=0xff8a2530; break;
                case PURPLE: bright=0xffefaef4; dark=0xff793b7f; break;
                case BLUE: bright=0xff9ddbff; dark=0xff326b88; break;
                default: break;
            }
        }
        if (style==Style.FROST_ELF && info.getColor()==BossInfo.Color.WHITE) {
            bright=0xffe6f9ff;dark=0xff6558a8;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, -4 * (1 - anim.entrance(now)), 0);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            GlStateManager.color(1, 1, 1, 1);
            if(style==Style.WATCHER) watcherFrame(x,y,width,bright);
            else if(style==Style.FROST_ELF) frostFrame(x,y,width,bright);
            else if(style==Style.RAIL_ASP) aspFrame(x,y,width,bright);
            else if(style==Style.DARK_ELF) darkElfFrame(x,y,width,bright);
            else {
                client.getTextureManager().bindTexture(ATLAS);
                segment(x, y, 0, row, LEFT, LEFT);
                segment(x + LEFT, y, LEFT, row, TITLE_WIDTH - LEFT - RIGHT, width - LEFT - RIGHT);
                segment(x + width - RIGHT, y, TITLE_WIDTH - RIGHT, row, RIGHT, RIGHT);
            }
            if (trail > fill) drawRect(fill, y + 20, trail, y + 25, 0x99000000 | style.light);
            if (fill > start) {
                drawGradientRect(start, y + 20, fill, y + 25, bright, dark);
                if (width > 160) for (int i = 1; i < 10; i++) {
                    int tick = start + span * i / 10;
                    if (tick >= fill) break;
                    drawRect(tick, y + 22, tick + 1, y + 25, 0x340a1020);
                }
                int flash = (int) (75 + 145 * anim.impact(now));
                drawRect(Math.max(start, fill - 1), y + 20, fill, y + 25, (flash << 24) | 0xffffff);
                if (hp < .25F) {
                    int pulse = (int)(26 + 20 * Math.sin(anim.age(now) * 8));
                    drawRect(start, y + 20, fill, y + 21, (pulse << 24) | 0xffffff);
                }
            }
            FontRenderer font = SmoothFont.get();
            String percent = MathHelper.ceil(hp * 100) + "%";
            int px = x + width - RIGHT + 2 - font.getStringWidth(percent);
            int available = px - x - LEFT - 5;
            if (available > 0) {
                if (font.getStringWidth(title) > available && available >= font.getStringWidth("…"))
                    title = font.trimStringToWidth(title, available - font.getStringWidth("…")) + "…";
                if (font.getStringWidth(title) <= available)
                    font.drawStringWithShadow(title, x + LEFT - 1, y + 8, 0xfff6f1e7);
            }
            font.drawStringWithShadow(percent, px, y + 8, 0xfff6f1e7);
        } finally {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.popMatrix();
        }
    }

    /** A cut bronze plinth and slit eye. The lamp/fill changes with the actual server pose. */
    private static void watcherFrame(int x,int y,int width,int light) {
        drawRect(x+14,y+3,x+width-6,y+28,0xff463831);
        drawRect(x+10,y+6,x+width-3,y+26,0xff382e2a);
        drawRect(x+15,y+5,x+width-8,y+7,0xffaa8960);
        drawRect(x+22,y+26,x+width-11,y+28,0xff765840);
        drawRect(x+27,y+7,x+width-9,y+26,0xff1a2529);
        drawRect(x+34,y+19,x+width-27,y+26,0xff0f181b);
        for(int i=0;i<5;i++){
            int inset=Math.abs(i-2)*3;
            drawRect(x+2+inset,y+4+5*i,x+35-inset,y+9+5*i,0xff806451);
            drawRect(x+5+inset,y+5+5*i,x+31-inset,y+8+5*i,0xff2e3b40);
        }
        drawRect(x+7,y+13,x+31,y+20,0xff101619);
        drawRect(x+9,y+14,x+29,y+18,light);
        drawRect(x+17,y+14,x+21,y+18,0xff141517);
        for(int i=0;i<3;i++)drawRect(x+width-24+i*6,y+20,x+width-21+i*6,y+25,i==1?light:0xff9b7856);
    }

    /** Frost-glass brackets and a faceted silver snow seal; no shared atlas row is changed. */
    private static void frostFrame(int x,int y,int width,int light) {
        int end=x+width;
        drawRect(x+14,y+3,end-7,y+28,0xff142035);
        drawRect(x+19,y+6,end-5,y+26,0xff253850);
        drawRect(x+23,y+8,end-11,y+25,0xff0f1a2e);
        drawRect(x+25,y+5,end-12,y+7,0xff6789ad);
        drawRect(x+27,y+26,end-10,y+28,0xff435980);
        drawRect(x+37,y+19,end-28,y+26,0xff080e1a);
        for(int i=0;i<7;i++) {
            int edge=Math.abs(3-i)*3;
            drawRect(x+3+edge,y+3+i*3,x+35-edge,y+6+i*3,0xff79a9c5);
            drawRect(x+6+edge,y+4+i*3,x+32-edge,y+6+i*3,0xff172c46);
        }
        for(int i=0;i<5;i++){
            int arm=Math.abs(2-i)*2;
            drawRect(x+11+arm,y+8+i*2,x+27-arm,y+10+i*2,light);
        }
        drawRect(x+18,y+9,x+20,y+17,0xff384969);
        drawRect(x+15,y+12,x+23,y+14,0xff384969);
        for(int i=0;i<3;i++) {
            drawRect(end-23+i*5,y+20+i%2,end-20+i*5,y+24+i%2,i==1?light:0xff708bab);
        }
    }

    /** Night-purple plate, a carved crescent moon and three drops of violet light for the dark elf. */
    private static void darkElfFrame(int x,int y,int width,int light) {
        int end=x+width;
        drawRect(x+14,y+3,end-7,y+28,0xff1a1022);
        drawRect(x+19,y+6,end-5,y+26,0xff2b1838);
        drawRect(x+23,y+8,end-11,y+25,0xff120a1a);
        drawRect(x+25,y+5,end-12,y+7,0xff7a4f96);
        drawRect(x+27,y+26,end-10,y+28,0xff52346a);
        drawRect(x+37,y+19,end-28,y+26,0xff08040d);
        for(int i=0;i<7;i++) {
            int edge=Math.abs(3-i)*3;
            drawRect(x+3+edge,y+3+i*3,x+35-edge,y+6+i*3,0xff6c4a86);
            drawRect(x+6+edge,y+4+i*3,x+32-edge,y+6+i*3,0xff1d1029);
        }
        drawRect(x+10,y+8,x+27,y+22,light);
        drawRect(x+8,y+7,x+14,y+23,0xff1d1029);
        drawRect(x+16,y+6,x+31,y+20,0xff1d1029);
        for(int i=0;i<3;i++) drawRect(end-23+i*5,y+20+i%2,end-20+i*5,y+24+i%2,i==1?light:0xff7a5a96);
    }

    /** Dark station sign, warm signal bolts and the asp's narrow split eye. */
    private static void aspFrame(int x,int y,int width,int light) {
        int end=x+width;
        drawRect(x+14,y+3,end-7,y+28,0xff18272e);
        drawRect(x+20,y+6,end-5,y+26,0xff344957);
        drawRect(x+26,y+8,end-11,y+25,0xff14212c);
        drawRect(x+34,y+19,end-28,y+26,0xff0a131a);
        drawRect(x+25,y+5,end-12,y+7,0xff59778a);
        drawRect(x+27,y+26,end-10,y+28,0xff425463);
        for(int i=0;i<6;i++) {
            int edge=Math.abs(2-i)*2;
            drawRect(x+3+edge,y+3+i*4,x+32-edge,y+7+i*4,0xff345260);
            drawRect(x+6+edge,y+4+i*4,x+30-edge,y+6+i*4,0xff213949);
        }
        drawRect(x+8,y+13,x+29,y+19,0xff0d1b20);
        drawRect(x+9,y+14,x+28,y+17,light);
        drawRect(x+17,y+14,x+20,y+17,0xff101c22);
        for(int i=0;i<3;i++) {
            drawRect(end-23+i*5,y+21,end-20+i*5,y+24,i==1?0xffe6ac64:0xff625a49);
        }
    }

    private static void segment(int x, int y, int u, int row, int src, int dst) {
        drawScaledCustomSizeModalRect(x, y, u * 2, row, src * 2, ROW_HEIGHT, dst, 32, ATLAS_WIDTH, ATLAS_HEIGHT);
    }
}
