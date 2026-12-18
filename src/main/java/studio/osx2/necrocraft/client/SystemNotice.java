package studio.osx2.necrocraft.client;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.INetHandler;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;

/** Server announcements keep their original queue, timing, audio and chat text. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class SystemNotice {
    private static final int[] TONE = {0x9bdce9, 0xffaaa8, 0xb5e7cc, 0xd7bdf3};
    private static final int DANGER = 1, ROYAL = 3, LONG = 130;
    private static final float OPEN = .5F, CLOSE = .4F, LETTERS = 38F;
    private static final float HEAD = 1.08F, COPY = .86F, META = .68F;
    private static final int PAD = 10, STEP = 10, HEAD_STEP = 13, BASE = 33;
    private static final ArrayDeque<Notice> QUEUE = new ArrayDeque<>();
    private static Notice current;
    private static long lastBurstArrival;
    private static Burst lastBurst;

    // Classify on arrival, but let whichever card becomes visible first own the click.
    // This survives priority insertion without making a whole queued burst chime later.
    private static final class Burst {boolean sounded;}
    private static float age, life;
    private static long drawn;
    private static WorldClient scene;
    private static int glassLeft, glassRight, glassTop, glassBottom;

    private SystemNotice() {}

    private static final class Notice {
        int kind, width, builtFor, height;
        boolean keep, portal, gate, stage, worldCue, sounded;
        Burst burst;
        String title, body;
        String visualTitle, copy, caption, coordinates = "";
        List<String> heads = Collections.emptyList(), lines = Collections.emptyList(), places = Collections.emptyList();
    }

    /** Quest scheduling and the small tracking capsule still respect the original announcement lane. */
    static boolean occupiesQuestLane(Minecraft mc) {
        return scene == mc.world && (current != null || !QUEUE.isEmpty());
    }

    /** Only an already-drawn card reserves this area; other overlays retain their own lifecycle. */
    static boolean overlapsGlass(int x,int w,int y,int h) {
        return glassBottom>0 && x<glassRight+5 && x+w>glassLeft-5
                && y<glassBottom+5 && y+h>glassTop-5;
    }

    static int avoidGlass(int x, int w, int y, int h, int maxTop) {
        if (glassBottom > 0 && x < glassRight + 5 && x + w > glassLeft - 5
                && y < glassBottom + 5 && y + h > glassTop - 5) {
            if (glassBottom + 6 <= maxTop) return glassBottom + 6;
            if (glassTop - h - 6 >= 6) return glassTop - h - 6;
        }
        return y;
    }

    static int reserveTop(Minecraft mc, ScaledResolution r, int left, int width) {
        int top = Math.max(9, QuestNoticeOverlay.glassBossBottom() + 6);
        if (left < 74) top = Math.max(82, top);
        if (left + width + 5 > QuestNoticeOverlay.glassTrackerLeft(r.getScaledWidth()))
            top = Math.max(top, QuestNoticeOverlay.glassTrackerBottom(r.getScaledHeight()) + 6);
        return top;
    }

    public static void receive(INetHandler connection, int kind, ITextComponent heading, ITextComponent words, boolean keep) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            if (mc.getConnection() != connection || mc.world == null) return;
            if (scene != mc.world) {
                QUEUE.clear();
                current = null;
                lastBurst=null; lastBurstArrival=0L;
            }
            scene = mc.world;
            Notice notice = new Notice();
            notice.worldCue=(kind&0x40)!=0;
            notice.kind = MathHelper.clamp(kind&~0x40, 0, TONE.length - 1);
            String key = heading instanceof TextComponentTranslation ? ((TextComponentTranslation) heading).getKey() : "";
            notice.portal = "necrocraft.gate.opened.title".equals(key) || "necrocraft.gate.lair_opened.title".equals(key);
            notice.title = heading.getUnformattedText();
            notice.body = words.getUnformattedText().replaceFirst("^\\[[^\\]]{1,12}\\]\\s*", "");
            if (notice.body.startsWith(notice.title + ". ") || notice.body.startsWith(notice.title + ": ")) {
                String rest = notice.body.substring(notice.title.length() + 2);
                if (!rest.isEmpty()) notice.body = Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
            }
            notice.keep = keep;
            if (current != null && current.body.equals(notice.body)) return;
            for (Notice waiting : QUEUE) if (waiting.body.equals(notice.body)) return;
            if (QUEUE.size() >= 6) return;
            if(!notice.worldCue) {
                long now=System.nanoTime();
                if(lastBurst==null||now-lastBurstArrival>600_000_000L)lastBurst=new Burst();
                lastBurstArrival=now;
                notice.burst=lastBurst;
            }
            selectLook(notice, key, words);
            if (notice.kind == DANGER && current != null && current.kind != DANGER) {
                age = Math.max(age, life - CLOSE);
                QUEUE.addFirst(notice);
            } else QUEUE.add(notice);
        });
    }

    private static String text(String key, Object... args) {
        return I18n.format("necrocraft.glass." + key, args);
    }

    private static String arg(Object value) {
        return value instanceof ITextComponent ? ((ITextComponent)value).getUnformattedText() : String.valueOf(value);
    }

    /** These strings are for display only. In particular we never rewrite the XYZ sent in chat. */
    private static void selectLook(Notice n, String key, ITextComponent words) {
        n.gate = key.startsWith("necrocraft.gate.");
        n.stage = key.startsWith("necrocraft.puzzle.") || key.startsWith("necrocraft.notice.")
                || key.startsWith("necrocraft.void.guard.");
        n.visualTitle = n.title;
        n.copy = n.body;
        n.caption = text(n.gate ? "gate.tag" : n.stage ? "stage.tag" :
                n.kind == DANGER ? "warning.tag" : n.kind == ROYAL ? "royal.tag" : "system.tag");
        if (!n.gate) return;
        Object[] a = words instanceof TextComponentTranslation ? ((TextComponentTranslation)words).getFormatArgs() : new Object[0];
        switch (key) {
            case "necrocraft.gate.opened.title":
                if (a.length < 5) break;
                n.caption = text("gate.rank", arg(a[0]));
                n.visualTitle = text("gate.open");
                n.coordinates = text("xyz", arg(a[1]), arg(a[2]), arg(a[3]));
                n.copy = text("gate.until", arg(a[4]));
                break;
            case "necrocraft.gate.lair_opened.title":
                if (a.length < 5) break;
                n.caption = text("gate.rank", arg(a[0]));
                n.visualTitle = text("gate.open");
                n.coordinates = text("xyz", arg(a[2]), arg(a[3]), arg(a[4]));
                n.copy = arg(a[1]);
                break;
            case "necrocraft.gate.entered.title":
                if (a.length < 1) break;
                n.caption = text("gate.rank", arg(a[0]));
                n.visualTitle = text("gate.enter");
                n.copy = text("gate.enter.body");
                break;
            case "necrocraft.gate.break.title":
                if (a.length < 4) break;
                n.caption = text("gate.rank", arg(a[0]));
                n.visualTitle = text("gate.break");
                n.coordinates = text("xyz", arg(a[1]), arg(a[2]), arg(a[3]));
                n.copy = text("gate.break.body");
                break;
            case "necrocraft.gate.cleared.title":
                if (a.length < 2) break;
                n.caption = text("gate.rank", arg(a[0]));
                n.visualTitle = text("gate.cleared");
                n.copy = text("gate.cleared.body", arg(a[1]));
                break;
            case "necrocraft.gate.defeated.title":
                n.visualTitle = text("gate.defeated");
                break;
            case "necrocraft.gate.siege_coming.title":
                n.visualTitle = text("gate.break");
                break;
            case "necrocraft.gate.siege_arrived.title":
                n.visualTitle = text("gate.siege");
                break;
            default:
                break;
        }
    }

    private static float speed(Notice n) { return Math.max(LETTERS, n.body.length() / 4F); }

    @SubscribeEvent
    public static void draw(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.nanoTime();
        float passed = Math.min(.1F, (now - drawn) * 1e-9F);
        drawn = now;
        glassBottom = 0;
        if (mc.world == null || mc.world != scene || mc.gameSettings.hideGUI || mc.currentScreen != null) return;
        Notice next = current == null ? QUEUE.peek() : current;
        if (next != null && next.portal && RunePortalRitualFx.isShowing()) return;
        if (current == null) {
            if (QUEUE.isEmpty()) return;
            current = QUEUE.poll();
            age = 0;
            life = OPEN + current.body.length() / speed(current) + 7F
                    + Math.max(0, current.body.length() - LONG) / 14F + CLOSE;
        }
        age += passed;
        if (current.keep && age >= life - CLOSE) {
            current.keep = false;
            mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(
                    TextFormatting.AQUA + "[" + current.title + "] " + TextFormatting.GRAY + current.body));
        }
        if (age >= life) {
            current = null;
            return;
        }
        render(mc, event.getResolution());
    }

    private static List<String> wrap(FontRenderer font, String value, int width, float scale) {
        return value.isEmpty() ? Collections.emptyList() :
                font.listFormattedStringToWidth(value, Math.max(24, (int) (width / scale) - 1));
    }

    private static void measure(Notice d, FontRenderer f, int w) {
        // Stage cards can live beside play. Long notices have a wider alternative rather than shrinking text.
        int max = d.stage ? 196 : (d.gate ? 204 : 224);
        if (d.copy.length() > 162) max = Math.min(w - 26, Math.max(max, 250));
        int preferred = MathHelper.ceil(Math.max(GlassNotice.width(f, "§l" + d.visualTitle, HEAD) + 38,
                Math.max(GlassNotice.width(f, d.copy, COPY) + PAD * 2,
                        GlassNotice.width(f, d.coordinates, COPY) + PAD * 2 + 12)));
        int floor = d.gate ? 150 : d.stage ? 130 : 130;
        d.width = Math.min(Math.min(max, w - 24), Math.max(floor, preferred));
        d.heads = wrap(f, "§l" + d.visualTitle, d.width - 38, HEAD);
        d.lines = wrap(f, d.copy, d.width - PAD * 2, COPY);
        d.places = wrap(f, d.coordinates, d.width - PAD * 2 - 12, COPY);
        d.height = BASE + HEAD_STEP * Math.max(0, d.heads.size() - 1) + STEP * d.lines.size()
                + (d.places.isEmpty() ? 0 : 6 + STEP * d.places.size());
        d.builtFor = w;
    }

    private static void render(Minecraft mc, ScaledResolution screen) {
        Notice d = current;
        FontRenderer f = SmoothFont.get();
        int w = screen.getScaledWidth();
        if (d.builtFor != w) measure(d, f, w);
        if (d.width < 102) return;
        boolean side = false; // always in the middle of the screen, never down a side
        int x = (w - d.width) / 2;
        int bottomLimit = screen.getScaledHeight() - 42 - d.height;
        int anchor = reserveTop(mc, screen, x, d.width);
        if (side && anchor > bottomLimit) {
            side = false;
            x = (w - d.width) / 2;
            anchor = reserveTop(mc, screen, x, d.width);
        }
        GlassMotion.Pose pose = GlassMotion.popup(age, life - age,
                side ? -8 : 0, side ? 0 : 7, side ? -8 : 0, side ? 0 : 7);
        float alpha = pose.alpha;
        if (!pose.visible()) return;
        x += pose.dx;
        int y = anchor + Math.min(pose.dy, Math.max(0, bottomLimit - anchor));
        int accent = d.stage && d.kind != DANGER ? 0xffdba6 : TONE[d.kind];
        glassLeft = x; glassRight = x + d.width; glassTop = y; glassBottom = y + d.height;
        GlStateManager.disableDepth();
        try {
            if(!d.sounded) {
                d.sounded=true;
                boolean silent=d.worldCue||d.burst!=null&&d.burst.sounded;
                if(d.burst!=null)d.burst.sounded=true;
                NoticeAudioClient.popup(silent);
            }
            GlassNotice.popup(x, y, d.width, d.height, accent, pose);
            int badgeX = x + 19, badgeY = y + 17;
            Gui.drawRect(badgeX - 1, badgeY - 10, badgeX + 1, badgeY + 10, GlassNotice.ink(accent, alpha * .13F));
            GlassNotice.glyph(d.gate ? "gate" : d.stage ? "stage" : "hint", badgeX, badgeY, accent, alpha);
            int contentY = y + 18;
            GlassNotice.label(f, d.caption, x + 31, y + 7, META, accent, alpha);
            for (String line : d.heads) {
                GlassNotice.label(f, line, x + 30, contentY, HEAD, 0xfffaff, alpha);
                contentY += HEAD_STEP;
            }
            contentY += 2;
            if (!d.places.isEmpty()) {
                Gui.drawRect(x + PAD, contentY - 3, x + d.width - PAD, contentY + STEP * d.places.size() + 1,
                        GlassNotice.ink(0x263e50, alpha * .64F));
                for (String coords : d.places) {
                    GlassNotice.label(f, coords, x + PAD + 6, contentY - 1, COPY, 0xf1fbff, alpha);
                    contentY += STEP;
                }
                contentY += 6;
            }
            for (String line : d.lines) {
                GlassNotice.label(f, line, x + PAD, contentY, COPY, 0xe7f0ff, alpha);
                contentY += STEP;
            }
        } finally {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableDepth();
        }
    }
}
