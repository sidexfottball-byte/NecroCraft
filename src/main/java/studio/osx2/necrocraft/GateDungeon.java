package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Building the rooms behind a gate, its doors, its inhabitants and its reward. */
final class GateDungeon {
    static final String TAG = "NecroCraftGate";

    private GateDungeon() {}

    static BlockPos at(int id, int dx, int y, int z) { return new BlockPos(id * GateRules.SPACING + dx, y, z); }

    /** The A gate is the hall of the snow elves: ice and snow instead of nether brick and soul sand. */
    static final int SNOW_RANK = 4;

    static IBlockState wall(int rank) {
        if (rank == SNOW_RANK) return Blocks.PACKED_ICE.getDefaultState();
        return (rank < 2 ? Blocks.STONEBRICK : rank < 4 ? Blocks.NETHER_BRICK : Blocks.OBSIDIAN).getDefaultState();
    }

    private static IBlockState floor(int rank) {
        if (rank == SNOW_RANK) return Blocks.SNOW.getDefaultState();
        return (rank < 2 ? Blocks.COBBLESTONE : rank < 4 ? Blocks.SOUL_SAND : Blocks.PURPUR_BLOCK).getDefaultState();
    }

    /** The gate dimension is empty and every gate has its own place in it, so only what is solid is put down. */
    static void build(World world, int id, int rank, int[][] rooms, boolean royal, boolean marshal) {
        // the goblins live in an earthen hold of their own
        boolean goblin = !royal && !marshal && rank == GateRules.GOBLIN;
        IBlockState wall = goblin ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : wall(rank),
                ground = goblin ? Blocks.DIRT.getStateFromMeta(1) : floor(rank),
                lamp = (goblin ? Blocks.GLOWSTONE : Blocks.SEA_LANTERN).getDefaultState();
        for (int[] room : rooms) {
            int half = room[2];
            for (int x = -half - 1; x <= half + 1; x++)
                for (int z = room[0] - 1; z <= room[1] + 1; z++) {
                    boolean inside = Math.abs(x) <= half && z >= room[0] && z <= room[1];
                    world.setBlockState(at(id, x, GateRules.FLOOR, z), inside ? ground : wall, 2);
                    world.setBlockState(at(id, x, GateRules.CEILING, z), inside && Math.floorMod(x, 6) == 3 && Math.floorMod(z - room[0], 6) == 3
                            ? lamp : wall, 2);
                    if (!inside)
                        for (int y = GateRules.FLOOR + 1; y < GateRules.CEILING; y++) world.setBlockState(at(id, x, y, z), wall, 2);
                }
        }
        if (goblin) GoblinHold.furnish(world, id, rooms);
        else GateHall.furnish(world, id, rank, rooms, royal, marshal);
        for (int door = 0; door < rooms.length - 1; door++) setDoor(world, id, rooms[door][1] + 1, Blocks.IRON_BARS.getDefaultState());
    }
    private static void setDoor(World world, int id, int z, IBlockState state) {
        for (int x = -3; x <= 3; x++)
            for (int y = GateRules.FLOOR + 1; y <= GateRules.FLOOR + 6; y++) world.setBlockState(at(id, x, y, z), state, 3);
    }

    /** True when the door was still shut. */
    static boolean openDoor(World world, int id, int z) {
        if (world.getBlockState(at(id, 0, GateRules.FLOOR + 1, z)).getBlock() != Blocks.IRON_BARS) return false;
        setDoor(world, id, z, Blocks.AIR.getDefaultState());
        return true;
    }

    // ------------------------------------------------------------------------------------------------ inhabitants

    static EntityLiving minion(World world, int rank) { return minion(world,rank,false); }

    static EntityLiving minion(World world, int rank, boolean idol) {
        EntityLiving mob;
        int pick = world.rand.nextInt(3);
        // E and D have packs of their own (the station idols and hounds, the hunt wolves): no goblins, spiders, zombies or skeletons there.
        // Goblins hold all of their own rank and a quarter of the ranks above it.
        if (rank == 0) mob = idol || pick == 0 ? new EntityStoneIdol(world) : new EntityTrailFang(world);
        else if (rank == 1) mob = new EntityTrailFang(world);
        else if (rank == GateRules.GOBLIN || rank != 3 && world.rand.nextInt(4) == 0) mob = goblin(world);
        else switch (rank) {
            // B: the crypt. Only Grave Diggers and Lanternkeepers, half and half.
            case 3: mob = world.rand.nextBoolean() ? new EntityGraveDigger(world) : new EntityCryptLanternkeeper(world); break;
            case 4: mob = pick == 0 ? new EntityWitherSkeleton(world) : pick == 1 ? new EntityShieldbearerSpider(world) : new EntityScorpionSpider(world); break;
            default: mob = pick == 0 ? new EntityVindicator(world) : pick == 1 ? new EntityHammerSpider(world) : new EntityScorpionSpider(world);
        }
        return prepare(mob, rank);
    }

