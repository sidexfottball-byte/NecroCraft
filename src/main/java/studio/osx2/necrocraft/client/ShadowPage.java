package studio.osx2.necrocraft.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import studio.osx2.necrocraft.ServantType;
import studio.osx2.necrocraft.ShadowArmy;
import studio.osx2.necrocraft.SoulProgress;
import studio.osx2.necrocraft.SummonLayout;

/** What the "Shadows" section of the System window shows: the army, its order and the dark portraits. */
final class ShadowPage {
    static final int COLUMNS = 4, ROWS = 2, PER_PAGE = COLUMNS * ROWS;
    static final int CARD_W = 74, CARD_H = 88;
    static final int[] GRADE_COLORS = {0xff9fb4d8, 0xff7fd2ff, 0xffb79cff, 0xffe28aff, 0xffffd36a};

    private final Map<ServantType, EntityLivingBase> bodies = new EnumMap<>(ServantType.class);
    private final List<ServantType> army = new ArrayList<>();
    int page;

    static String name(ServantType type) { return SummonWheel.name(type); }

    static SoulProgress soul(ServantType type) { return BestiaryClient.petSoul(type.id); }

    /** The place in the squad (summon wheel), or -1. */
    static int squadSlot(ServantType type) {
        for (int slot = 0; slot < SummonLayout.SLOTS; slot++) if (SummonWheel.at(slot) == type) return slot;
        return -1;
    }

    static int squadSize() {
        int size = 0;
        for (int slot = 0; slot < SummonLayout.SLOTS; slot++) if (SummonWheel.at(slot) != null) size++;
        return size;
    }

    /** Squad first, then the strongest souls. */
    List<ServantType> refresh() {
        army.clear();
        for (ServantType type : ServantType.values()) if (SummonWheel.known(type)) army.add(type);
        army.sort(Comparator.<ServantType>comparingInt(type -> squadSlot(type) < 0 ? SummonLayout.SLOTS : squadSlot(type))
                .thenComparingInt(type -> type.isNamed() ? 0 : 1)
                .thenComparingInt(type -> -soul(type).experience()));
        page = Math.max(0, Math.min(page, pages() - 1));
        return army;
    }

    int pages() { return Math.max(1, (army.size() + PER_PAGE - 1) / PER_PAGE); }

    /** The creature standing in the card's frame, drawn as a violet silhouette that lights up under the pointer. */
    void portrait(Minecraft mc, ServantType type, int x, int bottom, float light, float lookX, float lookY) {
        EntityLivingBase body = bodies.computeIfAbsent(type, t -> t.create(mc.world));
        float size = Math.min(34F / Math.max(.4F, body.height), 46F / Math.max(.4F, body.width * 1.4F));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, bottom, 0);
        float grow = size * (1 + light * .12F);
        GlStateManager.scale(grow / 20F, grow / 20F, grow / 20F);
        GlStateManager.color(.42F + light * .5F, .3F + light * .55F, .75F + light * .25F, 1);
        GuiInventory.drawEntityOnScreen(0, 0, 20, lookX, lookY, body);
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
    }

    static String gradeName(int grade) { return I18n.format("necrocraft.shadow.grade." + grade); }
}
