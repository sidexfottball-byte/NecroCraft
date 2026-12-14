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
        EXECUTIONER(0xff796f, 0x9d293d), HUNTER(0xc59cff, 0x493183);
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
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, -4 * (1 - anim.entrance(now)), 0);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            GlStateManager.color(1, 1, 1, 1);
            client.getTextureManager().bindTexture(ATLAS);
            segment(x, y, 0, row, LEFT, LEFT);
            segment(x + LEFT, y, LEFT, row, TITLE_WIDTH - LEFT - RIGHT, width - LEFT - RIGHT);
            segment(x + width - RIGHT, y, TITLE_WIDTH - RIGHT, row, RIGHT, RIGHT);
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

    private static void segment(int x, int y, int u, int row, int src, int dst) {
        drawScaledCustomSizeModalRect(x, y, u * 2, row, src * 2, ROW_HEIGHT, dst, 32, ATLAS_WIDTH, ATLAS_HEIGHT);
    }
}