    /** Weapons and the strength of a gate of this rank. */
    static EntityLiving prepare(EntityLiving mob, int rank) {
        arm(mob);
        scale(mob, SharedMonsterAttributes.FOLLOW_RANGE, 3);
        double power = 1 + rank * .35;
        scale(mob, SharedMonsterAttributes.MAX_HEALTH, power);
        scale(mob, SharedMonsterAttributes.ATTACK_DAMAGE, 1 + rank * .15);
        mob.setHealth(mob.getMaxHealth());
        return mob;
    }

    /**
     * The tribe behind a C gate, by hall, the way the elves are laid out: spears and trappers at the door, defenders in the
     * later halls, a shaman closing the last hall, and the king's guard of shield, spear and shaman around his throne.
     */
    static EntityLiving goblinSlot(World world, GateData.Gate gate, boolean boss, int index) {
        int last = gate.rooms().length - 1;
        EntityLiving mob;
        if (boss) {
            int k = Math.max(0, index - 1) % 3;
            mob = k == 0 ? new EntityGoblinDefender(world) : k == 1 ? new EntityGoblinWarrior(world) : new EntityGoblinShaman(world);
        } else if (gate.stage == last - 1 && gate.waiting == 0 && index == 0) mob = new EntityGoblinShaman(world);
        else if (gate.stage == Math.max(1, last / 2) && gate.waiting == 0 && index == 0) mob = new EntityGoblinDefender(world);
        else if (gate.stage <= 1) mob = index % 2 == 0 ? new EntityGoblinWarrior(world) : new EntityGoblinTrapper(world);
        else {
            int k = index % 3;
            mob = k == 0 ? new EntityGoblinWarrior(world) : k == 1 ? new EntityGoblinDefender(world) : new EntityGoblinTrapper(world);
        }
        return prepare(mob, gate.rank);
    }

    private static EntityLiving goblin(World world) {
        int roll = world.rand.nextInt(10);
        // The gatherer only steals, and behind a gate it may not: it stays at home.
        return roll < 4 ? new EntityGoblinWarrior(world) : roll < 7 ? new EntityGoblinTrapper(world)
                : roll < 9 ? new EntityGoblinDefender(world) : new EntityGoblinShaman(world);
    }

    static EntityLiving boss(World world, int rank) {
        EntityLiving mob;
        switch (rank) {
            case 0: mob = new EntityThreshold(world); break;
            case 1: mob = new EntityBellMane(world); break;
            case GateRules.GOBLIN: mob = new EntityGoblinKing(world); break;
            case 3: mob = new EntityGraveDigger(world); break;
            case 4: mob = new EntityHammerSpider(world); break;
            default: mob = new EntityIgris(world);
        }
        arm(mob);
        if (rank == 5) {
            mob.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            mob.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            mob.setDropChance(EntityEquipmentSlot.CHEST, 0);
            // The master of the last gate is Igris himself, in his own armour.
            NamedShadows.dress(ServantType.IGRIS, mob);
            mob.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
        }
        scale(mob, SharedMonsterAttributes.FOLLOW_RANGE, 3);
        double[] health = {90, 160, 260, 380, 520, 750};
        IAttributeInstance life = mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        life.setBaseValue(health[rank]);
        // The king hits as hard as ever he did, and is big enough to be seen without a glow.
        if (!(mob instanceof EntityGoblinKing)) scale(mob, SharedMonsterAttributes.ATTACK_DAMAGE, 1.3 + rank * .2);
        mob.setHealth(mob.getMaxHealth());
        mob.setGlowing(rank != 5 && !(mob instanceof EntityGoblinKing));
        return mob;
    }

