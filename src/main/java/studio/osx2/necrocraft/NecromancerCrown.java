package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import static studio.osx2.necrocraft.NecromancerCrownPlan.*;

/** The upper crown of a new portal tower, isolated from previously built lairs. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NecromancerCrown {
    static final int VERSION = 5, RISING = 1, WAITING = 2, DUEL = 3;
    static final int LAND_AT = 124, DECK_ROWS = 13;
    private static int deckZ(NecromancerTower.Tower t){return t.spire()?11:DECK_Z;}
    private static int deckMin(NecromancerTower.Tower t){return t.spire()?2:DECK_MIN_X;}
    private static int deckMax(NecromancerTower.Tower t){return t.spire()?18:DECK_MAX_X;}
    static int deckRows(NecromancerTower.Tower t){return deckZ(t)*2+1;}

    private NecromancerCrown() {}

    static IBlockState roofPanel(int x, int z) {
        return x == SHAFT_X || z == 0 ? NecromancerStep.anchored() : Blocks.OBSIDIAN.getDefaultState();
    }

    static BlockPos pad(NecromancerTower.Tower tower, int x, int height, int z) {
        return tower.pos(x, tower.crownFloor() + height, z);
    }

    static BlockPos home(NecromancerTower.Tower tower) {
        return pad(tower, HOME_X, DECK + 1, 0);
    }

    static boolean upstairs(NecromancerTower.Tower tower, Vec3d pos, double margin) {
        double x = tower.localX(pos), z = tower.localZ(pos);
        double feet = home(tower).getY();
        return x >= deckMin(tower) - .5 + margin && x <= deckMax(tower) + .5 - margin
                && Math.abs(z) <= deckZ(tower) + .5 - margin && pos.y >= feet - .32 && pos.y <= feet + 6;
    }

    static boolean arrived(NecromancerTower.Tower tower, EntityPlayer player) {
        Vec3d pos = player.getPositionVector();
        return player.onGround && upstairs(tower, pos, .55) && tower.localX(pos) >= deckMin(tower) + 1.50
                && Math.abs(player.posY - home(tower).getY()) < .25;
    }

    private static void visual(WorldServer world, BlockPos p, int kind, float size, double dy) {
        NecromancerFx.emit(world, kind, p.getX() + .5, p.getY() + dy, p.getZ() + .5, 0, size);
    }

    /** The marked panel breaks once; never remove a player chest or any other block. */
    static void start(WorldServer world, NecromancerTower.Tower tower, long now) {
        tower.crownStage = RISING;
        tower.crownStart = now;
        tower.crownProgress = 0;
        for (int x = HATCH_MIN_X; x <= HATCH_MAX_X; ++x) for (int z = -HATCH_Z; z <= HATCH_Z; ++z) {
            BlockPos p = pad(tower, x, ROOF, z);
            if (world.getBlockState(p).equals(roofPanel(x, z))) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                if (Math.floorMod(x - SHAFT_X, 3) == 0 && Math.floorMod(z, 3) == 0)
                    visual(world, p, NecromancerFx.DESCENT, 1.8F, .12);
            }
        }
        BlockPos gap = pad(tower, SHAFT_X, ROOF, 0);
        NecromancerSounds.play(world, gap, "landing", 1.36F, .73F);
        visual(world, gap, NecromancerFx.LAND, 3.2F, .05);
        NecromancerTower.get(world).markDirty();
    }

    private static boolean putIfOpen(WorldServer world, BlockPos p, IBlockState state) {
        return world.isAirBlock(p) && world.setBlockState(p, state, 2);
    }

    static boolean grow(WorldServer world, NecromancerTower.Tower tower, int age) {
        int TOTAL=LANDINGS.length+deckRows(tower);
        int limitX=deckMax(tower), startX=deckMin(tower), limitZ=deckZ(tower);
        int wanted = age < 54 ? Math.min(LANDINGS.length, 1 + age / 3)
                : Math.min(TOTAL, LANDINGS.length + 1 + (age - 54) / (tower.spire()?2:3));
        if (wanted <= tower.crownProgress) return tower.crownProgress == TOTAL;
        BlockPos home = tower.base;
        if (!world.isAreaLoaded(home.add(-20, tower.crownFloor(), -20), home.add(20, tower.crownFloor()+TOP, 20), false))
            return false;
        while (tower.crownProgress < wanted) {
            int i = tower.crownProgress++;
            if (i < LANDINGS.length) {
                int x = LANDINGS[i][0], z = LANDINGS[i][1];
                for (int dx = -1; dx <= 1; ++dx) for (int dz = -1; dz <= 1; ++dz) {
                    putIfOpen(world, pad(tower,x+dx,i,z+dz), dx == 0 || dz == 0
                            ? NecromancerStep.anchored() : Blocks.STONEBRICK.getDefaultState());
                }
                BlockPos centre = pad(tower, x, i, z);
                if (age <= 100) {
                    visual(world, centre, NecromancerFx.STEP, 1.5F, 1.04);
                    NecromancerSounds.play(world, centre, "flight_step", .76F, .78F + i * .026F);
                }
            } else {
                int z = i - LANDINGS.length - limitZ;
                for (int x = startX; x <= limitX; ++x) {
                    int d2 = (x - HOME_X) * (x - HOME_X) + z*z;
                    boolean edge = x == startX || x == limitX || Math.abs(z) == limitZ;
                    putIfOpen(world, pad(tower, x, DECK, z), edge || 14 <= d2 && d2 <= 22
                            ? NecromancerStep.anchored() : Blocks.STONEBRICK.getDefaultState());
                    if (edge && !(x==startX&&Math.abs(z)<=1)) {
                        putIfOpen(world, pad(tower,x,DECK+1,z), Blocks.NETHER_BRICK.getDefaultState());
                        putIfOpen(world, pad(tower,x,DECK+2,z), Blocks.IRON_BARS.getDefaultState());
                    }
                    if ((x == limitX || x == startX || x == HOME_X) && Math.abs(z) == limitZ)
                        putIfOpen(world, pad(tower,x,DECK+3,z), LairDecor.NECRO_BRAZIER.getDefaultState());
                }
                if (age <= 106 && z % 3 == 0)
                    visual(world, pad(tower, HOME_X, DECK, z), NecromancerFx.STEP, 2.45F, 1.04);
            }
        }
        NecromancerTower.get(world).markDirty();
        return tower.crownProgress == TOTAL;
    }

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t*t*(3 - 2*t);
    }

    static Vec3d flight(NecromancerTower.Tower tower, int age) {
        double x,y,z;
        if (age <= 39) {
            double u = ease(age / 39.0);
            x = SHAFT_X*u; y = 11*u; z = 2*(1-u);
        } else if (age <= 69) {
            double u = ease((age-39)/30.0);
            x = SHAFT_X; y = 11+9.55*u; z = 0;
        } else if (age <= 109) {
            double u = ease((age-69)/40.0);
            x = SHAFT_X+(HOME_X-SHAFT_X)*u; y = 20.55; z = 0;
        } else {
            double u = ease((age-109)/(double)(LAND_AT-109));
            x = HOME_X; y = 20.55-(20.55-DECK-1)*u; z = 0;
        }
        return new Vec3d(tower.base.getX()+.5+ x*tower.right().getFrontOffsetX()+z*tower.facing.getFrontOffsetX(),
                tower.base.getY()+tower.crownFloor()+y,
                tower.base.getZ()+.5+x*tower.right().getFrontOffsetZ()+z*tower.facing.getFrontOffsetZ());
    }

    /** Reuse a registered crown, otherwise never build into a chunk already generated by a user. */
    static boolean unusedLane(WorldServer world, BlockPos centre) {
        if (!LairWorld.is(world)) return false;
        for (int x = (centre.getX() - 34) >> 4; x <= (centre.getX() + 34) >> 4; x++)
            for (int z = (centre.getZ() - 34) >> 4; z <= (centre.getZ() + 34) >> 4; z++)
                if (world.getChunkProvider().isChunkGeneratedAt(x,z)) return false;
        return true;
    }

    static BlockPos rewardChest(NecromancerTower.Tower tower) {
        return pad(tower, deckMax(tower) - 2, DECK+1, -3);
    }

    static boolean handlesVictory(WorldServer world, EntityNecromancer boss) {
        if (!LairWorld.is(world) || !boss.getEntityData().hasKey(NecromancerTower.BOSS_TAG, 4)) return false;
        NecromancerTower.Tower tower = NecromancerTower.get(world).at(BlockPos.fromLong(boss.getEntityData().getLong(NecromancerTower.BOSS_TAG)));
        return tower != null && tower.sky() && tower.crownStage == DUEL;
    }

    static void ensureExit(WorldServer world, NecromancerTower.Tower tower, boolean message) {
        if (!tower.crownVictory || !LairWorld.is(world)) return;
        BlockPos home = home(tower), entry = tower.entry();
        if (!world.isAreaLoaded(home.add(-10,-2,-10), home.add(10,4,10), false)) return;
        if (!world.getEntitiesWithinAABB(EntityLairPortal.class, new AxisAlignedBB(home).grow(12,4,12),
                p -> p.isHomeward() && p.isReturnFor(entry) && p.available()).isEmpty()) return;
        EntityLairPortal portal = new EntityLairPortal(world);
        for (int[] local : new int[][]{{deckMax(tower)-2,3}, {HOME_X,4}, {HOME_X,-4}, {deckMin(tower)+3,3}}) {
            BlockPos pos = pad(tower, local[0], DECK+1, local[1]);
            portal.prepare(pos, tower.facing, null, tower.facing);
            if (!LairPortals.space(world,portal)) continue;
            portal.route(false,entry);
            portal.homeward();
            portal.setKind(LairPortalKind.NECROMANCER);
            if (!world.spawnEntity(portal)) return;
            if (message) {
                world.playSound(null,pos,SoundEvents.BLOCK_END_PORTAL_SPAWN,SoundCategory.BLOCKS,.8F,1.2F);
                for (EntityPlayer player : world.playerEntities) if (tower.chamberOf(player) == tower.bossChamber())
                    player.sendMessage(new TextComponentTranslation("necrocraft.tower.crown_win"));
            }
            return;
        }
    }

    /** Even a burst hit cannot skip the upper act; damage below the breakpoint still follows the ordinary rules. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void capBeforeCrown(LivingDamageEvent event) {
        if (!(event.getEntityLiving() instanceof EntityNecromancer) || !(event.getEntityLiving().world instanceof WorldServer)
                || event.getSource() == DamageSource.OUT_OF_WORLD) return;
        EntityNecromancer boss = (EntityNecromancer) event.getEntityLiving();
        if (!LairWorld.is(boss.world) || !boss.getEntityData().hasKey(NecromancerTower.BOSS_TAG,4)) return;
        NecromancerTower.Tower tower = NecromancerTower.get(boss.world).at(BlockPos.fromLong(boss.getEntityData().getLong(NecromancerTower.BOSS_TAG)));
        if (NecromancerCrownSoul.duel(tower)) {
            event.setAmount(NecromancerCrownSoul.damageCap(tower,boss,event.getAmount()));
            return;
        }
        if (tower == null || !tower.sky() || tower.crownStage != 0) return;
        float cap = Math.max(0, boss.getHealth() - boss.getMaxHealth() * EntityNecromancer.RITUALS[0]);
        if (event.getAmount() > cap) event.setAmount(cap);
    }

    /** Keep the two reserved reward/exit spots clear, without protecting builds elsewhere. */
    @SubscribeEvent
    public static void keepFinishClear(BlockEvent.PlaceEvent event) {
        if (!LairWorld.is(event.getWorld()) || event.getPlayer() == null) return;
        BlockPos place = event.getPos();
        NecromancerTower.Tower tower = NecromancerTower.get(event.getWorld()).around(place);
        if (tower == null || !tower.sky()) return;
        BlockPos chest = rewardChest(tower);
        if (place.getY() < chest.getY() || place.getY() > chest.getY()+3) return;
        if (place.getX() == chest.getX() && place.getZ() == chest.getZ()) { event.setCanceled(true); return; }
        BlockPos exit = pad(tower,deckMax(tower)-2,DECK+1,3);
        double x = tower.localX(new Vec3d(place.getX()+.5, place.getY(),place.getZ()+.5));
        if (Math.abs(x-(deckMax(tower)-2)) <= 2 && (tower.facing.getAxis().isVertical() ? false
                : tower.facing.getAxis() == net.minecraft.util.EnumFacing.Axis.Z ? place.getZ() == exit.getZ() : place.getX() == exit.getX()))
            event.setCanceled(true);
    }

    /** A missed jump costs the ascent, not the player or the dungeon progress. */
    @SubscribeEvent
    public static void catchFall(LivingFallEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer) || !(event.getEntityLiving().world instanceof WorldServer)
                || !LairWorld.is(event.getEntityLiving().world)) return;
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        NecromancerTower.Tower tower = NecromancerTower.get(player.world).around(player.getPosition());
        if (tower == null || !tower.sky() || tower.crownStage == 0) return;
        // Never protect the lower puzzle chambers, the void outside the tower, or other dimensions.
        if (player.posY < tower.base.getY()+tower.crownFloor()-.05 || player.posY > tower.base.getY()+tower.crownFloor()+TOP+1)
            return;
        Vec3d p = player.getPositionVector();
        double x = tower.localX(p), z = tower.localZ(p);
        if (x*x+z*z <= INNER*INNER) event.setCanceled(true);
    }
}
