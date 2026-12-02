package studio.osx2.necrocraft;

import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;

public enum SpiderFieldGuide {
    INCUBATOR("incubator","egg","charge","fang"),
    PARASITE("parasite_spider","jump","fang","latch"),
    ACID("acid_spider","jet","flank","burst"),
    CRYSTAL("crystal_spider","shards","spikes","armor","fang"),
    SCORPION("scorpion_spider","sting","sweep","grip","throw"),
    SHIELDBEARER("shieldbearer_spider","armor","fang","charge"),
    HOOK("hook_spider","jet","grip","fang"),
    DRILL("drill_spider","flank","burst","sweep"),
    HAMMER("hammer_spider","spikes","burst","latch"),
    BOULDER("boulder_spider","armor","charge","spikes");

    public final ResourceLocation id;
    private final String[] icons;

    SpiderFieldGuide(String id,String... icons) {
        this.id=new ResourceLocation(NecroCraft.ID,id);
        this.icons=icons;
    }

    @Nullable public static SpiderFieldGuide of(@Nullable ResourceLocation id) {
        for(SpiderFieldGuide profile:values()) if(profile.id.equals(id)) return profile;
        return null;
    }

    public int moves() {return icons.length;}
    public String icon(int index) {return icons[index];}
    public String key(String suffix) {return "necrocraft.bestiary.field."+id.getResourcePath()+"."+suffix;}
}
