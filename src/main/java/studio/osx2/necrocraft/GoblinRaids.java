package studio.osx2.necrocraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * A tamed gatherer or vagrant sent off to rob a village or a dungeon. It leaves the world; after some minutes of the
 * owner's play it comes back with what such places keep in their chests. Nothing in the real world is emptied.
 * The gatherer goes nearby; the vagrant goes far, for longer, and brings several places' worth.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class GoblinRaids {
    /** TRIBE: the gatherer robs the tribe it left, see Desertion. */
    public static final int VILLAGE = 0, DUNGEON = 1, TRAPS = 2, FORT = 3, TRIBE = 4;
    /** Seconds of rest before the next outing. */
    static final int REST = 300;

    private enum Raider {
        GOBLIN(ServantType.GOBLIN, "Goblin", "goblin", 1, 180, 300),
        THIEF(ServantType.THIEF, "Thief", "thief", 3, 600, 900);

        final ServantType type;
        final String raid, rest, lang;
        /** How many places' worth it brings, and the seconds away for a village and for a dungeon. */
        final int places;
        final int[] away;

        Raider(ServantType type, String key, String lang, int places, int village, int dungeon) {
            this.type = type;
            this.raid = key + "Raid";
            this.rest = key + "Rest";
            this.lang = "necrocraft." + lang + ".raid.";
            this.places = places;
            this.away = new int[]{village, dungeon};
        }

        static Raider of(ServantType type) { return type == ServantType.GOBLIN ? GOBLIN : type == ServantType.THIEF ? THIEF : null; }
    }

    private static final String KIND = "Kind", LEFT = "Left";
    /** On a goblin back from an outing: the world tick until which it rests. Each goblin rests on its own. */
    private static final String RESTS = "NecroCraftRaidRest";

    private GoblinRaids() {}

    /**
     * The outings of one kind, as a list: several goblins or thieves can be away at the same time. A save from before keeps
     * its single outing as the first of the list.
     */
    private static net.minecraft.nbt.NBTTagList outings(BestiaryProgress progress, Raider raider) {
        String key = raider.raid + "s";
        if (progress.system.hasKey(raider.raid, 10)) {
            net.minecraft.nbt.NBTTagList list = progress.system.getTagList(key, 10);
            list.appendTag(progress.system.getCompoundTag(raider.raid));
            progress.system.setTag(key, list);
            progress.system.removeTag(raider.raid);
        }
        if (!progress.system.hasKey(key, 9)) progress.system.setTag(key, new net.minecraft.nbt.NBTTagList());
        return progress.system.getTagList(key, 10);
    }

    static boolean away(BestiaryProgress progress, ServantType type) {
        Raider raider = Raider.of(type);
        return raider != null && (!outings(progress, raider).hasNoTags() || raider == Raider.GOBLIN && Desertion.held(progress));
    }

    /** The gatherer needs its rest after being got out of the cage too. */
    static void rest(BestiaryProgress progress) { progress.system.setInteger(Raider.GOBLIN.rest, REST); }

    static void order(EntityPlayerMP owner, EntityLiving pet, int what) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        Raider raider = Raider.of(ServantType.of(pet));
        if (progress == null || raider == null || what < VILLAGE || what > TRIBE || what == TRIBE && raider != Raider.GOBLIN) return;
        if (what == TRAPS || what == FORT) {
            if (!(pet instanceof EntityGoblinGatherer)) return;
            EntityGoblinGatherer goblin = (EntityGoblinGatherer) pet;
            if (what == TRAPS) say(owner, raider, goblin.layTraps() ? "traps" : "busy");
            else say(owner, raider, goblin.fortify(owner) ? "fort" : "busy");
            return;
        }
        if (owner.dimension != 0) {
            say(owner, raider, "not_here");
            return;
        }
        // Only the gatherer caught in its old tribe's cage holds the others back; any number may be out at once.
        if (raider == Raider.GOBLIN && Desertion.held(progress)) {
            say(owner, raider, "busy");
            return;
        }
        long resting = pet.getEntityData().getLong(RESTS) - Servants.worldTime(owner);
        if (raider == Raider.GOBLIN && resting > 0) {
            say(owner, raider, "tired", (resting + 19) / 20);
            return;
        }
        NBTTagCompound raid = new NBTTagCompound();
        raid.setInteger(KIND, what);
        int away = what == TRIBE ? Desertion.AWAY : raider.away[what];
        raid.setInteger(LEFT, away);
        outings(progress, raider).appendTag(raid);
        puff(owner.getServerWorld(), pet.posX, pet.posY, pet.posZ);
        // What it already carries goes to the owner before it sets off.
        List<ItemStack> carried = pet instanceof EntityGoblinGatherer ? ((EntityGoblinGatherer) pet).bag
                : pet instanceof EntityThief ? ((EntityThief) pet).loot : new ArrayList<>();
        for (ItemStack stack : carried) give(owner, stack);
        carried.clear();
        Servants.recallOne(owner, pet.getUniqueID());
        say(owner, raider, what == VILLAGE ? "off_village" : what == TRIBE ? "off_tribe" : "off_dungeon", (away + 59) / 60);
    }

    @SubscribeEvent
    public static void second(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || event.player.ticksExisted % 20 != 0) return;
        EntityPlayerMP owner = (EntityPlayerMP) event.player;
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null || !owner.isEntityAlive()) return;
        for (Raider raider : Raider.values()) {
            int rest = progress.system.getInteger(raider.rest);
            if (rest > 0) progress.system.setInteger(raider.rest, rest - 1);
            net.minecraft.nbt.NBTTagList list = outings(progress, raider);
            for (int i = list.tagCount() - 1; i >= 0; i--) {
                NBTTagCompound raid = list.getCompoundTagAt(i);
                int left = raid.getInteger(LEFT) - 1;
                raid.setInteger(LEFT, left);
                // It does not walk into a gate or a penalty zone after its owner.
                if (left > 0 || owner.dimension != 0 || owner.isSpectator()) continue;
                list.removeTag(i);
                if (raid.getInteger(KIND) == TRIBE && owner.getRNG().nextInt(100) < Desertion.CHANCE) {
                    Desertion.caught(owner);
                    continue;
                }
                comeBack(owner, raider, raid.getInteger(KIND));
            }
        }
    }

    private static void comeBack(EntityPlayerMP owner, Raider raider, int what) {
        List<ItemStack> loot = what == TRIBE ? Desertion.loot(owner.getServerWorld()) : loot(owner.getServerWorld(), raider.type, what);
        EntityLiving pet = Servants.returnRaider(owner, raider.type);
        if (pet != null) {
            if (raider == Raider.GOBLIN) pet.getEntityData().setLong(RESTS, Servants.worldTime(owner) + REST * 20L);
            puff(owner.getServerWorld(), pet.posX, pet.posY, pet.posZ);
            if (pet instanceof EntityGoblin) ((EntityGoblin) pet).perform(EntityGoblin.CHEER);
        }
        int count = 0;
        for (ItemStack stack : loot) {
            count += stack.getCount();
            give(owner, stack);
        }
        owner.inventoryContainer.detectAndSendChanges();
        owner.world.playSound(null, owner.posX, owner.posY, owner.posZ, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 1F, .6F);
        say(owner, raider, "back", count);
    }

    static List<ItemStack> loot(WorldServer world, ServantType type, int what) {
        Raider raider = Raider.of(type);
        ResourceLocation[] tables = what == VILLAGE ? new ResourceLocation[]{LootTableList.CHESTS_VILLAGE_BLACKSMITH}
                : raider == Raider.THIEF ? new ResourceLocation[]{LootTableList.CHESTS_SIMPLE_DUNGEON, LootTableList.CHESTS_ABANDONED_MINESHAFT,
                        LootTableList.CHESTS_DESERT_PYRAMID, LootTableList.CHESTS_JUNGLE_TEMPLE, LootTableList.CHESTS_STRONGHOLD_CORRIDOR}
                : new ResourceLocation[]{LootTableList.CHESTS_SIMPLE_DUNGEON};
        LootContext context = new LootContext.Builder(world).build();
        List<ItemStack> out = new ArrayList<>();
        for (int place = 0; place < raider.places; place++) {
            out.addAll(world.getLootTableManager().getLootTableFromLocation(tables[world.rand.nextInt(tables.length)])
                    .generateLootForPools(world.rand, context));
            if (what == VILLAGE) {
                out.add(new ItemStack(Items.BREAD, 3 + world.rand.nextInt(5)));
                out.add(new ItemStack(Items.EMERALD, 1 + world.rand.nextInt(3)));
            } else {
                out.add(new ItemStack(Items.IRON_INGOT, 2 + world.rand.nextInt(5)));
                out.add(new ItemStack(Items.GOLD_INGOT, 1 + world.rand.nextInt(3)));
                if (world.rand.nextInt(raider == Raider.THIEF ? 2 : 4) == 0) out.add(new ItemStack(Items.DIAMOND));
            }
        }
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    private static void give(EntityPlayerMP owner, ItemStack stack) {
        ItemStack copy = stack.copy();
        if (!owner.inventory.addItemStackToInventory(copy) && !copy.isEmpty()) owner.dropItem(copy, false);
    }

    private static void puff(WorldServer world, double x, double y, double z) {
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, y + .7, z, 20, .3, .5, .3, .01D);
    }

    private static void say(EntityPlayerMP owner, Raider raider, String key, Object... args) {
        owner.sendStatusMessage(new TextComponentTranslation(raider.lang + key, args), false);
    }
}
