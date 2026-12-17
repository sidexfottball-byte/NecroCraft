package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

/** A voluntary personal conversation. Never starts a search, changes world gen or transmits a position. */
final class TavernRumors {
    static final int RANGE=4608;
    static final long NEWS_TICKS=3*24000L, QUIET_TICKS=6000L, REPLY_DELAY=40L;
    private static final long GUIDE_DELAY=24000L;
    private static final String SAVE="TempleRumor", KEY="necrocraft.tavern.temple_rumor.";
    private static final ResourceLocation ALTAR=new ResourceLocation(NecroCraft.ID,"rune_trial_altar");
    private static final String[] DIRECTION={"n","ne","e","se","s","sw","w","nw"};
    private static final String[] TERRAIN={"wild","snow","hill","sand","forest","plain","savanna"};

    private TavernRumors(){}

    private static boolean nearby(EntityPlayerMP player,EntityMercenary host) {
        return player.dimension==0&&player.world==host.world&&player.isEntityAlive()&&!player.isSpectator()
                &&host.isEntityAlive()&&player.getDistanceSq(host)<=36;
    }

    static void guide(EntityPlayerMP player,EntityMercenary host) {
        if(!nearby(player,host)||TavernRaid.underRaid(host.world,host))return;
        BestiaryProgress progress=BestiaryProgress.get(player);
        if(progress==null)return;
        NBTTagCompound note=progress.system.getCompoundTag(SAVE);
        long now=player.world.getTotalWorldTime();
        if(recent(note,"GuideAt",now,GUIDE_DELAY))return;
        note.setLong("GuideAt",now);progress.system.setTag(SAVE,note);
        say(player,host,words("guide"));
    }

    static void ask(EntityPlayerMP player,EntityMercenary host) {
        if(!nearby(player,host))return;
        BestiaryProgress progress=BestiaryProgress.get(player);
        if(progress==null)return;
        WorldServer world=player.getServerWorld();
        NBTTagCompound note=progress.system.getCompoundTag(SAVE);
        long now=world.getTotalWorldTime();
        if(recent(note,"ReplyAt",now,REPLY_DELAY))return;
        note.setLong("ReplyAt",now);progress.system.setTag(SAVE,note);
        if(TavernRaid.underRaid(world,host)){
            say(player,host,words("raid"));
            return;
        }
        NBTTagCompound data=host.getEntityData();
        BlockPos from=data.hasKey("TavernHome",4)?BlockPos.fromLong(data.getLong("TavernHome")):host.getPosition();
        RuneTempleIndex index=RuneTempleIndex.get(world);
        if(recent(note,"Published",now,note.hasKey("Target",4)?NEWS_TICKS:QUIET_TICKS)){
            if(!note.hasKey("Target",4)){
                say(player,host,words("quiet"));
                return;
            }
            if(note.getLong("From")!=from.toLong()){
                say(player,host,words("elsewhere"));
                return;
            }
            BlockPos origin=BlockPos.fromLong(note.getLong("Target"));
            RuneTempleIndex.Site site=index.find(origin);
            if(site==null||!site.origin.equals(origin)||site.meta!=note.getInteger("Meta")||!available(world,site)){
                say(player,host,words("stale"));
                return;
            }
            if((knownRunes(player,progress)&(1<<site.meta))!=0){
                say(player,host,words("known"));
                return;
            }
            say(player,host,clue(from,site,note.getInteger("Terrain")));
            return;
        }

        final int known=knownRunes(player,progress);
        RuneTempleIndex.Site target=index.nearestLarge(from,RANGE,site->
                (known&(1<<site.meta))==0&&available(world,site));
        note.setLong("Published",now);
        if(target==null){
            note.removeTag("Target");note.removeTag("From");note.removeTag("Meta");note.removeTag("Terrain");
            say(player,host,words("quiet"));
            return;
        }
        int terrain=terrain(world,target.at(target.plan().entry).south(8));
        note.setLong("Target",target.origin.toLong());
        note.setLong("From",from.toLong());
        note.setInteger("Meta",target.meta);
        note.setInteger("Terrain",terrain);
        say(player,host,clue(from,target,terrain));
    }

    private static boolean recent(NBTTagCompound note,String key,long now,long window) {
        if(!note.hasKey(key,4))return false;
        long time=note.getLong(key);
        return time>=0&&now>=time&&now-time<window;
    }

