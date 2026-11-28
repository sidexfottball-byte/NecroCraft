package studio.osx2.necrocraft;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public enum QueenVariant {
    CRIMSON("crimson", "spider_queen", 0xE43545),
    PLAGUE("plague", "plague_queen", 0xB1E42D),
    VOID("void", "void_queen", 0xA955F0),
    ABYSS("abyss", "abyss_queen", 0xEBEFFF);

    private static final QueenVariant[] VARIANTS = values();
    private static final List<String> IDS = commandIds();

    public final String id;
    public final ResourceLocation soulId;
    public final int color;
    private final String nameKey;

    QueenVariant(String id, String path, int color) {
        this.id = id;
        this.soulId = new ResourceLocation(NecroCraft.ID, path);
        this.color = color;
        this.nameKey = "entity.necrocraft." + path + ".name";
    }

    public String nameKey() { return nameKey; }

    static List<String> ids() { return IDS; }

    private static List<String> commandIds() {
        List<String> ids = new ArrayList<>(VARIANTS.length);
        for (QueenVariant variant : VARIANTS) ids.add(variant.id);
        return Collections.unmodifiableList(ids);
    }

    @Nullable
    public static QueenVariant byId(String id) {
        for (QueenVariant variant : VARIANTS) if (variant.id.equals(id)) return variant;
        return null;
    }

    @Nullable
    public static QueenVariant fromSoul(@Nullable ResourceLocation soul) {
        for (QueenVariant variant : VARIANTS) if (variant.soulId.equals(soul)) return variant;
        return null;
    }

    public static QueenVariant fromOrdinal(int index) {
        return index >= 0 && index < VARIANTS.length ? VARIANTS[index] : CRIMSON;
    }
}
