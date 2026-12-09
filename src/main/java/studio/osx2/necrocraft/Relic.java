package studio.osx2.necrocraft;

import java.util.Locale;
import net.minecraft.item.Item;

/** The five weapons drawn in Blockbench: what each does, the hunter rank it asks for and its price in the shop. */
public enum Relic {
    // id, attack damage, rank, price, cooldown s, drawn from this second of its Blockbench movement, until, size
    FANG("fang_sword", 9, 0, 600, 10, .8F, 3.1F, 2.2F),
    FROST("frost_sword", 8, 0, 600, 14, .8F, 3.2F, 2F),
    SHADOW("shadow_sword", 10, 1, 1200, 9, 1.72F, 2.9F, 2F),
    STORM("storm_sword", 11, 2, 2000, 16, 1.74F, 2.3F, 1.5F),
    SCYTHE("reaper_scythe", 13, 2, 2500, 14, .65F, 2.8F, 2F);

    public final String id;
    public final int damage, rank, price, cooldown;
    public final float from, until, size;
    /** Filled in when the items are registered. */
    Item item;

    Relic(String id, int damage, int rank, int price, int cooldown, float from, float until, float size) {
        this.id = id;
        this.damage = damage;
        this.rank = rank;
        this.price = price;
        this.cooldown = cooldown;
        this.from = from;
        this.until = until;
        this.size = size;
    }

    public Item item() { return item; }

    String key() { return "item.necrocraft." + id.toLowerCase(Locale.ROOT); }
}