    private static void arm(EntityLiving mob) {
        Item weapon = mob instanceof EntityWitherSkeleton ? Items.STONE_SWORD : mob instanceof EntityVindicator ? Items.IRON_AXE
                : mob instanceof EntitySkeleton || mob instanceof EntityStray ? Items.BOW : null;
        if (weapon != null) {
            mob.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(weapon));
            mob.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        }
        // A helmet, so that those let out by a break do not simply burn up in the morning.
        if (mob instanceof EntityZombie || mob instanceof EntitySkeleton || mob instanceof EntityStray) {
            mob.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            mob.setDropChance(EntityEquipmentSlot.HEAD, 0);
        }
    }

    private static void scale(EntityLiving mob, net.minecraft.entity.ai.attributes.IAttribute attribute, double factor) {
        IAttributeInstance instance = mob.getEntityAttribute(attribute);
        if (instance != null) instance.setBaseValue(instance.getBaseValue() * factor);
    }

    /** The one who guards the class change. */
    static EntityLiving keeper(World world) {
        EntityLiving keeper = boss(world, GateRules.COUNT - 1);
        keeper.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(600);
        keeper.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.8);
        keeper.setHealth(keeper.getMaxHealth());
        return keeper;
    }

    /** The Grand Marshal, as he waits in his hall. */
    static EntityBellion bellion(World world) {
        EntityBellion bellion = new EntityBellion(world);
        NamedShadows.dress(ServantType.BELLION, bellion);
        bellion.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1000);
        bellion.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.95);
        scale(bellion, SharedMonsterAttributes.FOLLOW_RANGE, 3);
        bellion.setHealth(bellion.getMaxHealth());
        return bellion;
    }

    /** A frail shadow the Keeper raises for itself. */
    static EntityLiving keeperShadow(World world) {
        EntityLiving shadow = new EntityWitherSkeleton(world);
        arm(shadow);
        shadow.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(18);
        shadow.setHealth(shadow.getMaxHealth());
        return shadow;
    }

    // ------------------------------------------------------------------------------------------------ reward

    /** The D reward occupies the foot of the five-block central moon column.
     * Remove only the contiguous cap, never re-create an existing chest or its loot. */
    static void uncoverMoonReward(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos) || world.getBlockState(pos).getBlock() != Blocks.CHEST) return;
        for (int dy = 1; dy < 5; dy++) {
            BlockPos above = pos.up(dy);
            if (world.getBlockState(above).getBlock() != EntityHollowMoon.COPPER) break;
            world.setBlockToAir(above);
        }
    }

    /** A bigger company brings more home: a little extra in the chest for every other hand that fought. */
    static void partyBonus(World world, BlockPos pos, int extra) {
        if (extra <= 0) return;
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityChest)) return;
        TileEntityChest chest = (TileEntityChest) tile;
        int n = Math.min(5, extra);
        chest.setInventorySlotContents(18, new ItemStack(Items.EMERALD, 4 * n));
        chest.setInventorySlotContents(19, new ItemStack(Items.GOLD_INGOT, 2 * n));
        chest.setInventorySlotContents(20, new ItemStack(Items.EXPERIENCE_BOTTLE, 2 * n));
    }

    static void reward(World world, BlockPos pos, int rank) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState(), 3);
        if (rank == 1) uncoverMoonReward(world, pos);
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityChest)) return;
        TileEntityChest chest = (TileEntityChest) tile;
        ItemStack[] loot = {
                new ItemStack(Items.IRON_INGOT, 3 + rank * 2),
                new ItemStack(Items.GOLD_INGOT, 1 + rank * 2),
                new ItemStack(Items.EMERALD, 2 + rank * 2),
                new ItemStack(Items.GOLDEN_APPLE, 1 + rank / 2),
                rank >= 2 ? new ItemStack(Items.DIAMOND, rank * 2 - 2) : ItemStack.EMPTY,
                rank >= 3 ? new ItemStack(Items.ENDER_PEARL, rank) : ItemStack.EMPTY,
                rank >= 4 ? new ItemStack(Items.GOLDEN_APPLE, 1, 1) : ItemStack.EMPTY,
                rank == 5 ? new ItemStack(Items.NETHER_STAR) : ItemStack.EMPTY};
        for (int i = 0; i < loot.length; i++) chest.setInventorySlotContents(9 + i, loot[i]);
    }
}
