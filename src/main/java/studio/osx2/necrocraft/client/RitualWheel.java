package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.PersonalSkill;

/** Hold to select; release to remember. Tap to cast. Never replays buffered servant inputs. */
final class RitualWheel extends GuiScreen {
    @Override public void setWorldAndResolution(net.minecraft.client.Minecraft client, int width, int height) {
        super.setWorldAndResolution(client, width, height);
        fontRenderer = SmoothFont.get();
    }

    static final KeyBinding KEY = new KeyBinding("key.necrocraft.ritual_wheel", Keyboard.KEY_NONE, "key.categories.necrocraft");
    private static final long HOLD = 230_000_000L;
    private static final int SLOTS = PersonalSkill.SLOTS;
    private static final double STEP = Math.PI * 2 / SLOTS;
    private static long pressedAt;
    private static PersonalSkill selected;
    static final RitualCooldowns COOLDOWNS = new RitualCooldowns();
    static int kills, mask, trialFlags, layout = PersonalSkill.DEFAULT_LAYOUT;
    static boolean known(PersonalSkill skill) { return skill != null && (mask & skill.bit()) != 0; }
    private static final ResourceLocation MEDALLIONS = new ResourceLocation(NecroCraft.ID, "textures/gui/personal_skill_medallions.png");
    private static final int TILE = 64;

    static void icon(Minecraft mc, PersonalSkill skill, int x, int y, int size, boolean learned) {
        medallion(mc, skill == PersonalSkill.VOID_SENSE ? 10 : skill.ordinal(), x,y,size,learned);
    }