    private static int knownRunes(EntityPlayerMP player,BestiaryProgress progress) {
        int known=RuneSites.earnedMask(progress);
        for(int kind:RuneItem.worn(progress))if(kind>=0)known|=1<<kind;
        // Other sources (e.g. tavern jobs) can give a rune without marking a temple discovery.
        for(ItemStack stack:player.inventory.mainInventory){
            int kind=RuneItem.kind(stack);
            if(kind>=0)known|=1<<kind;
        }
        int offhand=RuneItem.kind(player.getHeldItemOffhand());
        if(offhand>=0)known|=1<<offhand;
        return known;
    }

    private static boolean available(WorldServer world,RuneTempleIndex.Site site) {
        if(site.layout!=2||!RuneItem.active(site.meta))return false;
        RuneTempleArchitecture.Plan plan=site.plan();
        if(!world.getWorldBorder().contains(site.at(plan.entry)))return false;
        BlockPos altar=site.at(plan.altar);
        // A finished, saved site is sufficient when unloaded. If already loaded, do not knowingly advertise a removed altar.
        Chunk loaded=world.getChunkProvider().getLoadedChunk(altar.getX()>>4,altar.getZ()>>4);
        return loaded==null||ALTAR.equals(loaded.getBlockState(altar).getBlock().getRegistryName());
    }

    private static int terrain(WorldServer world,BlockPos pos) {
        // Sample climate without obtaining terrain/chunks. Never claim a terrain obstacle "between" the two points.
        Biome b=world.getBiomeProvider().getBiome(pos,Biomes.PLAINS);
        if(BiomeDictionary.hasType(b,Type.SNOWY))return 1;
        if(BiomeDictionary.hasType(b,Type.MOUNTAIN)||BiomeDictionary.hasType(b,Type.HILLS))return 2;
        if(BiomeDictionary.hasType(b,Type.SANDY)||BiomeDictionary.hasType(b,Type.MESA))return 3;
        if(BiomeDictionary.hasType(b,Type.FOREST)||BiomeDictionary.hasType(b,Type.JUNGLE))return 4;
        if(BiomeDictionary.hasType(b,Type.PLAINS))return 5;
        if(BiomeDictionary.hasType(b,Type.SAVANNA))return 6;
        return 0;
    }

    static String direction(long dx,long dz) {
        if(dx==0&&dz==0)return "here";
        int step=(int)Math.round(Math.atan2(dx,-dz)/(Math.PI/4));
        return DIRECTION[Math.floorMod(step,DIRECTION.length)];
    }

    static int rangeBand(long dx,long dz) {
        long sq=dx*dx+dz*dz;
        if(sq<250L*250)return 0;
        if(sq<750L*750)return 1;
        if(sq<1500L*1500)return 2;
        if(sq<2500L*2500)return 3;
        if(sq<3500L*3500)return 4;
        return 5;
    }

    private static ITextComponent clue(BlockPos from,RuneTempleIndex.Site target,int terrain) {
        BlockPos door=target.at(target.plan().entry);
        long dx=(long)door.getX()-from.getX(),dz=(long)door.getZ()-from.getZ();
        String area=TERRAIN[Math.max(0,Math.min(TERRAIN.length-1,terrain))];
        ITextComponent landmark=words("landmark."+RuneItem.KINDS[target.meta]);
        ITextComponent bearing=words("direction."+direction(dx,dz));
        ITextComponent distance=words("range."+rangeBand(dx,dz));
        if("wild".equals(area))return words("line",bearing,distance,landmark);
        return words("line_terrain",bearing,distance,words("terrain."+area),landmark);
    }

    private static TextComponentTranslation words(String key,Object... args) {
        return new TextComponentTranslation(KEY+key,args);
    }

    private static void say(EntityPlayerMP player,EntityMercenary host,ITextComponent text) {
        ITextComponent lead=new TextComponentString("<"+host.getCustomNameTag()+"> ");
        lead.getStyle().setColor(TextFormatting.GOLD);
        text.getStyle().setColor(TextFormatting.WHITE);
        player.sendMessage(lead.appendSibling(text)); // private vanilla chat; arguments are only fixed translation keys.
    }
}
