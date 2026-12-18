package studio.osx2.necrocraft;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Now and then robbers fall on a Copper Mug: they break the furniture and go for the host. If the player drives them off
 * and the host lives, the host thanks them with a rune or a piece of rare armour, and the hall is put right again.
 * A tavern that was lost is rebuilt a while later. Only taverns built by this version can be raided.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class TavernRaid extends WorldSavedData {
    private static final String KEY = "NecrocraftTavernRaid";
    private static final int IDLE = 0, RAID = 1, REPAIR = 2;
    private static final String[] SETS = {"bloodknight", "worm", "shadow"};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private final NBTTagList taverns = new NBTTagList();

    public TavernRaid(String key) { super(key); }

    @Override public void readFromNBT(NBTTagCompound n) {
        NBTTagList list = n.getTagList("Taverns", 10);
        for (int i = 0; i < list.tagCount(); i++) taverns.appendTag(list.get(i));
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound n) {
        n.setTag("Taverns", taverns);
        return n;
    }

    private static TavernRaid get(WorldServer w) {
        TavernRaid d = (TavernRaid) w.getPerWorldStorage().getOrLoadData(TavernRaid.class, KEY);
        if (d == null) { d = new TavernRaid(KEY); w.getPerWorldStorage().setData(KEY, d); }
        return d;
    }

    static UUID resident(WorldServer w, String key, int i) {
        return UUID.nameUUIDFromBytes((w.getSeed() + ":" + key + ":inn:" + i).getBytes(StandardCharsets.UTF_8));
    }

    /** Puts a tavern on the list of those that can be raided. Safe to call again. */
    static void register(WorldServer w, BlockPos origin, String key) {
        TavernRaid d = get(w);
        for (int i = 0; i < d.taverns.tagCount(); i++) if (d.taverns.getCompoundTagAt(i).getString("Key").equals(key)) return;
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Key", key);
        t.setInteger("X", origin.getX());
        t.setInteger("Y", origin.getY());
        t.setInteger("Z", origin.getZ());
        t.setInteger("State", IDLE);
        t.setBoolean("SafeHearth", true);
        t.setLong("Next", w.getTotalWorldTime() + 36000 + w.rand.nextInt(36000));
        d.taverns.appendTag(t);
        d.markDirty();
    }

    /** For the test command: the nearest quiet tavern is raided at the next tick. */
    static boolean force(WorldServer w, BlockPos from) {
        TavernRaid d = get(w);
        for (int i = 0; i < d.taverns.tagCount(); i++) {
            NBTTagCompound t = d.taverns.getCompoundTagAt(i);
            if (t.getInteger("State") != IDLE || from.distanceSq(t.getInteger("X"), t.getInteger("Y"), t.getInteger("Z")) > 120 * 120) continue;
            t.setLong("Next", 0);
            d.markDirty();
            return true;
        }
        return false;
    }

    /** Whether the point lies inside the hall or the arena of a tavern built by this version (the floor lamps are gone). */
    static boolean insideAny(WorldServer w, double x, double y, double z) {
        TavernRaid d = get(w);
        for (int i = 0; i < d.taverns.tagCount(); i++) {
            NBTTagCompound t = d.taverns.getCompoundTagAt(i);
            double dx = x - t.getInteger("X"), dy = y - t.getInteger("Y"), dz = z - t.getInteger("Z");
            if (Math.abs(dx) <= 21 && dz >= -11 && dz <= 13 && dy >= -10 && dy <= 14) return true;
        }
        return false;
    }

    /** No hostile mob spawns on its own inside a tavern: the hall is lit from above, not from the floor. */
    @SubscribeEvent
    public static void noSpawnInside(net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn e) {
        if (e.isSpawner() || !(e.getWorld() instanceof WorldServer) || !(e.getEntityLiving() instanceof net.minecraft.entity.monster.IMob)) return;
        if (insideAny((WorldServer) e.getWorld(), e.getX(), e.getY(), e.getZ())) e.setResult(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
    }

    /** Whether this host's tavern is being raided right now. */
    static boolean underRaid(World w, Entity host) { return host.getEntityData().getBoolean("TavernUnderRaid"); }

    /** The host takes a quarter of the blows during a raid, so that there is time to come to his aid. */
    @SubscribeEvent
    public static void host(LivingHurtEvent e) {
        if (e.getEntityLiving().getEntityData().getBoolean("TavernUnderRaid")) e.setAmount(e.getAmount() * .25F);
    }

    /** Called once a second for the overworld. */
    static void tick(WorldServer w) {
        TavernRaid d = get(w);
        if (d.taverns.hasNoTags()) return;
        long now = w.getTotalWorldTime();
        for (int i = 0; i < d.taverns.tagCount(); i++) {
            NBTTagCompound t = d.taverns.getCompoundTagAt(i);
            BlockPos o = new BlockPos(t.getInteger("X"), t.getInteger("Y"), t.getInteger("Z"));
            if (!t.getBoolean("SafeHearth") && migrateHearth(w,o)) {
                t.setBoolean("SafeHearth",true);
                d.markDirty();
            }
            int state = t.getInteger("State");
            if (state == IDLE) {
                if (TavernFestival.on(w)) feast(w, t, o);
                if (now >= t.getLong("Next") && !TavernFestival.on(w) && w.getDifficulty() != EnumDifficulty.PEACEFUL && near(w, o, 44) && w.isBlockLoaded(o)) start(w, t, o, now);
            } else if (state == RAID) {
                raid(w, t, o, now);
            } else if (state == REPAIR && now >= t.getLong("RepairAt") && NaturalTavern.allLoaded(w, o.getX(), o.getZ())) {
                repair(w, t, o, now);
            }
            if (t.getInteger("State") != state) d.markDirty();
        }
    }

    /** Replaces only recognizable components of the recorded original fireplace, not players' fires or builds. */
    private static boolean migrateHearth(WorldServer w, BlockPos origin) {
        BlockPos first=origin.add(6,2,8), last=origin.add(9,2,10);
        if (!w.isAreaLoaded(first,last)) return false;
        int original=0;
        for(int i=0;i<4;i++){
            BlockPos p=first.east(i);
            if(w.getBlockState(p.south().down()).getBlock()==net.minecraft.init.Blocks.NETHERRACK
                    && orange(w.getBlockState(p.up()))) original++;
        }
        if(original<3) return true;
        for(int i=0;i<4;i++){
            BlockPos p=first.east(i);
            if(w.getBlockState(p.south().down()).getBlock()!=net.minecraft.init.Blocks.NETHERRACK) continue;
            IBlockState fire=w.getBlockState(p.south());
            if(fire.getBlock()==net.minecraft.init.Blocks.FIRE) w.setBlockState(p.south(),net.minecraft.init.Blocks.NETHER_BRICK.getDefaultState(),3);
            if(!orange(w.getBlockState(p)) || !orange(w.getBlockState(p.up()))) continue;
            w.setBlockState(p,TavernFurniture.hallHearth(i,true),3);
            w.setBlockToAir(p.up());
        }
        return true;
    }
    private static boolean orange(IBlockState s) {
        return s.getBlock()==net.minecraft.init.Blocks.STAINED_GLASS
            && s.getValue(net.minecraft.block.BlockStainedGlass.COLOR)==net.minecraft.item.EnumDyeColor.ORANGE;
    }

    /** Tells the people nearby, once per feast, that the evening has begun. */
    private static void feast(WorldServer w, NBTTagCompound t, BlockPos o) {
        long day = TavernFestival.day(w) + 1;
        if (t.getLong("FestDay") == day || !near(w, o, 90)) return;
        t.setLong("FestDay", day);
        tell(w, o, new TextComponentTranslation("necrocraft.tavern.fest.start").setStyle(new Style().setColor(TextFormatting.LIGHT_PURPLE).setBold(true)));
    }

    private static boolean near(WorldServer w, BlockPos o, double range) {
        for (EntityPlayer p : w.playerEntities) if (!p.isSpectator() && p.getDistanceSq(o) < range * range) return true;
        return false;
    }

    private static void tell(WorldServer w, BlockPos o, ITextComponent text) {
        for (EntityPlayer p : w.playerEntities) if (p.getDistanceSq(o) < 90 * 90) p.sendMessage(text);
    }

    private static ITextComponent host(String name, String key) {
        ITextComponent line = new TextComponentString("<" + name + "> ");
        line.appendSibling(new TextComponentTranslation(key));
        return line;
    }

    private static EntityLivingBase hostOf(WorldServer w, NBTTagCompound t) {
        Entity e = w.getEntityFromUuid(resident(w, t.getString("Key"), 0));
        return e instanceof EntityLivingBase ? (EntityLivingBase) e : null;
    }

    private static void start(WorldServer w, NBTTagCompound t, BlockPos o, long now) {
        EntityLivingBase host = hostOf(w, t);
        if (host == null || !host.isEntityAlive()) { t.setLong("Next", now + 6000); return; }
        int players = 0;
        for (EntityPlayer p : w.playerEntities) if (p.getDistanceSq(o) < 60 * 60 && !p.isSpectator()) players++;
        int count = 3 + Math.min(2, players);
        NBTTagList ids = new NBTTagList();
        for (int i = 0; i < count; i++) {
            BlockPos at = w.getTopSolidOrLiquidBlock(new BlockPos(o.getX() + (i - count / 2) * 3, 0, o.getZ() - 19 - i % 2));
            EntityVindicator raider = new EntityVindicator(w);
            raider.setLocationAndAngles(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            raider.onInitialSpawn(w.getDifficultyForLocation(at), null);
            raider.enablePersistence();
            raider.setCustomNameTag(new TextComponentTranslation("necrocraft.tavern.raider").getUnformattedText());
            raider.getEntityData().setString("TavernRaiderOf", t.getString("Key"));
            w.spawnEntity(raider);
            ids.appendTag(new NBTTagString(raider.getUniqueID().toString()));
        }
        t.setTag("Raiders", ids);
        t.setInteger("State", RAID);
        t.setLong("Since", now);
        host.getEntityData().setBoolean("TavernUnderRaid", true);
        tell(w, o, new TextComponentTranslation("necrocraft.tavern.raid.start").setStyle(new Style().setColor(TextFormatting.RED).setBold(true)));
        tell(w, o, host(host.getCustomNameTag(), "necrocraft.tavern.raid.cry"));
    }

    private static void raid(WorldServer w, NBTTagCompound t, BlockPos o, long now) {
        NBTTagList ids = t.getTagList("Raiders", 8);
        List<EntityLivingBase> alive = new ArrayList<EntityLivingBase>();
        int missing = 0;
        for (int i = 0; i < ids.tagCount(); i++) {
            Entity e = w.getEntityFromUuid(UUID.fromString(ids.getStringTagAt(i)));
            if (e == null) missing++;
            else if (e.isEntityAlive() && e instanceof EntityLivingBase) alive.add((EntityLivingBase) e);
        }
        EntityLivingBase host = hostOf(w, t);
        boolean hostLost = host != null && !host.isEntityAlive() || host == null && now - t.getLong("Since") > 2400 && near(w, o, 60);
        if (host != null) host.getEntityData().setBoolean("TavernUnderRaid", host.isEntityAlive());
        if (hostLost) {
            tell(w, o, new TextComponentTranslation("necrocraft.tavern.raid.lost").setStyle(new Style().setColor(TextFormatting.DARK_RED).setBold(true)));
            t.setInteger("State", REPAIR);
            t.setLong("RepairAt", now + 2400);
            return;
        }
        if (now - t.getLong("Since") > 12000 || !near(w, o, 90) && missing == 0 && alive.isEmpty()) {
            endRaid(w, t, now, false);
            return;
        }
        if (alive.isEmpty() && missing == 0 && host != null) {
            tell(w, o, new TextComponentTranslation("necrocraft.tavern.raid.won").setStyle(new Style().setColor(TextFormatting.GREEN).setBold(true)));
            for (EntityPlayer p : w.playerEntities) {
                if (p instanceof EntityPlayerMP && p.getDistanceSq(o) < 48 * 48 && !p.isSpectator()) thank((EntityPlayerMP) p, host);
            }
            endRaid(w, t, now, true);
            return;
        }
        for (EntityLivingBase raider : alive) {
            if (!(raider instanceof EntityVindicator)) continue;
            EntityVindicator v = (EntityVindicator) raider;
            EntityLivingBase target = v.getAttackTarget();
            if ((target == null || !target.isEntityAlive()) && host != null && host.isEntityAlive()) v.setAttackTarget(host);
            if (w.rand.nextInt(2) == 0) smash(w, v);
        }
    }

    /** The robbers smash the furniture within reach. */
    private static void smash(WorldServer w, EntityVindicator v) {
        List<BlockPos> found = new ArrayList<BlockPos>();
        BlockPos at = v.getPosition();
        for (BlockPos p : BlockPos.getAllInBox(at.add(-2, -1, -2), at.add(2, 2, 2)))
            if (TavernFurniture.isFurniture(w.getBlockState(p).getBlock())) found.add(p.toImmutable());
        if (found.isEmpty()) return;
        v.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        w.destroyBlock(found.get(w.rand.nextInt(found.size())), true);
    }

    private static void endRaid(WorldServer w, NBTTagCompound t, long now, boolean won) {
        NBTTagList ids = t.getTagList("Raiders", 8);
        for (int i = 0; i < ids.tagCount(); i++) {
            Entity e = w.getEntityFromUuid(UUID.fromString(ids.getStringTagAt(i)));
            if (e != null) e.setDead();
        }
        t.removeTag("Raiders");
        EntityLivingBase host = hostOf(w, t);
        if (host != null) host.getEntityData().setBoolean("TavernUnderRaid", false);
        t.setInteger("State", REPAIR);
        t.setLong("RepairAt", now + (won ? 600 : 100));
    }

    private static void repair(WorldServer w, NBTTagCompound t, BlockPos o, long now) {
        NBTTagList ids = t.getTagList("Raiders", 8);
        for (int i = 0; i < ids.tagCount(); i++) {
            Entity e = w.getEntityFromUuid(UUID.fromString(ids.getStringTagAt(i)));
            if (e != null) e.setDead();
        }
        t.removeTag("Raiders");
        NaturalTavern.rebuild(w, o, t.getString("Key"));
        t.setInteger("State", IDLE);
        t.setLong("Next", now + 72000 + w.rand.nextInt(48000));
    }

    /** The host's thanks: always some emeralds, and a rune or a piece of rare armour. */
    private static void thank(EntityPlayerMP p, EntityLivingBase host) {
        TavernRep.add(p, TavernRep.RAID);
        List<ItemStack> gifts = new ArrayList<ItemStack>();
        gifts.add(new ItemStack(Items.EMERALD, 6 + p.getRNG().nextInt(7)));
        ItemStack rare = ItemStack.EMPTY;
        if (p.getRNG().nextInt(100) >= 45) {
            Item armour = Item.REGISTRY.getObject(new ResourceLocation(NecroCraft.ID, SETS[p.getRNG().nextInt(SETS.length)] + "_" + PIECES[p.getRNG().nextInt(PIECES.length)]));
            if (armour != null) rare = new ItemStack(armour);
        }
        if (rare.isEmpty()) {
            List<Integer> kinds = new ArrayList<Integer>();
            // Keep the same roll even for a retired rune; no substitute is granted.
            for (int k = 0; k < RuneItem.KINDS.length; k++)
                if (RuneItem.active(k) || RuneItem.decommissioned(k)) kinds.add(k);
            int kind = kinds.get(p.getRNG().nextInt(kinds.size()));
            if (RuneItem.decommissioned(kind))
                p.sendMessage(new TextComponentTranslation("necrocraft.rune.source_retired"));
            else rare = new ItemStack(RuneItem.ITEM, 1, kind);
        }
        if (!rare.isEmpty()) gifts.add(rare);
        // now and then the host parts with a blade from his cellar
        if (p.getRNG().nextInt(100) < 30) {
            String[] blades = {"venom_dagger", "frost_sword", "storm_sword", "fang_sword", "shadow_sword"};
            Item blade = Item.REGISTRY.getObject(new ResourceLocation(NecroCraft.ID, blades[p.getRNG().nextInt(blades.length)]));
            if (blade != null) gifts.add(new ItemStack(blade));
        }
        for (ItemStack stack : gifts) if (!p.inventory.addItemStackToInventory(stack)) p.dropItem(stack, false);
        p.world.playSound(null, p.getPosition(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, .8F, 1F);
        p.sendMessage(host(host.getCustomNameTag(), "necrocraft.tavern.raid.thanks"));
        if (gifts.size() > 1) {
            ITextComponent names = gifts.get(1).getTextComponent();
            if (gifts.size() > 2) names.appendText(", ").appendSibling(gifts.get(2).getTextComponent());
            p.sendMessage(new TextComponentTranslation("necrocraft.tavern.raid.gift", names).setStyle(new Style().setColor(TextFormatting.GOLD)));
        }
    }
}
