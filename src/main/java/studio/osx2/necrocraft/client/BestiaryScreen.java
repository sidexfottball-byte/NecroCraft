package studio.osx2.necrocraft.client;

import studio.osx2.necrocraft.PersonalSkill;

import studio.osx2.necrocraft.NecroCraftConfig;
import studio.osx2.necrocraft.PlayerUpgrade;
import studio.osx2.necrocraft.QueenVariant;
import studio.osx2.necrocraft.SpiderQueenLoot;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.BestiaryProgress;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.SoulProgress;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.ServantType.Category;
import studio.osx2.necrocraft.Servants;
import studio.osx2.necrocraft.SpiderFieldGuide;

import java.io.IOException;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@SideOnly(Side.CLIENT)
final class BestiaryScreen extends GuiScreen {
    private static final ResourceLocation BOOK = new ResourceLocation(NecroCraft.ID,
            "textures/gui/bestiary_book.png");
    private static final int BOOK_WIDTH = 640;
    private static final int BOOK_HEIGHT = 360;
    private static final int INK = BestiaryStyle.INK;
    private static final int PAPER = BestiaryStyle.PAPER;
    private static final int GOLD = BestiaryStyle.GOLD;
    private static final int DARK = BestiaryStyle.DARK;
    private static final int GREEN = BestiaryStyle.GREEN;

    private static final int LIST_X = 76;
    private static final int LIST_WIDTH = 228;
    private static final int LIST_TOP = 111;
    private static final int ROW_HEIGHT = 43;
    private static final int VISIBLE_ROWS = 4;
    private static final int LIST_HEIGHT = VISIBLE_ROWS * ROW_HEIGHT - 5;
    private static final int LIST_SCROLL_X = LIST_X + LIST_WIDTH + 4;
    private static final int LIST_SCROLL_WIDTH = 8;
    private static final int CHOOSER_ENTRY_Y = 284;
    private static final int CHOOSER_ENTRY_HEIGHT = 18;
    private static final int[] CARD_COLUMNS = {72, 188, 344, 460};
    private static final int CARD_TOP = 79;
    private static final int CARD_ROW_PITCH = 101;
    private static final int CARD_WIDTH = 108;
    private static final int CARD_HEIGHT = 92;
    private static final int CARDS_PER_PAGE = CARD_COLUMNS.length * 2;
    private static final int CHOOSER_FOOTER_Y = 300;
    private static final int CHOOSER_FOOTER_HEIGHT = 21;
    private static final int CHOOSER_BACK_X = 72;
    private static final int CHOOSER_BACK_WIDTH = 77;
    private static final int CHOOSER_PREVIOUS_X = 460;
    private static final int CHOOSER_NEXT_X = 543;
    private static final int CHOOSER_ARROW_WIDTH = 25;
    private static final int SUMMON_X = 349;
    private static final int ACTION_Y = 282;
    private static final int SUMMON_WIDTH = 70;
    private static final int SKILLS_X = 422;
    private static final int SKILLS_WIDTH = 50;
    private static final int LEVELING_X = 475;
    private static final int LEVELING_WIDTH = 57;
    private static final int CLOSE_X = 535;
    private static final int CLOSE_WIDTH = 39;
    private static final int ACTION_HEIGHT = 27;
    private static final int SKILL_LEFT = 359;
    private static final int SKILL_WIDTH = 205;
    private static final int SKILL_TOP = 130;
    private static final int SKILL_ROW_PITCH = 22;
    private static final int SKILL_ROW_HEIGHT = 21;
    private static final int SKILL_DESCRIPTION_TOP = 242;
    private static final int SKILL_DESCRIPTION_HEIGHT = 32;
    private static final int BINDING_X = 349;
    private static final int BINDING_Y = 313;
    private static final int BINDING_WIDTH = 225;
    private static final int BINDING_HEIGHT = 20;
    private static final int CHANGE_KEY_X = 506;
    private static final int CHANGE_KEY_WIDTH = 68;
    private static final int EDITOR_BUTTON_Y = 243;
    private static final int EDITOR_BUTTON_WIDTH = 94;
    private static final int UNBIND_X = 360;
    private static final int CANCEL_BIND_X = 469;
    private static final int RANK_BUTTON_X = 540;
    private static final int RANK_BUTTON_WIDTH = 20;
    private static final int RANK_BUTTON_HEIGHT = 17;
    private static final int GOLDEN_EGG_BUTTON_X = 480;
    private static final int GOLDEN_EGG_BUTTON_WIDTH = 54;
    private static final int GOLDEN_EGG_SLOT = SoulProgress.SKILL_COUNT - 1;
    private static final int MODEL_LEFT = 353;
    private static final int MODEL_RIGHT = 570;
    private static final int MODEL_TOP = 104;
    private static final int MODEL_BOTTOM = 226;
    private static final long REVEAL_DURATION_NS = 900_000_000L;
    private static final String[] TAB_KEYS = {"animals", "companions", "undead", "monsters", "bosses"};
    private static final int TAB_PITCH = (LIST_WIDTH + 3) / TAB_KEYS.length;
    private static final int TAB_WIDTH = TAB_PITCH - 3;
    private static final List<List<BestiaryPreview>> TABS = Arrays.asList(
            BestiaryPreview.entries(Category.ANIMAL), BestiaryPreview.entries(Category.COMPANION), BestiaryPreview.entries(Category.UNDEAD),
            BestiaryPreview.entries(Category.MONSTER), BestiaryPreview.entries(Category.BOSS));

    private final Map<BestiaryPreview, EntityLivingBase> models = new IdentityHashMap<>();
    private final BestiaryPageTurn pageTurn = new BestiaryPageTurn();
    private Map<ResourceLocation, Integer> counts = Collections.emptyMap();
    private Map<ResourceLocation, SoulProgress> souls = Collections.emptyMap();
    private int mana = -1;
    private int playerExperience;
    private int active;
    private int tab;
    private int selected;
    private int firstRow;
    private int listDragOffset = -1;
    private float scale;
    private float left;
    private float top;
    private int guiScale;
    private long selectedAt;
    private long progressChangedAt;
    private float progressFrom;
    private enum Page { SOUL, SKILLS, LEVELING, SUMMON_TREE, SUMMON_CARDS, STATUS, PLAYER_TREE, BOSS_INFO, SYSTEM }
    private final SummonTree summonTree = new SummonTree();

    private Page page = Page.SOUL;
    private Page beforeSummonCards = Page.SOUL;
    private int summonCardsPage;
    @Nullable
    private List<BestiaryPreview> unlockedCards;
    private int[] queenTameChances;
    private int[] playerUpgrades = new int[PlayerUpgrade.values().length];
    private final PlayerSkillTree playerTree = new PlayerSkillTree();

    void setQueenTameChances(int[] chances) {
        if (Arrays.equals(queenTameChances, chances)) return;
        BestiaryPreview entry = entries().get(selected);
        boolean wasTamed = tamedQueen(entry);
        long now = System.nanoTime();
        float currentFill = animatedProgress(entry, now);
        unlockedCards = null;
        queenTameChances = chances;
        if (wasTamed != tamedQueen(entry)) {
            progressFrom = currentFill;
            progressChangedAt = now;
        }
    }