    static void medallion(Minecraft mc, int tile, int x, int y, int size, boolean learned) {
        mc.getTextureManager().bindTexture(MEDALLIONS);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1, 1, 1, 1);
        drawScaledCustomSizeModalRect(x - size / 2, y - size / 2, TILE * tile, learned ? 0 : TILE,
                TILE, TILE, size, size, 1024, 128);
        GlStateManager.disableBlend();
    }
    private static int slotOf(PersonalSkill skill) {
        if (skill != null) for (int i = 0; i < SLOTS; i++) if (PersonalSkill.at(layout,i) == skill) return i;
        return -1;
    }
    private int hovered = -1, pointerX, pointerY;
    private boolean stepped;
    private double scale;
    private final long openedAt = System.nanoTime();
    private final WheelMotion motion = new WheelMotion(openedAt);
    private long frameAt = openedAt;
    private final float[] glow = new float[SLOTS];

    static void input() {
        if (KEY.isPressed() && pressedAt == 0 && keyDown()) pressedAt = System.nanoTime();
    }

    static PersonalSkill hudSelection() { return slotOf(selected) >= 0 && known(selected) ? selected : null; }

    static void reset() { pressedAt = 0; selected = null; kills = mask = trialFlags = 0; layout = PersonalSkill.DEFAULT_LAYOUT; COOLDOWNS.reset(); }

    static void tick(Minecraft mc) {
        if (mc.world != null && !mc.isGamePaused()) COOLDOWNS.tick();
        if (pressedAt == 0) return;
        if (!available(mc) || mc.currentScreen != null || ParrotScoutCamera.isViewing() || !mc.inGameHasFocus) {
            pressedAt = 0;
            return;
        }
        long elapsed = System.nanoTime() - pressedAt;
        if (!keyDown()) {
            pressedAt = 0;
            if (elapsed < HOLD) {
                if (slotOf(selected) >= 0 && known(selected)) {
                    net.minecraft.client.settings.GameSettings keys = mc.gameSettings;
                    int movement = (keys.keyBindForward.isKeyDown() ? 1 : 0) | (keys.keyBindBack.isKeyDown() ? 2 : 0)
                            | (keys.keyBindLeft.isKeyDown() ? 4 : 0) | (keys.keyBindRight.isKeyDown() ? 8 : 0);
                    BestiaryProgressNetwork.requestPersonalSkill(selected,movement);
                }
                else SmoothLines.show("necrocraft.ritual.pick_first", new TextComponentTranslation("necrocraft.ritual.pick_first", KEY.getDisplayName()).getFormattedText());
            }
        } else if (elapsed >= HOLD) {
            pressedAt = 0;
            mc.displayGuiScreen(new RitualWheel());
        }
    }

    static boolean available(Minecraft mc) {
        return Display.isActive() && mc.world != null && mc.player != null && mc.player.isEntityAlive() && !mc.player.isSpectator();
    }



    private static boolean keyDown() {
        return keyDown(KEY);
    }

    static boolean keyDown(KeyBinding binding) {
        int code = binding.getKeyCode();
        KeyModifier modifier=binding.getKeyModifier();
        if (modifier!=KeyModifier.NONE && !modifier.isActive(binding.getKeyConflictContext())) return false;
        return code < 0 ? code >= -100 && code + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(code + 100)
                : code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void initGui() {
        scale = Math.min(1.0, Math.min(width / 240.0, height / 250.0));
        Mouse.setCursorPosition(mc.displayWidth / 2, mc.displayHeight / 2);
        pointerX = width / 2;
        pointerY = height / 2;
    }

    @Override public void updateScreen() {
        if (!available(mc) || motion.done(System.nanoTime())) mc.displayGuiScreen(null);
        else if (!keyDown()) finish();
    }

    private void finish() {
        if (motion.closing()) return;
        PersonalSkill skill = PersonalSkill.at(layout,hovered);
        if (available(mc) && known(skill) && selected != skill) {
            selected = skill;
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK,1.12F));
        }
        motion.close(System.nanoTime());
    }

    @Override public void handleMouseInput() {
        if(motion.closing()) return;
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (Math.abs(x - pointerX) + Math.abs(y - pointerY) > 1) point(x, y);
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) step(wheel < 0 ? 1 : -1);
        if (Mouse.getEventButton() == KEY.getKeyCode() + 100 && !Mouse.getEventButtonState()) finish();
    }

    private void point(int x, int y) {
        stepped = false;
        pointerX = x;
        pointerY = y;
        hovered = sector((x - width / 2.0) / scale, (y - height / 2.0) / scale);
    }

    static int sector(double x, double y) {
        if (x * x + y * y < 24 * 24) return -1;
        return Math.floorMod((int) Math.floor((Math.atan2(x, -y) + STEP / 2) / STEP), SLOTS);
    }

    private void step(int direction) {
        stepped = true;
        int selectedSlot = slotOf(selected);
        hovered = hovered < 0 ? selectedSlot < 0 ? 0 : Math.floorMod(selectedSlot + direction, SLOTS)
                : Math.floorMod(hovered + direction, SLOTS);
    }

    @Override protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) motion.close(System.nanoTime());
        else if (motion.closing()) return;
        else if (keyCode == Keyboard.KEY_RIGHT || keyCode == Keyboard.KEY_DOWN) step(1);
        else if (keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_UP) step(-1);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (!motion.closing() && (mouseX != pointerX || mouseY != pointerY)) {
            if (!stepped || Math.abs(mouseX - pointerX) + Math.abs(mouseY - pointerY) > 1) point(mouseX, mouseY);
        }
        long now=System.nanoTime();
        if (available(mc) && !keyDown()) { finish(); now=System.nanoTime(); }
        float delta=Math.min(.05F,(now-frameAt)*1e-9F); frameAt=now;
        float age=(now-openedAt)*1e-9F;
        float open=(float)motion.amount(now);
        drawRect(0, 0, width, height, Math.round(148*open)<<24 | 0x100c12);
        GlStateManager.pushMatrix();
        GlStateManager.translate(width / 2F, height / 2F, 0);
        if(open<=.001F) { GlStateManager.popMatrix(); return; }
        double shown=scale*open;
        GlStateManager.scale(shown, shown, 1);
        arc(0, 19, 21, 0, 0xff906642);
        arc(0, 16, 17, 0, 0xff593b2b);
        int indicator=hovered>=0?hovered:slotOf(selected);
        motion.select(indicator,SLOTS);
        double needle=motion.angle(delta);
        if(indicator>=0) beacon(needle,age);
        RitualGilding.gem(0,0,4,hovered<0 ? 0xffebc68a : 0xff99704a);
        int mana = BestiaryClient.hudMana(mc.player);
        for (int i = 0; i < SLOTS; i++) {
            double angle = i * STEP;
            PersonalSkill skill = PersonalSkill.at(layout,i);
            boolean hot = i == hovered, known = known(skill);
            boolean active = skill != null && skill == selected;
            float shine=glow[i]=RitualGilding.ease(glow[i],hot ? 1 : active ? .53F : 0,delta,14F);
            float glint=shine*(.85F+.15F*(float)Math.sin(age*6));
            int border=RitualGilding.mix(known ? 0xffba8953 : 0xff79573e,0xffffdc92,glint);
            int leather=RitualGilding.mix(0xff362524,0xff683f32,shine);
            arc(angle, 24, 81, 22, 0xff1b1115);
            arc(angle, 26, 79, 30, border);
            arc(angle, 27, 78, 45, 0xff513224);
            arc(angle, 29, 76, 55, RitualGilding.mix(0xff875c3c,border,.48F));
            arc(angle, 30, 75, 69, leather, RitualGilding.mix(leather,0xff21171d,.48F),0,0);
            sectorLight(angle,shine,age,skill==null?border:skill.color);
            for (int side=-1;side<=1;side+=2) {
                double corner=angle+side*.46;
                for (int j=0;j<3;j++) {
                    double leaf=corner-side*j*.039;
                    int r=69-j*3;
                    RitualGilding.gem((int)Math.round(Math.sin(leaf)*r),(int)Math.round(-Math.cos(leaf)*r),j==0 ? 2 : 1,border);
                }
            }
            RitualGilding.gem((int)Math.round(Math.sin(angle)*78),(int)Math.round(-Math.cos(angle)*78),3,border);
            double radial=51+3*shine;
            GlStateManager.pushMatrix();
            GlStateManager.translate(Math.sin(angle)*radial,-Math.cos(angle)*radial,0);
            double iconScale=1+.125*shine;
            GlStateManager.scale(iconScale,iconScale,1);
            if (skill != null) {
                if (known) RitualStatus.draw(mc,skill,0,0,32,mana,partialTicks,true);
                else icon(mc, skill, 0, 0, 32, false);
            } else drawCenteredString(fontRenderer, "—", 0, -4, BestiaryStyle.MUTED);
            GlStateManager.popMatrix();
        }
        RitualGilding.button(mc,-88,-107,176,20,.33F,true);
        drawCenteredString(fontRenderer, I18n.format("necrocraft.ritual.wheel"), 0, -101, BestiaryStyle.PAPER);
        PersonalSkill focus = hovered < 0 ? hudSelection() : PersonalSkill.at(layout,hovered);
        String caption = focus != null ? I18n.format(focus.nameKey())
                : hovered < 0 ? I18n.format("necrocraft.ritual.choose") : I18n.format("necrocraft.ritual.empty");
        RitualGilding.button(mc,-112,86,224,focus==null ? 23 : 33,.25F,true);
        drawCenteredString(fontRenderer, caption, 0, 92, BestiaryStyle.PAPER);
        if (focus != null) {
            int remaining = COOLDOWNS.seconds(focus);
            String hint = !known(focus) ? I18n.format("necrocraft.ritual.locked_skill")
                    : remaining > 0 ? I18n.format("necrocraft.ritual.status.wait",remaining,focus.cost)
                    : I18n.format(mana < 0 ? "necrocraft.ritual.status.sync" : mana >= focus.cost
                            ? "necrocraft.ritual.status.ready" : "necrocraft.ritual.status.mana",focus.cost);
            drawCenteredString(fontRenderer, hint, 0, 104, known(focus) && mana >= 0 && mana < focus.cost ? RitualStatus.LOW : BestiaryStyle.BODY_TEXT);
        }
        GlStateManager.popMatrix();
    }

    static void arc(double angle, int inner, int outer, int inset, int color) {
        arc(angle, inner, outer, inset, color, 0, 0);
    }

    static void beacon(double angle,double age) {
        arc(angle,82,89,425,RitualGilding.mix(0xff2e2026,0xff966544,(float)(.65+.25*Math.sin(age*4))));
        arc(angle,83,86,540,0xffffd084,0xff765137,0,0);
    }

    static void sectorLight(double angle,float light,double age,int color) {
        if(light<.015F) return;
        double orbit=Math.sin(age*2.3);
        int sheen=RitualGilding.mix(0xff48313a,color,light*.72F);
        arc(angle+orbit*.28,73,76,535,sheen,0xff49303b,0,0);
    }

    private static void arc(double angle, int inner, int outer, int inset, int color, int x, int y) {
        arc(angle,inner,outer,inset,color,color,x,y);
    }

    static void arc(double angle, int inner, int outer, int inset, int color, int inside, int x, int y) {
        double half = inset == 0 ? Math.PI : STEP / 2 - inset / 1000.0;
        int segments = inset == 0 ? 32 : 18;
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder vertices = tess.getBuffer();
        vertices.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= segments; i++) {
            double a = angle - half + i * 2 * half / segments;
            double sin = Math.sin(a), cos = Math.cos(a);
            vertices.pos(x + sin * outer, y - cos * outer, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).endVertex();
            vertices.pos(x + sin * inner, y - cos * inner, 0).color(inside >> 16 & 255, inside >> 8 & 255, inside & 255, 255).endVertex();
        }
        tess.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.enableCull();
    }
}