    private int queenTameChance(ServantType type) {
        return queenTameChances == null ? -1 : queenTameChances[type.queenVariant.ordinal()];
    }
    void setPlayerUpgrades(int[] ranks) {
        playerUpgrades = ranks;
        if (playerTree.sync(ranks) && page == Page.PLAYER_TREE) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.25F));
        }
    }

    private int maxMana() {
        return BestiaryProgress.maxManaAtLevel(SoulProgress.levelAt(playerExperience))
                + PlayerUpgrade.RESERVE.manaBonus(playerUpgrades[PlayerUpgrade.RESERVE.ordinal()]);
    }
    private int selectedSkill;
    private KeyBinding editedBinding;
    private String bindingProblem;
    private boolean goldenEggReady;
    private boolean revealingSoul;
    private long revealStartedAt;

    BestiaryScreen() {}

    @Override
    public void updateScreen() {
        playerTree.tick();
    }

    @Override
    public void initGui() {
        playerTree.cancelPress();
        pageTurn.release();
        scale = Math.min((width - 8.0F) / BOOK_WIDTH, (height - 8.0F) / BOOK_HEIGHT);
        left = (width - BOOK_WIDTH * scale) / 2;
        top = (height - BOOK_HEIGHT * scale) / 2;
        guiScale = new ScaledResolution(mc).getScaleFactor();
        selectedAt = progressChangedAt = System.nanoTime();
    }

    void setProgress(Map<ResourceLocation, Integer> progress, int mana, int active, int playerExperience,
                     Map<ResourceLocation, SoulProgress> souls) {
        BestiaryPreview entry = entries().get(selected);
        int previous = kills(entry);
        long now = System.nanoTime();
        float currentFill = animatedProgress(entry, now);
        counts = progress;
        unlockedCards = null;
        this.souls = souls;
        this.playerExperience = playerExperience;
        this.mana = mana;
        this.active = active;
        if (previous != kills(entry)) {
            progressFrom = currentFill;
            progressChangedAt = now;
        }
    }

    void setGoldenEggReady(boolean ready) {
        goldenEggReady = ready;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        boolean turning = pageTurn.isTurning();
        int x = turning ? -1 : bookX(mouseX);
        int y = turning ? -1 : bookY(mouseY);
        GlStateManager.pushMatrix();
        GlStateManager.translate(left, top, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        try {
            drawBook(x, y);
            int x0 = Math.round(left * guiScale);
            int x1 = Math.round((left + BOOK_WIDTH * scale) * guiScale);
            int y0 = Math.round(top * guiScale);
            int y1 = Math.round((top + BOOK_HEIGHT * scale) * guiScale);
            pageTurn.frame(x0, mc.displayHeight - y1, x1 - x0, y1 - y0, mc.displayWidth, mc.displayHeight,
                    BOOK_WIDTH, BOOK_HEIGHT);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawBook(int x, int y) {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        mc.getTextureManager().bindTexture(BOOK);
        drawModalRectWithCustomSizedTexture(0, 0, 0, 0, BOOK_WIDTH, BOOK_HEIGHT, BOOK_WIDTH, BOOK_HEIGHT);
        GlStateManager.disableBlend();

        if (page == Page.SUMMON_TREE) {
            summonTree.draw(mc,x,y,counts);
            return;
        }
        if (page == Page.SUMMON_CARDS) {
            drawSummonCards(x, y);
            return;
        }
        if (page == Page.STATUS || page == Page.PLAYER_TREE || page == Page.BOSS_INFO || page == Page.SYSTEM) {
            drawReferencePage(x, y);
            return;
        }
        centered(I18n.format("necrocraft.bestiary.title"), 320, 32, 2.2F, PAPER, true);
        drawTabs(x, y);
        drawList(x, y);
        drawChooserButton(SummonWheel.text("tree"), LIST_X, CHOOSER_ENTRY_Y, LIST_WIDTH, CHOOSER_ENTRY_HEIGHT,
                editedBinding == null, x, y);
        drawChooserButton(referenceText("status"), 76, 49, 100, 16, editedBinding == null, x, y);
        drawChooserButton(referenceText("tree"), 182, 49, 122, 16, editedBinding == null, x, y);
        drawChooserButton(referenceText("boss"), 349, 49, 110, 16, editedBinding == null, x, y);
        drawChooserButton(referenceText("system"), 464, 49, 110, 16, editedBinding == null, x, y);
        if (mana >= 0) {
            drawFittedLabel(I18n.format("necrocraft.hud.mana", mana, maxMana()), 170, 307, 154, INK);
            BestiaryClient.MANA_GAUGE.draw(94, 313, 152, 6, true);
        }
        drawDetail(entries().get(selected), x, y);
    }

    private static String referenceText(String key, Object... values) {
        return I18n.format("necrocraft.bestiary.reference." + key, values);
    }

    private PersonalSkill ritualFocus;
    private static final int RITUAL_SLOTS = 10, RITUAL_BACK = RITUAL_SLOTS+PersonalSkill.SLOTS, RITUAL_TAB = RITUAL_BACK+1,
            RITUAL_PREVIEW = RITUAL_TAB+1, TRIAL_ACTION = RITUAL_PREVIEW+1;
    private static final int[][] RITUAL_BUTTONS = {
            {86,71,222,19}, {86,90,222,19}, {86,109,222,19}, {86,128,222,19}, {86,147,222,19},
            {86,166,222,19}, {86,185,222,19}, {86,204,222,19}, {86,223,222,19}, {86,242,222,19},
            {346,237,39,21}, {389,237,39,21}, {432,237,39,21}, {475,237,39,21}, {518,237,39,21},
            {76,279,106,20}, {202,279,130,24}, {346,279,216,23}, {346,237,216,21}
    };
    private final float[] ritualHover = new float[RITUAL_BUTTONS.length], ritualDepth = new float[RITUAL_BUTTONS.length];
    private int ritualHeld = -1, ritualMouse;
    private long ritualFrame;
    private long ritualPreviewAt;
    private boolean knifeConfirm;
    private boolean knifeStage(int bit) { return (RitualWheel.trialFlags & bit) != 0; }
    private boolean knifeAction() {
        return ritualFocus == PersonalSkill.KNIFE && !RitualWheel.known(ritualFocus) && ritualPreviewAt == 0
                && knifeStage(studio.osx2.necrocraft.PersonalTrials.VOID_WIN);
    }
    private float ritualDelta;

    private int ritualHit(int x, int y, int mouse) {
        int[] trial = RITUAL_BUTTONS[TRIAL_ACTION];
        if (knifeAction() && inside(x,y,trial[0],trial[1],trial[2],trial[3])) return mouse == 0 ? TRIAL_ACTION : -1;
        int[] preview = RITUAL_BUTTONS[RITUAL_PREVIEW];
        if (ritualFocus != null && mouse == 0 && inside(x,y,preview[0],preview[1],preview[2],preview[3])) return RITUAL_PREVIEW;
        int start = ritualFocus == null ? RITUAL_TAB : mouse == 1 ? RITUAL_SLOTS : 0;
        int end = ritualFocus == null ? RITUAL_TAB+1 : mouse == 1 ? RITUAL_BACK : RITUAL_TAB;
        if (mouse != 0 && (mouse != 1 || ritualFocus == null)) return -1;
        for (int i=start;i<end;i++) {
            if (ritualPreviewAt != 0 && i >= RITUAL_SLOTS && i < RITUAL_BACK) continue;
            if (mouse == 0 && i >= RITUAL_SLOTS && i < RITUAL_BACK && !RitualWheel.known(ritualFocus)) continue;
            int[] b=RITUAL_BUTTONS[i];
            if (inside(x,y,b[0],b[1],b[2],b[3])) return i;
        }
        return -1;
    }

    private int drawRitualButton(int id, String name, boolean enabled, boolean selected, int x, int y, int gem) {
        int[] b=RITUAL_BUTTONS[id];
        boolean over=inside(x,y,b[0],b[1],b[2],b[3]);
        ritualHover[id]=RitualGilding.ease(ritualHover[id],enabled && over ? 1 : selected ? .52F : 0,ritualDelta,15);
        ritualDepth[id]=RitualGilding.ease(ritualDepth[id],ritualHeld==id && over ? 1 : 0,ritualDelta,28);
        int offset=Math.round(ritualDepth[id]*2);
        RitualGilding.button(mc,b[0],b[1]+offset,b[2],b[3],ritualHover[id],enabled);
        drawFittedLabel(name,b[0]+b[2]/2,b[1]+(b[3]-8)/2+offset,b[2]-14,enabled ? PAPER : BestiaryStyle.MUTED);
        if (gem != 0) RitualGilding.gem(b[0]+b[2]-10,b[1]+b[3]/2+offset,2,gem);
        return offset;
    }

    private void drawRitualBook(int x, int y) {
        RitualGilding.panel(mc,76,64,244,206);
        RitualGilding.panel(mc,333,64,242,206);
        for (PersonalSkill skill : PersonalSkill.values()) {
            int id = skill.ordinal();
            int offset = drawRitualButton(id,I18n.format(skill.nameKey()),true,skill==ritualFocus,x,y,skill==ritualFocus ? skill.color : 0);
            RitualWheel.icon(mc,skill,102,RITUAL_BUTTONS[id][1]+10+offset,19,RitualWheel.known(skill));
        }
        drawFittedLabel(I18n.format(ritualFocus.nameKey()),453,76,214,ritualFocus.color);
        RitualWheel.icon(mc, ritualFocus, 355, 80, 26, RitualWheel.known(ritualFocus));
        drawRitualButton(RITUAL_BACK,referenceText("back"),true,false,x,y,0);
        String preview = ritualPreviewAt == 0 ? "open" : "close";
        drawRitualButton(RITUAL_PREVIEW,I18n.format("necrocraft.ritual.preview."+preview),true,false,x,y,ritualFocus.color);
        if (ritualPreviewAt != 0) {
            double elapsed=(ritualFrame-ritualPreviewAt)/50_000_000.0;
            RitualPreview.draw(ritualFocus,454,151,elapsed);
            String note=ritualFocus==PersonalSkill.VOID_SENSE ? "necrocraft.ritual.void_sense.preview."+RitualPreview.voidStage(elapsed)
                    : "necrocraft.ritual.preview.note";
            drawFittedLabel(I18n.format(note),454,220,212,BestiaryStyle.BODY_TEXT);
            return;
        }
        drawFittedParagraph(I18n.format(ritualFocus.nameKey()+".effect"),346,96,216,46,PAPER);
        drawFittedParagraph(I18n.format("necrocraft.ritual.cost",ritualFocus.cost,ritualFocus.seconds),346,145,216,18,PAPER);
        boolean known = RitualWheel.known(ritualFocus);
        String hint;
        if (known) hint = I18n.format("necrocraft.ritual.slot_hint");
        else if (ritualFocus == PersonalSkill.CIRCLE) hint = I18n.format("necrocraft.ritual.goal",RitualWheel.kills,5);
        else if (ritualFocus == PersonalSkill.BLOOD) hint = I18n.format(ritualFocus.goalKey(),counts.getOrDefault(new ResourceLocation("minecraft","skeleton"),0));
        else if (ritualFocus == PersonalSkill.SLASH) {
            int wins = 0;
            for (studio.osx2.necrocraft.QueenVariant v : studio.osx2.necrocraft.QueenVariant.values()) if (counts.getOrDefault(v.soulId,0)>0) wins++;
            hint = I18n.format(ritualFocus.goalKey(),Math.min(2,wins));
        } else if (knifeAction()) hint = I18n.format("necrocraft.trial." + (knifeStage(studio.osx2.necrocraft.PersonalTrials.AIM_DONE)
                ? knifeConfirm ? "confirm_hint" : "offer_hint" : "aim_hint"));
        else hint = I18n.format(ritualFocus.goalKey());
        drawFittedParagraph(hint,346,171,216,54,BestiaryStyle.BODY_TEXT);
        if (knifeAction()) {
            drawRitualButton(TRIAL_ACTION,I18n.format("necrocraft.trial." + (knifeStage(studio.osx2.necrocraft.PersonalTrials.AIM_DONE)
                    ? knifeConfirm ? "confirm" : "offer" : "start")),true,false,x,y,ritualFocus.color);
            return;
        }
        for (int i=0;i<PersonalSkill.SLOTS;i++) {
            boolean placed=PersonalSkill.at(RitualWheel.layout,i)==ritualFocus;
            PersonalSkill assigned = PersonalSkill.at(RitualWheel.layout,i);
            drawRitualButton(RITUAL_SLOTS+i,String.valueOf(i+1),known,placed,x,y,
                    assigned==null ? 0 : RitualWheel.known(assigned) ? assigned.color : BestiaryStyle.MUTED);
        }
    }

    private void drawReferencePage(int x, int y) {
        String title = page == Page.STATUS ? "status" : page == Page.PLAYER_TREE ? "tree" : page == Page.SYSTEM ? "system" : "boss";
        drawFittedLabel(referenceText(title), 320, 34, 340, PAPER);
        if (page != Page.PLAYER_TREE) drawChooserButton(referenceText("back"), 76, 279, 106, 20, true, x, y);
        if (page == Page.SYSTEM) {
            drawSystem(x, y);
        } else if (page == Page.BOSS_INFO) {
            drawBossReference();
        } else if (page == Page.PLAYER_TREE) {
            long now=System.nanoTime();
            ritualDelta=Math.min(.05F,(now-ritualFrame)*1e-9F); ritualFrame=now;
            if (ritualFocus != null) { drawRitualBook(x,y); return; }
            playerTree.draw(mc, x, y, playerUpgrades);
            int kills = counts.getOrDefault(studio.osx2.necrocraft.RestorationCircle.CHALLENGE_MOB, 0);
            int required = studio.osx2.necrocraft.RestorationCircle.REQUIRED_KILLS;
            String ritual = kills >= required ? I18n.format("necrocraft.ritual.controls", RitualWheel.KEY.getDisplayName())
                    : I18n.format("necrocraft.ritual.goal", kills, required);
            RitualGilding.button(mc,349,279,225,38,0,true);
            fontRenderer.drawString(I18n.format("necrocraft.ritual.circle"), 357, 285, PAPER, false);
            drawFittedParagraph(ritual, 357, 297, 209, 17, BestiaryStyle.BODY_TEXT);
            drawRitualButton(RITUAL_TAB,I18n.format("necrocraft.ritual.tab"),true,false,x,y,0);
        } else {
            drawPlayerStatus(x, y);
        }
    }

    private void drawPlayerStatus(int x, int y) {
        int playerLevel = SoulProgress.levelAt(playerExperience);
        referenceCard(76, 77, 228, 62, "status.necromancer",
                I18n.format("necrocraft.bestiary.player_level", playerLevel, experienceLabel(playerExperience)));
        referenceCard(76, 149, 228, 59, "status.army", mana < 0 ? armyText("pending")
                : I18n.format("necrocraft.bestiary.army_status", mana, maxMana(), active, Servants.ARMY_LIMIT));
        if (mana >= 0) BestiaryClient.MANA_GAUGE.draw(84, 189, 212, 9, true);
        referenceCard(349, 77, 225, 80, "status.vanilla",
                referenceText("status.vanilla.body", mc.player == null ? 0 : mc.player.experienceLevel));
        drawChooserButton(referenceText("tree"), 349, 173, 225, 24, true, x, y);
    }

    private void openPlayerTree() {
        ritualFocus = null;
        ritualPreviewAt = 0;
        ritualHeld = -1;
        playerTree.open();
        page = Page.PLAYER_TREE;
        playClick();
    }

    // ---------------------------------------------------------------------------------------- the System page

    private final float[] systemFill = new float[4];
    private long systemFrame;

    private static final int[][] SYSTEM_BUTTONS = {{76, 208, 228, 20}, {76, 232, 112, 20}, {192, 232, 112, 20}};

    private static int[] systemRowButton(int row) { return new int[]{349 + 158, 69 + row * 50 + 6, 59, 17}; }

    private void openSystem() {
        page = Page.SYSTEM;
        systemFrame = 0;
        studio.osx2.necrocraft.BestiaryProgressNetwork.requestProgress();
        playClick();
    }

    private static String systemText(String key, Object... values) {
        return I18n.format("necrocraft.bestiary.system." + key, values);
    }

    private void drawSystem(int x, int y) {
        long now = System.nanoTime();
        float dt = systemFrame == 0 ? 0 : Math.min(.1F, (now - systemFrame) * 1e-9F);
        systemFrame = now;
        double pulse = .5 + .5 * Math.sin(now * 1e-9 * 4.0);
        int rank = SystemClient.rank;
        // The rank panel: four nodes joined by a line, filled up to the current rank.
        panel(76, 69, 228, 92, GOLD, DARK);
        fontRenderer.drawString(systemText("rank"), 84, 75, PAPER, false);
        int lineY = 101;
        drawRect(98, lineY - 1, 282, lineY + 1, 0xff1d140f);
        drawRect(98, lineY - 1, 98 + 61 * Math.min(rank, 3), lineY + 1, 0xffd9a24d);
        long sinceRank = (now - SystemClient.rankChangedAt) / 1_000_000L;
        for (int i = 0; i < 4; i++) {
            int cx = 98 + i * 61;
            boolean reached = i <= rank;
            int glow = i == rank ? (int) (60 + 90 * pulse) : 0;
            if (SystemClient.rankChangedAt != 0 && sinceRank < 1800 && i == rank) glow = 255 - (int) (sinceRank * 255 / 1800) + glow / 3;
            glow = Math.min(255, glow);
            if (glow > 0) drawRect(cx - 12, lineY - 12, cx + 12, lineY + 12, (glow / 3 << 24) | 0xffcf68);
            drawRect(cx - 8, lineY - 8, cx + 8, lineY + 8, reached ? 0xffffe4ad : 0xff705037);
            drawRect(cx - 6, lineY - 6, cx + 6, lineY + 6, reached ? (i == rank ? 0xff6ccf6a : 0xffb47d43) : 0xff3a2920);
            drawFittedLabel(I18n.format("necrocraft.system.rank." + i), cx, lineY + 20, 56, reached ? PAPER : BestiaryStyle.MUTED);
        }
        drawFittedLabel(systemText("bonus", SystemClient.health / 2), 190, 143, 210, BestiaryStyle.BODY_TEXT);
        fontRenderer.drawString(rank >= 3 ? systemText("top") : systemText("next", I18n.format("necrocraft.system.rank." + (rank + 1))), 84, 150, BestiaryStyle.MUTED, false);

        // The clock until the contracts change.
        panel(76, 167, 228, 34, GOLD, DARK);
        int seconds = SystemClient.secondsToRefresh();
        fontRenderer.drawString(systemText("refresh", seconds / 60, String.format("%02d", seconds % 60)), 84, 173, PAPER, false);
        drawRect(84, 187, 296, 193, 0xff1d140f);
        drawRect(84, 187, 84 + Math.round(212 * Math.min(1F, seconds / 1200F)), 193, 0xff7c9fd0);

        drawChooserButton(systemText("gate"), SYSTEM_BUTTONS[0][0], SYSTEM_BUTTONS[0][1], SYSTEM_BUTTONS[0][2], SYSTEM_BUTTONS[0][3], true, x, y);
        drawChooserButton(systemText("track"), SYSTEM_BUTTONS[1][0], SYSTEM_BUTTONS[1][1], SYSTEM_BUTTONS[1][2], SYSTEM_BUTTONS[1][3], true, x, y);
        drawChooserButton(systemText("return"), SYSTEM_BUTTONS[2][0], SYSTEM_BUTTONS[2][1], SYSTEM_BUTTONS[2][2], SYSTEM_BUTTONS[2][3], true, x, y);

        // Contracts and the trial of the rank.
        SystemClient.Row[] rows = SystemClient.rows;
        if (rows.length == 0) fontRenderer.drawString(systemText("empty"), 357, 80, BestiaryStyle.MUTED, false);
        for (int i = 0; i < rows.length && i < systemFill.length; i++) {
            SystemClient.Row row = rows[i];
            int top = 69 + i * 50;
            int border = row.status == 2 ? (pulse > .5 ? GREEN : GOLD) : row.status == 3 ? BestiaryStyle.FRAME_MUTED : row.trial ? 0xffcf68d0 : GOLD;
            panel(349, top, 225, 46, border, DARK);
            int color = row.status == 3 ? BestiaryStyle.MUTED : PAPER;
            String name = I18n.format("necrocraft.system.quest." + row.id + ".name");
            fontRenderer.drawString(fontRenderer.trimStringToWidth(name, 146), 357, top + 5, color, false);
            drawFittedParagraph(I18n.format("necrocraft.system.quest." + row.id + ".desc"), 357, top + 15, 146, 17, BestiaryStyle.BODY_TEXT);
            float goal = row.status == 3 ? 1F : Math.min(1F, row.progress / (float) Math.max(1, row.target));
            systemFill[i] += (goal - systemFill[i]) * Math.min(1F, dt * 8F);
            drawRect(357, top + 36, 503, top + 41, 0xff1d140f);
            int fill = Math.round(146 * systemFill[i]);
            drawRect(357, top + 36, 357 + fill, top + 41, row.status == 2 ? 0xff6ccf6a : row.trial ? 0xffcf68d0 : 0xffd9a24d);
            int[] button = systemRowButton(i);
            String label = row.status == 0 ? systemText("accept") : row.status == 1 ? systemText("taken", row.progress, row.target)
                    : row.status == 2 ? systemText("claim") : systemText("done");
            drawChooserButton(label, button[0], button[1], button[2], button[3], row.status == 0 || row.status == 2, x, y);
            String reward = systemText("reward", row.exp, row.levels) + (row.rankGain > 0 ? " " + systemText("rank_up") : "");
            drawFittedParagraph(reward, 507, top + 26, 62, 19, row.status == 3 ? BestiaryStyle.MUTED : 0xff9fd08c);
            fontRenderer.drawString(row.trial ? systemText("trial") : systemText("daily"), 507, top + 36, BestiaryStyle.MUTED, false);
        }
    }

    private void clickSystem(int x, int y) {
        for (int i = 0; i < SYSTEM_BUTTONS.length; i++) {
            int[] b = SYSTEM_BUTTONS[i];
            if (inside(x, y, b[0], b[1], b[2], b[3])) {
                studio.osx2.necrocraft.BestiaryProgressNetwork.systemAction(i == 0 ? 2 : i == 1 ? 4 : 3, "");
                playClick();
                close();
                return;
            }
        }
        SystemClient.Row[] rows = SystemClient.rows;
        for (int i = 0; i < rows.length && i < systemFill.length; i++) {
            int[] b = systemRowButton(i);
            if (!inside(x, y, b[0], b[1], b[2], b[3])) continue;
            if (rows[i].status == 0 || rows[i].status == 2) {
                studio.osx2.necrocraft.BestiaryProgressNetwork.systemAction(rows[i].status == 0 ? 0 : 1, rows[i].id);
                playClick();
            }
            return;
        }
    }
    private void drawBossReference() {
        NecroCraftConfig.SpiderQueen config = NecroCraftConfig.SPIDER_QUEEN;
        referenceCard(76, 69, 228, 45, "boss.phase1", referenceText("boss.phase1.body"));
        referenceCard(76, 117, 228, 43, "boss.phase2", referenceText("boss.phase2.body"));
        referenceCard(76, 163, 228, 58, "boss.phase3",
                referenceText("boss.phase3.body", studio.osx2.necrocraft.QueenMarker.HEALING_HITS, config.cocoonHealPercentPerSecond,
                        config.cocoonVeilSeconds));
        referenceCard(76, 224, 228, 48, "boss.tame", referenceText("boss.tame.body", config.tameEssences));
        int luck = 2 * playerUpgrades[PlayerUpgrade.LUCK.ordinal()];
        referenceCard(349, 69, 225, 43, "boss.silk", referenceText("boss.silk.body"));
        referenceCard(349, 115, 225, 46, "boss.gear", referenceText("boss.gear.body",
                SpiderQueenLoot.gearChance(config.bladeDropChance, luck), SpiderQueenLoot.gearChance(config.chestplateDropChance, luck)));
        referenceCard(349, 164, 225, 47, "boss.essence", referenceText("boss.essence.body"));
        referenceCard(349, 214, 225, 57, "boss.egg", referenceText("boss.egg.body"));
    }

    private void referenceCard(int x, int y, int width, int height, String title, String body) {
        panel(x, y, width, height, GOLD, DARK);
        fontRenderer.drawString(referenceText(title), x + 8, y + 6, PAPER, false);
        drawFittedParagraph(body, x + 8, y + 18, width - 16, height - 21, BestiaryStyle.BODY_TEXT);
    }

    private void drawSummonCards(int x, int y) {
        centered(cardsText("title"), 320, 32, 2, PAPER, true);
        List<BestiaryPreview> cards = summonCards();
        int pages = cardPageCount(cards.size());
        String rightNote = null;
        int start = summonCardsPage * CARDS_PER_PAGE;
        int end = Math.min(start + CARDS_PER_PAGE, cards.size());
        for (int index = start; index < end; index++) {
            BestiaryPreview entry = cards.get(index);
            ServantType type = entry.type;
            String hint = summonHint(entry, type);
            int position = index - start;
            boolean hover = insideSummonCard(x, y, position);
            drawSummonCard(entry, type, position, hover, "aim".equals(hint));
            if (hover) rightNote = summonHintText(hint, type);
        }
        if (cards.isEmpty()) {
            panel(72, 116, 224, 66, GOLD, DARK);
            centered(cardsText(mana < 0 ? "loading" : "empty"), 184, 134, 1, PAPER, true);
            if (mana >= 0) drawFittedParagraph(cardsText("unlock"), 85, 149, 198, 24, PAPER);
        } else {
            drawFittedLabel(cardsText("choose_hint"), 184, 286, 224, INK);
            if (rightNote != null) drawFittedLabel(rightNote, 456, 286, 224, INK);
        }

        drawChooserButton(cardsText("back"), CHOOSER_BACK_X, CHOOSER_FOOTER_Y,
                CHOOSER_BACK_WIDTH, CHOOSER_FOOTER_HEIGHT, true, x, y);
        if (mana >= 0) {
            drawFittedLabel(I18n.format("necrocraft.bestiary.army_status", mana,
                    maxMana(), active, Servants.ARMY_LIMIT),
                    227, 311, 130, INK);
        }
        if (pages > 1) {
            drawChooserButton("<", CHOOSER_PREVIOUS_X, CHOOSER_FOOTER_Y, CHOOSER_ARROW_WIDTH,
                    CHOOSER_FOOTER_HEIGHT, summonCardsPage > 0, x, y);
            centered((summonCardsPage + 1) + " / " + pages, 514, 311, 1, INK, false);
            drawChooserButton(">", CHOOSER_NEXT_X, CHOOSER_FOOTER_Y, CHOOSER_ARROW_WIDTH,
                    CHOOSER_FOOTER_HEIGHT, summonCardsPage + 1 < pages, x, y);
        }
    }

    private static String armyText(String key) { return I18n.format("necrocraft.bestiary.army_menu." + key); }

    private void drawSummonCard(BestiaryPreview entry, ServantType type, int position, boolean hover, boolean available) {
        int x = CARD_COLUMNS[position % CARD_COLUMNS.length];
        int y = summonCardTop(position);
        int border = hover && available ? GREEN : 0xff947047;
        panel(x, y, CARD_WIDTH, CARD_HEIGHT, border, hover && available ? 0xff403823 : 0xff38271d);
        drawRect(x + 2, y + 2, x + CARD_WIDTH - 2, y + CARD_HEIGHT - 2, 0xff3e3024);
        drawRect(x + 3, y + 3, x + CARD_WIDTH - 3, y + CARD_HEIGHT - 3, 0xff795936);
        int upper;
        int lower;
        if (type.category == Category.UNDEAD) {
            upper = 0xff35283e;
            lower = 0xff232128;
        } else if (type.category == Category.MONSTER) {
            upper = 0xff30382b;
            lower = 0xff1c2521;
        } else {
            upper = 0xff443625;
            lower = 0xff25251b;
        }
        drawGradientRect(x + 4, y + 4, x + CARD_WIDTH - 4, y + 65, upper, lower);
        drawGradientRect(x + 19, y + 54, x + CARD_WIDTH - 19, y + 62, 0xff302a21, 0xff201a16);
        drawRect(x + 24, y + 56, x + CARD_WIDTH - 24, y + 57, 0xff806c48);
        drawRect(x + 5, y + 5, x + 11, y + 6, border);
        drawRect(x + 5, y + 5, x + 6, y + 11, border);
        drawRect(x + CARD_WIDTH - 11, y + 5, x + CARD_WIDTH - 5, y + 6, border);
        drawRect(x + CARD_WIDTH - 6, y + 5, x + CARD_WIDTH - 5, y + 11, border);
        float yaw = hover ? -28 + (float) Math.sin(System.nanoTime() / 650_000_000.0) * 9 : -28;
        drawModel(entry, x + CARD_WIDTH / 2, y + 59, 49, yaw, false);

        drawGradientRect(x + 4, y + 65, x + CARD_WIDTH - 4, y + CARD_HEIGHT - 4, 0xff503623, 0xff33231b);
        drawRect(x + 4, y + 65, x + CARD_WIDTH - 4, y + 66, border);
        drawFittedLabel(name(entry), x + CARD_WIDTH / 2, y + 73, CARD_WIDTH - 12, PAPER);
        drawFittedLabel(cardsText("cost", type.manaCost, type.armySlots), x + CARD_WIDTH / 2, y + 84,
                CARD_WIDTH - 12, available ? 0xffb7dff2 : 0xffc1a994);
    }

    private void drawChooserButton(String label, int left, int top, int width, int height, boolean enabled, int x, int y) {
        boolean hover = enabled && inside(x, y, left, top, width, height);
        panel(left, top, width, height, hover ? GREEN : GOLD, hover ? BestiaryStyle.HOVER_BODY : DARK);
        drawFittedLabel(label, left + width / 2, top + height / 2, width - 8, enabled ? PAPER : BestiaryStyle.MUTED);
    }

    private List<BestiaryPreview> summonCards() {
        if (unlockedCards != null) return unlockedCards;
        List<BestiaryPreview> cards = new ArrayList<>();
        for (List<BestiaryPreview> category : TABS) {
            for (BestiaryPreview entry : category) {
                ServantType type = entry.type;
                if (type != null && isUnlocked(entry) && (!type.isQueen() || queenTameChance(type) == 0)) cards.add(entry);
            }
        }
        unlockedCards = cards;
        summonCardsPage = Math.min(summonCardsPage, cardPageCount(cards.size()) - 1);
        return cards;
    }

    private static int cardPageCount(int count) { return Math.max(1, (count + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE); }

    private static int summonCardTop(int position) { return CARD_TOP + position / CARD_COLUMNS.length * CARD_ROW_PITCH; }

    private static boolean insideSummonCard(int x, int y, int position) {
        return inside(x, y, CARD_COLUMNS[position % CARD_COLUMNS.length], summonCardTop(position), CARD_WIDTH, CARD_HEIGHT);
    }

    private static String cardsText(String key, Object... args) {
        return I18n.format("necrocraft.bestiary.cards." + key, args);
    }

    private void openSummonCards() {
        beforeSummonCards = page;
        page = Page.SUMMON_CARDS;
        summonCardsPage = 0;
        playClick();
    }

    private void leaveSummonCards() {
        page = beforeSummonCards;
        playClick();
    }

    private void changeSummonCardPage(int steps, int pages) {
        int next = Math.max(0, Math.min(pages - 1, summonCardsPage + steps));
        if (next != summonCardsPage) {
            summonCardsPage = next;
            playClick();
        }
    }

    private void clickSummonCards(int x, int y) {
        if (inside(x, y, CHOOSER_BACK_X, CHOOSER_FOOTER_Y, CHOOSER_BACK_WIDTH, CHOOSER_FOOTER_HEIGHT)) {
            leaveSummonCards();
            return;
        }
        List<BestiaryPreview> cards = summonCards();
        int pages = cardPageCount(cards.size());
        if (inside(x, y, CHOOSER_PREVIOUS_X, CHOOSER_FOOTER_Y, CHOOSER_ARROW_WIDTH, CHOOSER_FOOTER_HEIGHT)) {
            changeSummonCardPage(-1, pages);
            return;
        }
        if (inside(x, y, CHOOSER_NEXT_X, CHOOSER_FOOTER_Y, CHOOSER_ARROW_WIDTH, CHOOSER_FOOTER_HEIGHT)) {
            changeSummonCardPage(1, pages);
            return;
        }
        int start = summonCardsPage * CARDS_PER_PAGE;
        for (int i = start; i < Math.min(start + CARDS_PER_PAGE, cards.size()); i++) {
            if (insideSummonCard(x, y, i - start)) {
                BestiaryPreview entry = cards.get(i);
                ServantType type = entry.type;
                if ("aim".equals(summonHint(entry, type))) {
                    playClick();
                    BestiaryProgressNetwork.requestSummon(type);
                    close();
                }
                return;
            }
        }
    }

    private void drawTabs(int mouseX, int mouseY) {
        for (int i = 0; i < TAB_KEYS.length; i++) {
            int x = LIST_X + i * TAB_PITCH;
            boolean active = tab == i;
            boolean hover = inside(mouseX, mouseY, x, 69, TAB_WIDTH, 25);
            panel(x, 69, TAB_WIDTH, 25, active ? GREEN : GOLD,
                    active ? 0xff3b5326 : hover ? 0xff5d4130 : DARK);
            drawFittedLabel(I18n.format("necrocraft.bestiary.tab." + TAB_KEYS[i]), x + TAB_WIDTH / 2, 82, TAB_WIDTH - 6, PAPER);
        }
        drawRect(LIST_X + 6, 102, LIST_X + LIST_WIDTH - 6, 103, 0xff9b6b41);
    }

    private void drawList(int mouseX, int mouseY) {
        List<BestiaryPreview> entries = entries();
        int end = Math.min(entries.size(), firstRow + VISIBLE_ROWS);
        for (int index = firstRow; index < end; index++) {
            BestiaryPreview entry = entries.get(index);
            int y = LIST_TOP + (index - firstRow) * ROW_HEIGHT;
            boolean active = index == selected;
            boolean hover = inside(mouseX, mouseY, LIST_X, y, LIST_WIDTH, ROW_HEIGHT - 5);
            panel(LIST_X, y, LIST_WIDTH, ROW_HEIGHT - 5, active ? GREEN : 0xffa87950,
                    active ? 0xff304720 : hover ? 0xffefd19a : 0xffdcb580);
            drawRect(LIST_X + 7, y + 5, LIST_X + 38, y + 33, active ? 0xff233218 : 0xffb58b60);
            boolean silhouette = !isUnlocked(entry) || (!tamedQueen(entry) && BestiaryClient.hasPendingReveal(entry.id));
            if(entry.guide!=null && !silhouette) guideImage(entry.guide,"portrait",LIST_X+8,y+5,28,28);
            else drawModel(entry, LIST_X + 22, y + 30, 22, -28, silhouette);
            int color = active ? PAPER : INK;
            String name = name(entry);
            String count = count(entry);
            int nameX = LIST_X + 46;
            int nameWidth = LIST_X + LIST_WIDTH - 18 - fontRenderer.getStringWidth(count) - nameX;
            float nameScale = Math.min(1, Math.min(138, nameWidth) / (float) Math.max(1, fontRenderer.getStringWidth(name)));
            GlStateManager.pushMatrix();
            GlStateManager.translate(nameX, y + 15, 0);
            GlStateManager.scale(nameScale, nameScale, 1);
            fontRenderer.drawString(name, 0, 0, color, active);
            GlStateManager.popMatrix();
            fontRenderer.drawString(count, LIST_X + LIST_WIDTH - 12 - fontRenderer.getStringWidth(count),
                    y + 15, color, active);
        }
        if (entries.size() > VISIBLE_ROWS) {
            int thumb = listThumbHeight(entries.size());
            int position = listThumbTop(entries.size(), thumb);
            boolean hover = inside(mouseX, mouseY, LIST_SCROLL_X, LIST_TOP, LIST_SCROLL_WIDTH, LIST_HEIGHT);
            drawRect(LIST_SCROLL_X, LIST_TOP, LIST_SCROLL_X + LIST_SCROLL_WIDTH, LIST_TOP + LIST_HEIGHT, 0xff694831);
            drawRect(LIST_SCROLL_X + 1, position, LIST_SCROLL_X + LIST_SCROLL_WIDTH - 1, position + thumb,
                    hover || listDragOffset >= 0 ? GREEN : 0xff8caa51);
        }
    }

    private static int listThumbHeight(int count) {
        return Math.max(12, LIST_HEIGHT * VISIBLE_ROWS / count);
    }

    private int listThumbTop(int count, int thumb) {
        return LIST_TOP + Math.round((float) (LIST_HEIGHT - thumb) * firstRow / (count - VISIBLE_ROWS));
    }

    private void dragList(int y, int count, int thumb) {
        int last = count - VISIBLE_ROWS;
        int row = Math.round((float) (y - listDragOffset - LIST_TOP) * last / (LIST_HEIGHT - thumb));
        firstRow = Math.max(0, Math.min(last, row));
    }

    private void drawDetail(BestiaryPreview entry, int mouseX, int mouseY) {
        panel(349, 67, 225, 26, GOLD, DARK);
        String title = name(entry);
        centered(title, 461, 80, Math.min(1.65F, 209.0F / Math.max(1, fontRenderer.getStringWidth(title))),
                PAPER, true);
        if(entry.guide!=null) {
            drawGuide(entry,mouseX,mouseY);
            return;
        }

        if (page == Page.SKILLS) {
            if (editedBinding == null) {
                drawSkills(entry, mouseX, mouseY);
                drawSkillBinding(entry, mouseX, mouseY);
            } else {
                drawBindingEditor(entry, mouseX, mouseY);
            }
        } else if (page == Page.LEVELING) {
            drawLeveling(entry);
        } else {
            drawSoul(entry);
        }

        ServantType type = entry.type;
        String hint = summonHint(entry, type);
        boolean taming = "queen_untamed".equals(hint);
        boolean available = "aim".equals(hint) || taming;
        String label = taming ? I18n.format("necrocraft.queen.tame.button", queenTameChance(type)) : type != null
                ? I18n.format("necrocraft.bestiary.summon_cost", type.manaCost)
                : I18n.format("necrocraft.bestiary.summon");
        drawAction(label, SUMMON_X, SUMMON_WIDTH, available, insideAction(mouseX, mouseY, SUMMON_X, SUMMON_WIDTH));
        drawAction(I18n.format(page == Page.SKILLS ? "necrocraft.bestiary.model" : "necrocraft.bestiary.skills"),
                SKILLS_X, SKILLS_WIDTH, isUnlocked(entry),
                insideAction(mouseX, mouseY, SKILLS_X, SKILLS_WIDTH));
        drawAction(page == Page.LEVELING ? I18n.format("necrocraft.bestiary.model") : levelingText("button"),
                LEVELING_X, LEVELING_WIDTH, true, insideAction(mouseX, mouseY, LEVELING_X, LEVELING_WIDTH));
        drawAction(I18n.format("necrocraft.bestiary.close"), CLOSE_X, CLOSE_WIDTH,
                true, insideAction(mouseX, mouseY, CLOSE_X, CLOSE_WIDTH));
        if (editedBinding == null && insideAction(mouseX, mouseY, SUMMON_X, SUMMON_WIDTH)) {
            String detail = taming ? I18n.format("necrocraft.queen.tame.price", NecroCraftConfig.SPIDER_QUEEN.tameEssences,
                    I18n.format(SpiderQueenLoot.essence(type.queenVariant).getUnlocalizedName() + ".name"))
                    : summonHintText(hint, type);
            drawFittedLabel(detail, 461, page == Page.SKILLS ? 342 : 317, 225, INK);
        } else if (!isUnlocked(entry) && insideAction(mouseX, mouseY, SKILLS_X, SKILLS_WIDTH)) {
            drawFittedLabel(I18n.format("necrocraft.bestiary.skills_unavailable"), 461, 317, 225, INK);
        }
    }

    private void drawGuide(BestiaryPreview entry,int mouseX,int mouseY) {
        SpiderFieldGuide guide=entry.guide;
        if(page==Page.SKILLS && isUnlocked(entry)) {
            panel(349,100,225,174,GOLD,DARK);
            panel(355,105,66,62,GOLD,0xff26212a);
            guideImage(guide,"portrait",357,105,62,62);
            for(int i=0;i<guide.moves();i++) {
                int y=170+i*25;
                String key=guide.icon(i);
                boolean hover=inside(mouseX,mouseY,355,y,213,24);
                panel(355,y,213,24,hover?GOLD:BestiaryStyle.FRAME_MUTED,
                        hover?BestiaryStyle.SLOT_FOCUSED:BestiaryStyle.SLOT);
                guideImage(guide,key,358,y+2,20,20);
                fontRenderer.drawString(I18n.format(guide.key(key)),382,y+2,PAPER,false);
                drawFittedParagraph(I18n.format(guide.key(key+".description")),382,y+11,180,11,0xffe6cca4);
            }
            int hovered=inside(mouseX,mouseY,355,170,213,guide.moves()*25)?(mouseY-170)/25:-1;
            String heading=hovered<0?"necrocraft.bestiary.field.habitat":guide.key(guide.icon(hovered));
            String detail=hovered<0?guide.key("habitat"):heading+".description";
            drawFittedLabel(I18n.format(heading),496,113,139,0xffdfbc83);
            drawFittedParagraph(I18n.format(detail),430,124,134,39,PAPER);
        } else drawSoul(entry);
        if(entry.type!=null) {
            String hint=summonHint(entry,entry.type);
            boolean hover=insideAction(mouseX,mouseY,SUMMON_X,SUMMON_WIDTH);
            drawAction(I18n.format("necrocraft.bestiary.summon_cost",entry.type.manaCost),SUMMON_X,SUMMON_WIDTH,
                    "aim".equals(hint),hover);
            if(hover) drawFittedLabel(summonHintText(hint,entry.type),461,317,225,INK);
            else if(isUnlocked(entry) && page!=Page.SKILLS)
                drawFittedLabel(I18n.format(entry.type==ServantType.PARASITE_SPIDER ? "necrocraft.bestiary.field.parasite_spider.servant" : "necrocraft.bestiary.field.spider_servant"),461,317,225,INK);
        }
        drawAction(I18n.format(page==Page.SKILLS?"necrocraft.bestiary.model":"necrocraft.bestiary.field.moves"),
                SKILLS_X,SKILLS_WIDTH,isUnlocked(entry),insideAction(mouseX,mouseY,SKILLS_X,SKILLS_WIDTH));
        drawAction(I18n.format("necrocraft.bestiary.close"),CLOSE_X,CLOSE_WIDTH,true,insideAction(mouseX,mouseY,CLOSE_X,CLOSE_WIDTH));
        if(!isUnlocked(entry) && insideAction(mouseX,mouseY,SKILLS_X,SKILLS_WIDTH))
            drawFittedLabel(I18n.format("necrocraft.bestiary.field.unlock",entry.requiredKills),461,317,225,INK);
    }

    private void guideImage(SpiderFieldGuide guide,String key,int x,int y,int width,int height) {
        String path="portrait".equals(key)?"portraits/"+guide.id.getResourcePath():"moves/"+key;
        mc.getTextureManager().bindTexture(new ResourceLocation(NecroCraft.ID,"textures/gui/spider_guide/"+path+".png"));
        GlStateManager.color(1,1,1,1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ZERO);
        int size="portrait".equals(key)?128:24;
        drawScaledCustomSizeModalRect(x,y,0,0,size,size,width,height,size,size);
        GlStateManager.disableBlend();
    }

    private void drawAction(String label, int x, int width, boolean active, boolean hover) {
        int border = active ? (hover ? GREEN : GOLD) : 0xff9b8056;
        int fill = active ? (hover ? 0xff3b5326 : DARK) : 0xff564a39;
        panel(x, ACTION_Y, width, ACTION_HEIGHT, border, fill);
        float labelScale = Math.min(1, (float) (width - 8) / Math.max(1, fontRenderer.getStringWidth(label)));
        centered(label, x + width / 2, 296, labelScale, active ? PAPER : 0xffdbc59e, active);
    }

    private void drawSoul(BestiaryPreview entry) {

        panel(349, 100, 225, 130, GOLD, 0xff171714);
        drawGradientRect(MODEL_LEFT, MODEL_TOP, MODEL_RIGHT, MODEL_BOTTOM, 0xff28213a, 0xff18261b);
        drawGradientRect(380, 208, 543, 225, 0xff33482a, 0xff233320);
        drawRect(384, 214, 539, 215, 0xff92aa56);
        drawSoulModel(entry);

        panel(349, 237, 225, 37, GOLD, DARK);
        String state = isUnlocked(entry) ? "unlocked" : "locked";
        fontRenderer.drawString(I18n.format("necrocraft.bestiary." + state), 361, 245, PAPER, true);
        String count = count(entry);
        fontRenderer.drawString(count, 562 - fontRenderer.getStringWidth(count), 245, PAPER, true);
        drawRect(361, 258, 562, 267, 0xff1c1713);
        float fill = animatedProgress(entry, System.nanoTime());
        int fillWidth = Math.round(197 * fill);
        if (fillWidth > 0) {
            drawGradientRect(363, 260, 363 + fillWidth, 265, 0xffb0eb69, 0xff537c37);
        }
    }

    private void drawLeveling(BestiaryPreview entry) {
        boolean unlocked = isUnlocked(entry);
        boolean summonable = entry.type != null;
        SoulProgress soul = souls.getOrDefault(entry.id, SoulProgress.EMPTY);
        panel(349, 100, 225, 60, GOLD, DARK);
        drawGradientRect(353, 104, 426, 156, 0xff2a2336, 0xff181e1b);
        drawModel(entry, 390, 150, 47, -28, !unlocked);

        String status = unlocked ? levelingText("level", soul.level()) : I18n.format("necrocraft.bestiary.locked");
        String progress = unlocked ? levelingText("xp", experienceLabel(soul.experience())) : levelingText("kills", count(entry));
        drawFittedLabel(status, 498, 115, 131, PAPER);
        drawFittedLabel(progress, 498, 133, 131, 0xffdac29a);
        int goal = unlocked ? SoulProgress.experienceForNextLevel(soul.level()) : entry.requiredKills;
        int achieved = unlocked ? SoulProgress.experienceInLevel(soul.experience()) : kills(entry);
        int filled = goal == 0 ? 122 : Math.round(122 * Math.min(1.0F, (float) achieved / goal));
        drawRect(436, 144, 560, 151, 0xff231812);
        if (filled > 0) drawGradientRect(437, 145, 437 + filled, 150, 0xffb0eb69, 0xff537c37);

        if (!unlocked) {
            drawLevelingTip(164, levelingText("unlock_title"), levelingText("unlock", entry.requiredKills));
        } else {
            String tip = ServantType.COW.id.equals(entry.id) ? "hunt_cow" : "hunt";
            drawLevelingTip(164, levelingText("hunt_title"), levelingText(tip));
        }
        drawLevelingTip(201, levelingText("party_title"), levelingText(summonable ? "party" : "party_unavailable"));
        String points = !summonable ? levelingText("points_unavailable")
                : entry.showsSkills() ? levelingText("points", SoulProgress.requiredLevel(0), SoulProgress.requiredLevel(1),
                        SoulProgress.requiredLevel(2), SoulProgress.requiredLevel(3), SoulProgress.requiredLevel(4))
                : I18n.format("necrocraft.bestiary.skills_unavailable");
        drawLevelingTip(238, levelingText("points_title"), points);
    }

    private void drawLevelingTip(int top, String title, String body) {
        panel(349, top, 225, 35, 0xff705037, 0xff513b2c);
        fontRenderer.drawString(title, 358, top + 4, PAPER, false);
        drawFittedParagraph(body, 358, top + 14, 207, 19, 0xffe6cca4);
    }

    private static String levelingText(String key, Object... args) {
        return I18n.format("necrocraft.bestiary.leveling." + key, args);
    }

    private void drawSoulModel(BestiaryPreview entry) {
        long now = System.nanoTime();
        float elapsed = (now - selectedAt) / 1_000_000_000.0F;
        float yaw = (elapsed * 34 + 28) % 360;
        boolean unlocked = isUnlocked(entry);
        if (tamedQueen(entry)) BestiaryClient.completeReveal(entry.id);
        if (!unlocked || !BestiaryClient.hasPendingReveal(entry.id)) {
            drawModel(entry, 461, 215, 94, yaw, !unlocked);
            return;
        }
        if (!revealingSoul) {
            revealingSoul = true;
            revealStartedAt = now;
        }
        float progress = (float) (now - revealStartedAt) / REVEAL_DURATION_NS;
        if (progress >= 1) {
            BestiaryClient.completeReveal(entry.id);
            revealingSoul = false;
            drawModel(entry, 461, 215, 94, yaw, false);
            return;
        }
        float eased = progress * progress * (3 - 2 * progress);
        int split = MODEL_TOP + Math.round((MODEL_BOTTOM - MODEL_TOP) * eased);
        // The two passes occupy disjoint rows, so the silhouette cannot mask the colored render in depth.
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            if (split > MODEL_TOP) {
                clipModel(MODEL_TOP, split);
                drawModel(entry, 461, 215, 94, yaw, false);
            }
            if (split < MODEL_BOTTOM) {
                clipModel(split, MODEL_BOTTOM);
                drawModel(entry, 461, 215, 94, yaw, true);
            }
        } finally {
            GL11.glPopAttrib();
        }
        drawRect(MODEL_LEFT, Math.max(MODEL_TOP, split - 1), MODEL_RIGHT, Math.min(MODEL_BOTTOM, split + 1), 0x99a0d760);
    }

    private void clipModel(int firstRow, int lastRow) {
        int minX = Math.round((left + MODEL_LEFT * scale) * guiScale);
        int maxX = Math.round((left + MODEL_RIGHT * scale) * guiScale);
        int minY = mc.displayHeight - Math.round((top + lastRow * scale) * guiScale);
        int maxY = mc.displayHeight - Math.round((top + firstRow * scale) * guiScale);
        GL11.glScissor(minX, minY, maxX - minX, maxY - minY);
    }

    private void drawSkills(BestiaryPreview entry, int x, int y) {
        SoulProgress soul = souls.getOrDefault(entry.id, SoulProgress.EMPTY);
        panel(349, 100, 225, 174, GOLD, DARK);
        centered(I18n.format("necrocraft.bestiary.soul_level", soul.level(), experienceLabel(soul.experience())),
                461, 109, 1, PAPER, true);
        centered(I18n.format("necrocraft.bestiary.points", soul.freePoints()), 461, 121, 1, PAPER, true);
        int hovered = skillAt(x, y);
        int displayed = hovered < 0 ? selectedSkill : hovered;
        for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++) {
            int top = skillTop(skill);
            int requiredLevel = SoulProgress.requiredLevel(skill);
            boolean canRaise = soul.canRaise(skill);
            boolean hover = insideRank(x, y, skill);
            boolean highlighted = skill == selectedSkill;
            panel(SKILL_LEFT, top, SKILL_WIDTH, SKILL_ROW_HEIGHT,
                    highlighted ? GOLD : BestiaryStyle.FRAME_MUTED,
                    skill == hovered || highlighted ? BestiaryStyle.SLOT_FOCUSED : BestiaryStyle.SLOT);

            String key = skillKey(entry, skill);
            String title = I18n.hasKey(key) ? I18n.format(key) : I18n.format("necrocraft.bestiary.skill.slot", skill + 1);
            fontRenderer.drawString(title, 366, top + 2, PAPER, false);
            fontRenderer.drawString(I18n.format("necrocraft.bestiary.skill.required", requiredLevel),
                    366, top + 11, 0xffdac29a, false);
            String rank = I18n.format("necrocraft.bestiary.skill.rank", soul.rank(skill), SoulProgress.MAX_RANK);
            boolean eggRow = skill == GOLDEN_EGG_SLOT && ServantType.CHICKEN.id.equals(entry.id);
            int rankRight = eggRow ? GOLDEN_EGG_BUTTON_X - 5 : 534;
            fontRenderer.drawString(rank, rankRight - fontRenderer.getStringWidth(rank), top + 11, PAPER, false);
            if (eggRow) {
                boolean canEat = goldenEggReady && soul.rank(skill) > 0;
                boolean eggHover = insideGoldenEgg(x, y);
                int color = canEat ? (eggHover ? 0xff895624 : 0xff69421e) : DARK;
                panel(GOLDEN_EGG_BUTTON_X, top + 2, GOLDEN_EGG_BUTTON_WIDTH, RANK_BUTTON_HEIGHT,
                        canEat ? 0xffffc658 : 0xff876e50, color);
                centered(I18n.format(canEat ? "necrocraft.golden_egg.eat" : "necrocraft.golden_egg.empty"),
                        GOLDEN_EGG_BUTTON_X + GOLDEN_EGG_BUTTON_WIDTH / 2, top + 11, 1,
                        canEat ? PAPER : 0xffac967a, canEat);
            }

            panel(RANK_BUTTON_X, top + 2, RANK_BUTTON_WIDTH, RANK_BUTTON_HEIGHT,
                    canRaise ? GREEN : 0xff876e50, canRaise ? (hover ? 0xff527333 : 0xff3b5326) : DARK);
            centered("+", RANK_BUTTON_X + RANK_BUTTON_WIDTH / 2, top + 11, 1, canRaise ? PAPER : 0xffac967a, canRaise);
        }
        drawSkillDescription(entry, displayed);
    }

    private void drawSkillDescription(BestiaryPreview entry, int skill) {
        panel(SKILL_LEFT, SKILL_DESCRIPTION_TOP, SKILL_WIDTH, SKILL_DESCRIPTION_HEIGHT, GOLD, 0xff39291e);
        String key = skillKey(entry, skill) + ".description";
        String description = I18n.format(I18n.hasKey(key) ? key : "necrocraft.bestiary.skill.description_missing");
        drawFittedParagraph(description, SKILL_LEFT + 7, SKILL_DESCRIPTION_TOP + 3, SKILL_WIDTH - 14,
                SKILL_DESCRIPTION_HEIGHT - 6, PAPER);
    }

    private void drawFittedParagraph(String text, int x, int y, int width, int height, int color) {
        int lineHeight = fontRenderer.FONT_HEIGHT + 1;
        float textScale = 1.0F;
        List<String> lines = fontRenderer.listFormattedStringToWidth(text, width);
        while ((lines.size() * lineHeight - 1) * textScale > height) {
            textScale *= .95F;
            lines = fontRenderer.listFormattedStringToWidth(text, (int) (width / textScale));
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(textScale, textScale, 1);
            for (int line = 0; line < lines.size(); line++) {
                fontRenderer.drawString(lines.get(line), 0, line * lineHeight, color, false);
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static String skillKey(BestiaryPreview entry, int skill) {
        ResourceLocation skills = entry.type != null && entry.type.isQueen() ? QueenVariant.CRIMSON.soulId : entry.id;
        return "necrocraft.bestiary.skill." + skills.getResourcePath() + "." + (skill + 1);
    }

    private static int skillTop(int skill) { return SKILL_TOP + skill * SKILL_ROW_PITCH; }

    private static int skillAt(int x, int y) {
        for (int skill = 0; skill < SoulProgress.SKILL_COUNT; skill++) {
            if (inside(x, y, SKILL_LEFT, skillTop(skill), SKILL_WIDTH, SKILL_ROW_HEIGHT)) return skill;
        }
        return -1;
    }

    private void drawSkillBinding(BestiaryPreview entry, int x, int y) {
        ServantType type = entry.type;
        KeyBinding binding = BestiaryClient.skillBinding(type, selectedSkill);
        panel(BINDING_X, BINDING_Y, BINDING_WIDTH, BINDING_HEIGHT, GOLD, DARK);
        if (binding == null) {
            centered(bindingText(type == null ? "unavailable" : "automatic"),
                    BINDING_X + BINDING_WIDTH / 2, BINDING_Y + 10, 1, PAPER, false);
            return;
        }
        String problem = BestiaryKeyConflicts.problem(mc.gameSettings, binding, binding.getKeyCode(), binding.getKeyModifier());
        String current = bindingText(problem == null ? "current" : "current_conflict", bindingName(binding));
        int labelWidth = CHANGE_KEY_X - BINDING_X - 12;
        drawFittedLabel(current, BINDING_X + labelWidth / 2 + 4, BINDING_Y + 10, labelWidth,
                problem == null ? PAPER : 0xffffa794);
        drawBindingButton("change", CHANGE_KEY_X, BINDING_Y, CHANGE_KEY_WIDTH, x, y);
    }

    private void drawBindingEditor(BestiaryPreview entry, int x, int y) {
        panel(349, 100, 225, 174, GOLD, DARK);
        centered(bindingText("editor"), 461, 113, 1, PAPER, true);
        drawFittedLabel(I18n.format(skillKey(entry, selectedSkill)), 461, 130, 201, PAPER);
        drawFittedLabel(bindingText("current", bindingName(editedBinding)), 461, 149, 201, PAPER);
        drawCenteredLines(bindingText("prompt"), 165, PAPER);
        if (bindingProblem != null) drawCenteredLines(bindingProblem, 196, 0xffffa794);
        drawBindingButton("unbind", UNBIND_X, EDITOR_BUTTON_Y, EDITOR_BUTTON_WIDTH, x, y);
        drawBindingButton("cancel", CANCEL_BIND_X, EDITOR_BUTTON_Y, EDITOR_BUTTON_WIDTH, x, y);
    }

    private void drawBindingButton(String key, int left, int top, int width, int x, int y) {
        boolean hover = inside(x, y, left, top, width, BINDING_HEIGHT);
        panel(left, top, width, BINDING_HEIGHT, hover ? GREEN : GOLD, hover ? 0xff3b5326 : 0xff513b2c);
        drawFittedLabel(bindingText(key), left + width / 2, top + 10, width - 8, PAPER);
    }

    private void drawCenteredLines(String text, int top, int color) {
        List<String> lines = fontRenderer.listFormattedStringToWidth(text, 198);
        for (int line = 0; line < lines.size(); line++) {
            centered(lines.get(line), 461, top + line * (fontRenderer.FONT_HEIGHT + 1), 1, color, false);
        }
    }

    private void drawFittedLabel(String text, int x, int y, int width, int color) {
        float scale = Math.min(1, (float) width / Math.max(1, fontRenderer.getStringWidth(text)));
        centered(text, x, y, scale, color, false);
    }

    private static String bindingText(String key, Object... arguments) {
        return I18n.format("necrocraft.bestiary.binding." + key, arguments);
    }

    private String bindingName(KeyBinding binding) {
        if (binding.getKeyCode() != Keyboard.KEY_NONE) return binding.getDisplayName();
        String key = binding.getKeyDescription();
        if (key.equals("key.necrocraft.spider_climb")) return bindingText("mouse_mount");
        if (key.equals("key.necrocraft.pig_roll")) return bindingText("mouse_push");
        if (key.equals("key.necrocraft.golden_egg")) return bindingText("book");
        return bindingText("unassigned");
    }

    private void beginBinding(KeyBinding binding) {
        editedBinding = binding;
        bindingProblem = BestiaryKeyConflicts.problem(mc.gameSettings, binding, binding.getKeyCode(), binding.getKeyModifier());
        KeyBinding.unPressAllKeys();
    }

    private void finishBinding() {
        editedBinding = null;
        bindingProblem = null;
        KeyBinding.unPressAllKeys();
    }

    private void assignBinding(int keyCode, KeyModifier modifier) {
        bindingProblem = BestiaryKeyConflicts.problem(mc.gameSettings, editedBinding, keyCode, modifier);
        if (bindingProblem != null) {
            return;
        }
        editedBinding.setKeyModifierAndCode(modifier, keyCode);
        KeyBinding.resetKeyBindingArrayAndHash();
        mc.gameSettings.saveOptions();
        finishBinding();
    }

    private static String experienceLabel(int experience) {
        int level = SoulProgress.levelAt(experience);
        return level == SoulProgress.MAX_LEVEL ? I18n.format("necrocraft.bestiary.experience_max")
                : SoulProgress.experienceInLevel(experience) + "/" + SoulProgress.experienceForNextLevel(level);
    }

    private String summonHint(BestiaryPreview entry, ServantType type) {
        if (type == null) {
            return "later";
        }
        if (!isUnlocked(entry)) {
            return "locked";
        }
        if (type.isQueen()) {
            int chance = queenTameChance(type);
            if (chance != 0) return chance < 0 ? "locked" : "queen_untamed";
        }
        if (SoulProgress.levelAt(playerExperience) < type.requiredPlayerLevel) {
            return "low_level";
        }
        if (active + type.armySlots > Servants.ARMY_LIMIT) {
            return "army_full";
        }
        return mana >= type.manaCost ? "aim" : "low_mana";
    }

    private static String summonHintText(String hint, ServantType type) {
        String key = "necrocraft.bestiary.summon_hint." + hint;
        return type == null ? I18n.format(key) : I18n.format(key, type.requiredPlayerLevel);
    }

    private static boolean insideAction(int x, int y, int left, int width) {
        return inside(x, y, left, ACTION_Y, width, ACTION_HEIGHT);
    }

    private static boolean insideRank(int x, int y, int skill) {
        return inside(x, y, RANK_BUTTON_X, skillTop(skill) + 2,
                RANK_BUTTON_WIDTH, RANK_BUTTON_HEIGHT);
    }

    private static boolean insideGoldenEgg(int x, int y) {
        return inside(x, y, GOLDEN_EGG_BUTTON_X, skillTop(GOLDEN_EGG_SLOT) + 2,
                GOLDEN_EGG_BUTTON_WIDTH, RANK_BUTTON_HEIGHT);
    }

    private void drawModel(BestiaryPreview entry, int x, int y, int size, float yaw, boolean silhouette) {
        if (mc.world == null) {
            return;
        }
        EntityLivingBase model = models.computeIfAbsent(entry, key -> key.createModel(mc.world));
        if (model == null) return;
        float extent = Math.max(1.0F, Math.max(model.height, model.width) * 1.2F);
        float lift = 0;
        // Some vanilla renderers extend well beyond their entity's collision box.
        if (entry.type != null) {
            switch (entry.type) {
                case GHAST: extent = 7.8F; lift = 1.3F; break;
                case SQUID: extent = 2.4F; lift = 1.25F; break;
                case GUARDIAN: extent = 2.0F; break;
                case BAT: lift = .25F; break;
                case VEX: lift = .18F; break;
                default: break;
            }
        }
        float modelScale = size / extent;
        RenderManager renderer = mc.getRenderManager();
        float previousView = renderer.playerViewY;
        boolean previousShadow = renderer.isRenderShadow();
        float previousLightX = OpenGlHelper.lastBrightnessX;
        float previousLightY = OpenGlHelper.lastBrightnessY;

        // Preview lighting is independent of the world and the preceding book text.
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y - lift * modelScale, 70.0F);
            GlStateManager.scale(-modelScale, modelScale, modelScale * scale);
            GlStateManager.rotate(180, 0, 0, 1);
            GlStateManager.rotate(135, 0, 1, 0);
            RenderHelper.enableStandardItemLighting();
            GlStateManager.rotate(-135, 0, 1, 0);
            GlStateManager.rotate(10, 1, 0, 0);
            GlStateManager.rotate(yaw, 0, 1, 0);
            renderer.setPlayerViewY(180);
            renderer.setRenderShadow(false);
            if (silhouette) {
                GlStateManager.enableOutlineMode(0xff110f12);
            }
            renderer.renderEntity(model, 0, 0, 0, 0, 1, true);
        } finally {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            if (silhouette) {
                GlStateManager.disableOutlineMode();
            }
            renderer.setRenderShadow(previousShadow);
            renderer.setPlayerViewY(previousView);
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousLightX, previousLightY);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.disableDepth();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    private String name(BestiaryPreview entry) {
        return (entry.type != null && entry.type.isQueen()) || isUnlocked(entry) ? I18n.format(entry.nameKey()) : "???";
    }

    private int kills(BestiaryPreview entry) {
        return counts.getOrDefault(entry.id, 0);
    }

    private boolean isUnlocked(BestiaryPreview entry) {
        return tamedQueen(entry) || kills(entry) >= entry.requiredKills;
    }

    private boolean tamedQueen(BestiaryPreview entry) {
        return entry.type != null && entry.type.isQueen() && queenTameChance(entry.type) == 0;
    }

    private String count(BestiaryPreview entry) {
        return tamedQueen(entry) ? I18n.format("necrocraft.bestiary.queen_tamed") : kills(entry) + "/" + entry.requiredKills;
    }

    private float animatedProgress(BestiaryPreview entry, long now) {
        float target = tamedQueen(entry) ? 1F : (float) kills(entry) / entry.requiredKills;
        float t = Math.min((now - progressChangedAt) / 380_000_000.0F, 1);
        return progressFrom + (target - progressFrom) * t;
    }

    private void panel(int x, int y, int width, int height, int border, int body) {
        BestiaryStyle.panel(x, y, width, height, border, body);
    }

    private void centered(String text, int x, int y, float size, int color, boolean shadow) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(size, size, 1.0F);
        fontRenderer.drawString(text, -fontRenderer.getStringWidth(text) / 2.0F, -4, color, shadow);
        GlStateManager.popMatrix();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        int x = bookX(mouseX);
        int y = bookY(mouseY);
        if (editedBinding != null) {
            if (mouseButton == 0 && inside(x, y, CANCEL_BIND_X, EDITOR_BUTTON_Y, EDITOR_BUTTON_WIDTH, BINDING_HEIGHT)) {
                finishBinding();
            } else if (mouseButton == 0 && inside(x, y, UNBIND_X, EDITOR_BUTTON_Y, EDITOR_BUTTON_WIDTH, BINDING_HEIGHT)) {
                assignBinding(Keyboard.KEY_NONE, KeyModifier.NONE);
            } else {
                assignBinding(mouseButton - 100, KeyModifier.getActiveModifier());
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (page == Page.SUMMON_TREE) {
            if (!pageTurn.isTurning() && summonTree.click(x,y,mouseButton)) { page=Page.SOUL; playClick(); }
            return;
        }
        if (!pageTurn.isTurning() && page == Page.PLAYER_TREE && (mouseButton==0 || mouseButton==1)) {
            int id=ritualHit(x,y,mouseButton);
            if (id>=0) { ritualHeld=id; ritualMouse=mouseButton; playerTree.cancelPress(); return; }
            if (ritualFocus!=null) return;
        }
        if (mouseButton != 0 || pageTurn.isTurning()) {
            return;
        }
        if (page == Page.SUMMON_CARDS) {
            clickSummonCards(x, y);
            return;
        }
        if (page == Page.PLAYER_TREE) {
            playerTree.press(mc, x, y, playerUpgrades);
            return;
        }
        if (page == Page.STATUS || page == Page.BOSS_INFO || page == Page.SYSTEM) {
            if (inside(x, y, 76, 279, 106, 20)) {
                page = Page.SOUL;
                playClick();
            } else if (page == Page.SYSTEM) {
                clickSystem(x, y);
            } else if (page == Page.STATUS && inside(x, y, 349, 173, 225, 24)) {
                openPlayerTree();
            }
            return;
        }
        if (inside(x, y, 76, 49, 100, 16)) { page = Page.STATUS; return; }
        if (inside(x, y, 182, 49, 122, 16)) { openPlayerTree(); return; }
        if (inside(x, y, 349, 49, 110, 16)) { page = Page.BOSS_INFO; return; }
        if (inside(x, y, 464, 49, 110, 16)) { openSystem(); return; }
        if (inside(x, y, LIST_X, CHOOSER_ENTRY_Y, LIST_WIDTH, CHOOSER_ENTRY_HEIGHT)) {
            summonTree.open();
            page=Page.SUMMON_TREE;
            playClick();
            return;
        }
        for (int i = 0; i < TAB_KEYS.length; i++) {
            if (inside(x, y, LIST_X + i * TAB_PITCH, 69, TAB_WIDTH, 25)) {
                if (tab != i) {
                    pageTurn.begin(i > tab);
                    tab = i;
                    firstRow = 0;
                    select(0);
                }
                return;
            }
        }
        int count = entries().size();
        if (count > VISIBLE_ROWS && inside(x, y, LIST_SCROLL_X, LIST_TOP, LIST_SCROLL_WIDTH, LIST_HEIGHT)) {
            int thumb = listThumbHeight(count);
            int offset = y - listThumbTop(count, thumb);
            listDragOffset = offset >= 0 && offset < thumb ? offset : thumb / 2;
            if (offset != listDragOffset) dragList(y, count, thumb);
            return;
        }
        for (int row = 0; row < VISIBLE_ROWS && firstRow + row < count; row++) {
            if (inside(x, y, LIST_X, LIST_TOP + row * ROW_HEIGHT, LIST_WIDTH, ROW_HEIGHT - 5)) {
                if (selected != firstRow + row) {
                    select(firstRow + row);
                }
                return;
            }
        }
        BestiaryPreview entry = entries().get(selected);
        ServantType type = entry.type;
        if(entry.guide!=null) {
            if(insideAction(x,y,CLOSE_X,CLOSE_WIDTH)) close();
            else if(type!=null && insideAction(x,y,SUMMON_X,SUMMON_WIDTH) && "aim".equals(summonHint(entry,type))) {
                BestiaryProgressNetwork.requestSummon(type);
                close();
            }
            else if(isUnlocked(entry) && insideAction(x,y,SKILLS_X,SKILLS_WIDTH)) {
                page=page==Page.SKILLS?Page.SOUL:Page.SKILLS;
                revealingSoul=false;
            }
            return;
        }
        if (page == Page.SKILLS && inside(x, y, CHANGE_KEY_X, BINDING_Y, CHANGE_KEY_WIDTH, BINDING_HEIGHT)) {
            KeyBinding binding = BestiaryClient.skillBinding(type, selectedSkill);
            if (binding != null) beginBinding(binding);
        } else if (insideAction(x, y, SUMMON_X, SUMMON_WIDTH) && "queen_untamed".equals(summonHint(entry, type))) {
            BestiaryProgressNetwork.requestQueenTaming(type.queenVariant);
        } else if (insideAction(x, y, SUMMON_X, SUMMON_WIDTH) && "aim".equals(summonHint(entry, type))) {
            BestiaryProgressNetwork.requestSummon(type);
            close();
        } else if (insideAction(x, y, CLOSE_X, CLOSE_WIDTH)) {
            close();
        } else if (insideAction(x, y, SKILLS_X, SKILLS_WIDTH) && isUnlocked(entry)) {
            if(page!=Page.SKILLS && entry.type!=null) {
                mc.displayGuiScreen(new PetTreeScreen(this,entry.type,entry,null));
                return;
            }
            page = page == Page.SKILLS ? Page.SOUL : Page.SKILLS;
            revealingSoul = false;
        } else if (insideAction(x, y, LEVELING_X, LEVELING_WIDTH)) {
            page = page == Page.LEVELING ? Page.SOUL : Page.LEVELING;
            revealingSoul = false;
        } else if (page == Page.SKILLS) {
            SoulProgress soul = souls.getOrDefault(entry.id, SoulProgress.EMPTY);
            int skill = skillAt(x, y);
            if (skill < 0) return;
            selectedSkill = skill;
            if (ServantType.CHICKEN.id.equals(entry.id) && goldenEggReady && soul.rank(GOLDEN_EGG_SLOT) > 0
                    && skill == GOLDEN_EGG_SLOT && insideGoldenEgg(x, y)) {
                goldenEggReady = false;
                BestiaryProgressNetwork.requestEatGoldenEgg();
                return;
            }
            if (insideRank(x, y, skill) && soul.canRaise(skill)) {
                BestiaryProgressNetwork.requestRank(entry.id, skill);
            }
        }
    }

    void openLegacyPetSkills(int slot) { page=Page.SKILLS;selectedSkill=slot;editedBinding=null;revealingSoul=false; }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int mouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, mouseButton, timeSinceLastClick);
        if (mouseButton == 0 && listDragOffset >= 0) {
            int count = entries().size();
            dragList(bookY(mouseY), count, listThumbHeight(count));
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        super.mouseReleased(mouseX, mouseY, mouseButton);
        if (ritualHeld >= 0 && mouseButton==ritualMouse) {
            int id=ritualHeld;
            ritualHeld=-1;
            if (page==Page.PLAYER_TREE && !pageTurn.isTurning() && editedBinding==null
                    && ritualHit(bookX(mouseX),bookY(mouseY),mouseButton)==id) {
                if (id==TRIAL_ACTION) {
                    boolean offer = knifeStage(studio.osx2.necrocraft.PersonalTrials.AIM_DONE);
                    if (offer && !knifeConfirm) knifeConfirm = true;
                    else { knifeConfirm = false; BestiaryProgressNetwork.requestKnifeTrial(offer); }
                }
                else if (id==RITUAL_PREVIEW) { knifeConfirm=false; ritualPreviewAt=ritualPreviewAt==0 ? System.nanoTime() : 0; }
                else if (id==RITUAL_TAB) { ritualFocus=PersonalSkill.CIRCLE; ritualPreviewAt=0; }
                else if (id==RITUAL_BACK) { ritualFocus=null; ritualPreviewAt=0; knifeConfirm=false; }
                else if (id<RITUAL_SLOTS) {
                    ritualFocus=PersonalSkill.byId(id);
                    knifeConfirm=false;
                    if (ritualPreviewAt!=0) ritualPreviewAt=System.nanoTime();
                }
                else if (mouseButton==1) BestiaryProgressNetwork.clearSkillSlot(id-RITUAL_SLOTS);
                else BestiaryProgressNetwork.requestSkillSlot(ritualFocus,id-RITUAL_SLOTS);
                playClick();
            }
            return;
        }
        if (mouseButton != 0) return;
        listDragOffset = -1;
        if (page != Page.PLAYER_TREE || ritualFocus != null || pageTurn.isTurning() || editedBinding != null) {
            playerTree.cancelPress();
            return;
        }
        PlayerSkillTree.Control control = playerTree.release(mc, bookX(mouseX), bookY(mouseY), playerUpgrades);
        if (control == null) return;
        if (control == PlayerSkillTree.Control.BACK && !playerTree.back()) page = Page.SOUL;
        float pitch = control == PlayerSkillTree.Control.CONFIRM ? 1.15F
                : control == PlayerSkillTree.Control.BACK || control == PlayerSkillTree.Control.CANCEL ? .88F : 1.04F;
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (pageTurn.isTurning()) return;
        if (editedBinding != null) return;
        int wheel = Mouse.getEventDWheel();
        if (wheel!=0 && page==Page.SUMMON_TREE) { summonTree.scroll(-Integer.signum(wheel)); return; }
        if (wheel != 0 && page == Page.SUMMON_CARDS) {
            changeSummonCardPage(-Integer.signum(wheel), cardPageCount(summonCards().size()));
            return;
        }
        if (wheel == 0 || listDragOffset >= 0
                || (page != Page.SOUL && page != Page.SKILLS && page != Page.LEVELING)) return;
        int x = bookX(Mouse.getEventX() * width / mc.displayWidth);
        int y = bookY(height - Mouse.getEventY() * height / mc.displayHeight - 1);
        if (inside(x, y, LIST_X, LIST_TOP, LIST_SCROLL_X + LIST_SCROLL_WIDTH - LIST_X, LIST_HEIGHT)) {
            int last = Math.max(0, entries().size() - VISIBLE_ROWS);
            firstRow = Math.max(0, Math.min(last, firstRow - Integer.signum(wheel)));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editedBinding != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                finishBinding();
            } else if (!KeyModifier.isKeyCodeModifier(keyCode)) {
                if (keyCode != Keyboard.KEY_NONE) assignBinding(keyCode, KeyModifier.getActiveModifier());
                else if (typedChar > 0) assignBinding(typedChar + 256, KeyModifier.getActiveModifier());
            }
        } else if (page == Page.SUMMON_TREE && keyCode == Keyboard.KEY_ESCAPE) {
            page=Page.SOUL;
        } else if (page == Page.SUMMON_CARDS && keyCode == Keyboard.KEY_ESCAPE) {
            leaveSummonCards();
        } else if ((page == Page.STATUS || page == Page.PLAYER_TREE || page == Page.BOSS_INFO || page == Page.SYSTEM)
                && keyCode == Keyboard.KEY_ESCAPE) {
            ritualHeld=-1;
            if (page == Page.PLAYER_TREE && ritualPreviewAt != 0) ritualPreviewAt = 0;
            else if (page == Page.PLAYER_TREE && ritualFocus != null) ritualFocus = null;
            else if (page != Page.PLAYER_TREE || !playerTree.back()) page = Page.SOUL;
        } else if (BestiaryClient.isBestiaryKey(keyCode)) {
            close();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    private void close() {
        mc.displayGuiScreen(null);
        mc.setIngameFocus();
    }

    @Override
    public void onGuiClosed() {
        playerTree.cancelPress();
        pageTurn.release();
        super.onGuiClosed();
    }

    private void select(int index) {
        selected = index;
        if (page != Page.LEVELING) page = Page.SOUL;
        selectedSkill = 0;
        revealingSoul = false;
        selectedAt = progressChangedAt = System.nanoTime();
        progressFrom = 0;
        playClick();
    }

    private void playClick() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    private List<BestiaryPreview> entries() {
        return TABS.get(tab);
    }

    private int bookX(int mouseX) {
        return (int) Math.floor((mouseX - left) / scale);
    }

    private int bookY(int mouseY) {
        return (int) Math.floor((mouseY - top) / scale);
    }

    private static boolean inside(int x, int y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
}
