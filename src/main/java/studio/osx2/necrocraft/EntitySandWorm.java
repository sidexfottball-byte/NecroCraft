package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The great worm of the penalty zone. It has no walking: it goes under the sand, comes up somewhere around its one
 * victim and plays one of the movements made in Blockbench. The server owns the movement and its clock; the client
 * only shows them. Four parts along the body can be struck.
 */
public final class EntitySandWorm extends EntityLiving implements IEntityMultiPart {
    public static final int HIDDEN = 0, HUNT = 1, EMERGE = 2, GRAB = 3, DIVE = 4, SPIT = 5, SLAM = 6, STALK = 7,
            DEATH = 8, INHALE = 9, ROAR = 10;
    private static final String[] ANIMS = {"idle", "idle", "emerge", "grab", "dive", "spit", "slam", "stalk", "death", "inhale", "roar"};
    /** How far ahead of its hole the worm strikes: the place of the victim in the Blockbench scene. */
    static final double REACH = 223 / 16D;
    private static final float HEALTH = 1300;

    private static final DataParameter<Integer> STATE = EntityDataManager.createKey(EntitySandWorm.class, DataSerializers.VARINT);
    private static final DataParameter<Float> TIME = EntityDataManager.createKey(EntitySandWorm.class, DataSerializers.FLOAT);
    private static final DataParameter<Integer> PREY = EntityDataManager.createKey(EntitySandWorm.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> BREATH = EntityDataManager.createKey(EntitySandWorm.class, DataSerializers.BOOLEAN);

    private final MultiPartEntityPart[] parts = new MultiPartEntityPart[4];
    private final String[] partBones = {"seg3", "seg7", "seg11", "head"};

    /** Client: the clock of the movement, this tick and the one before. */
    public float shownTime, lastShownTime;
    private int shownState;

    private UUID owner;
    private int attack = HIDDEN, step, wait = 60, turn, forced = -1, hold;
    private boolean landed, held, launched;
    private Vec3d mark = Vec3d.ZERO;
    private final BossInfoServer bar = new BossInfoServer(new TextComponentTranslation("entity.sand_worm.name"),
            BossInfo.Color.YELLOW, BossInfo.Overlay.NOTCHED_10);

    public EntitySandWorm(World world) {
        super(world);
        // The box of the whole worm: the game looks for the parts only inside it. Nothing collides with it.
        setSize(40, 28);
        noClip = true;
        // Its great box must not stop the player putting down blocks for cover.
        preventEntitySpawning = false;
        isImmuneToFire = true;
        ignoreFrustumCheck = true;
        setNoGravity(true);
        for (int i = 0; i < parts.length; i++) parts[i] = new MultiPartEntityPart(this, partBones[i], 5.5F, 5.5F);
        World.MAX_ENTITY_RADIUS = Math.max(World.MAX_ENTITY_RADIUS, 24);
    }

    void hunt(EntityPlayer prey) {
        owner = prey.getUniqueID();
        dataManager.set(PREY, prey.getEntityId());
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(STATE, HIDDEN);
        dataManager.register(TIME, 0F);
        dataManager.register(PREY, 0);
        dataManager.register(BREATH, false);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6);
    }

    public int state() { return dataManager.get(STATE); }
    public String animation() { return ANIMS[state()]; }
    public boolean breathing() { return dataManager.get(BREATH); }

    @Override public World getWorld() { return world; }
    @Override public Entity[] getParts() { return parts; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithNearbyEntities() {}
    @Override protected void collideWithEntity(Entity entity) {}
    @Override public boolean writeToNBTOptional(NBTTagCompound compound) { return false; }
    @Override protected boolean canDespawn() { return false; }
    @Override public boolean isNonBoss() { return false; }
    @Override public void knockBack(Entity entity, float strength, double x, double z) {}
    @Override public void move(MoverType type, double x, double y, double z) {}
    @Override public void travel(float strafe, float vertical, float forward) {}
    @Override public boolean isInRangeToRenderDist(double distance) { return distance < 160 * 160; }

    @Override public boolean attackEntityFromPart(MultiPartEntityPart part, DamageSource source, float amount) {
        if (!(source.getTrueSource() instanceof EntityPlayer) || state() == DEATH || state() == HIDDEN) return false;
        return attackEntityFrom(source, Math.min(25, amount));
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source != DamageSource.OUT_OF_WORLD && (!(source.getTrueSource() instanceof EntityPlayer) || state() == DEATH)) return false;
        if (!world.isRemote && source != DamageSource.OUT_OF_WORLD && amount >= getHealth() - 1) {
            slay();
            return true;
        }
        return super.attackEntityFrom(source, amount);
    }

    /** The last blow: no vanilla death, the worm collapses and the way home opens beside it. */
    void slay() {
        setHealth(1);
        begin(DEATH, 0);
        attack = DEATH;
        EntityPlayerMP prey = prey();
        if (prey != null) PenaltyZone.wormSlain(prey);
        sound(SoundEvents.ENTITY_ENDERDRAGON_DEATH, 3F, .6F);
    }

    /** A worm already killed (seen again after an escape or a relog): only its fall, beside the player. */
    void slayQuietly(EntityPlayer prey) {
        // Laid out across the view, its portal between the body and the player.
        double look = Math.toRadians(prey.rotationYaw), lie = look + Math.PI / 2;
        double x = prey.posX - Math.sin(look) * 16 + Math.sin(lie) * 10;
        double z = prey.posZ + Math.cos(look) * 16 - Math.cos(lie) * 10;
        setPositionAndRotation(x, ground(x, z), z, prey.rotationYaw + 90, 0);
        setHealth(1);
        begin(DEATH, 2F);
        attack = DEATH;
    }

    /** Where the portal of the death scene stands. */
    Vec3d portal() { return getPositionVector().add(SandWormRig.turned(new Vec3d(150, 0, -163), rotationYaw)); }
    boolean portalOpen() { return state() == DEATH && dataManager.get(TIME) >= 5.4F; }

    void force(int next) {
        forced = next;
        if (attack != DEATH) rest(1);
    }

    private EntityPlayerMP prey() {
        EntityPlayer player = owner == null ? null : world.getPlayerEntityByUUID(owner);
        return player instanceof EntityPlayerMP ? (EntityPlayerMP) player : null;
    }

    @Override public void onUpdate() {
        super.onUpdate();
        motionX = motionY = motionZ = 0;
        renderYawOffset = rotationYawHead = rotationYaw;
        if (world.isRemote) {
            lastShownTime = shownState == state() ? shownTime : dataManager.get(TIME);
            shownTime = dataManager.get(TIME);
            // A held pose that loops back must not be shown running backwards.
            if (Math.abs(shownTime - lastShownTime) > .5F) lastShownTime = shownTime;
            shownState = state();
            Entity prey = world.getEntityByID(dataManager.get(PREY));
            if (breathing() && prey instanceof EntityPlayer && ((EntityPlayer) prey).isUser()) draw((EntityPlayer) prey);
            breathParticles(prey);
        } else {
            EntityPlayerMP prey = prey();
            if (prey == null || prey.dimension != dimension) {
                setDead();
                return;
            }
            bar.setPercent(Math.max(0, (getHealth() - 1) / (getMaxHealth() - 1)));
            if (attack == DEATH) clock(Math.min(8F, dataManager.get(TIME) + .05F));
            else think(prey);
        }
        placeParts();
    }

    private void placeParts() {
        SandWormRig rig = SandWormRig.worm();
        int state = state();
        boolean out = state != HIDDEN && state != HUNT;
        float[][] pose = out ? rig.pose(animation(), world.isRemote ? shownTime : dataManager.get(TIME)) : null;
        for (int i = 0; i < parts.length; i++) {
            MultiPartEntityPart part = parts[i];
            part.prevPosX = part.posX;
            part.prevPosY = part.posY;
            part.prevPosZ = part.posZ;
            Vec3d at = new Vec3d(posX, posY - 40, posZ);
            if (out) {
                int bone = rig.bone(partBones[i]);
                float[] origin = rig.bones[bone].origin;
                Vec3d point = rig.point(pose, bone, origin[0], origin[1] + 15, origin[2]);
                if (point.y > -8) at = getPositionVector().add(SandWormRig.turned(point, rotationYaw)).addVector(0, -2.75, 0);
            }
            part.setLocationAndAngles(at.x, at.y, at.z, 0, 0);
        }
    }

    /** The middle of the open mouth, in the world. */
    Vec3d mouth() {
        SandWormRig rig = SandWormRig.worm();
        float time = world.isRemote ? shownTime : dataManager.get(TIME);
        Vec3d point = rig.point(rig.pose(animation(), time), rig.bone("head"), 0, 350, 0);
        return getPositionVector().add(SandWormRig.turned(point, rotationYaw));
    }

    private static final double[] SHELTER = {1.2, .5};

    private RayTraceResult cover(EntityPlayer player, Vec3d mouth, double height) {
        Vec3d from = player.getPositionVector().addVector(0, height, 0);
        Vec3d way = new Vec3d(mouth.x - from.x, 0, mouth.z - from.z).normalize().scale(6);
        RayTraceResult hit = world.rayTraceBlocks(from, from.add(way), false, true, false);
        return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit : null;
    }

    /** Out of the draught while something solid stands towards the mouth, before the chest or before the legs. */
    private boolean sheltered(EntityPlayer player, Vec3d mouth) {
        for (double height : SHELTER) if (cover(player, mouth, height) != null) return true;
        return false;
    }
    /** Runs on the victim's own client, so that walking against the draught stays smooth. */
    private void draw(EntityPlayer player) {
        if (player.capabilities.isFlying || player.isSpectator()) return;
        Vec3d mouth = mouth(), way = mouth.subtract(player.getPositionVector());
        if (way.lengthSquared() > 38 * 38 || sheltered(player, mouth)) return;
        // It grows stronger the longer it lasts: at first one can walk away, near the end only cover helps.
        double strength = .055 + .06 * Math.min(1, Math.max(0, shownTime - 1.6F) / 3.4);
        Vec3d pull = new Vec3d(way.x, 0, way.z).normalize().scale(player.onGround ? strength : strength * .28);
        player.motionX += pull.x;
        player.motionZ += pull.z;
    }

    private void breathParticles(Entity prey) {
        if (!breathing() && !(state() == SPIT && shownTime > 1.8F && shownTime < 3.6F)) return;
        Vec3d mouth = mouth();
        Vec3d ahead = SandWormRig.turned(new Vec3d(0, 0, -16), rotationYaw);
        int sand = Block.getStateId(Blocks.SAND.getStateFromMeta(1));
        for (int i = 0; i < 12; i++) {
            double far = 2 + rand.nextDouble() * 18, wide = .6 + far * .17;
            double x = mouth.x + ahead.x * far + (rand.nextDouble() - .5) * wide * 2;
            double y = Math.max(posY + .1, mouth.y + (rand.nextDouble() - .6) * wide);
            double z = mouth.z + ahead.z * far + (rand.nextDouble() - .5) * wide * 2;
            // Sand is drawn in by the breath and blown out by the spray.
            double speed = breathing() ? -.55 : .9;
            world.spawnParticle(i % 3 == 0 ? EnumParticleTypes.CLOUD : EnumParticleTypes.BLOCK_DUST, x, y, z,
                    ahead.x * speed, 0, ahead.z * speed, sand);
        }
    }

    // ------------------------------------------------------------------ the mind

    private void clock(float time) { dataManager.set(TIME, time); }
    private float time() { return dataManager.get(TIME); }

    private void begin(int state, float time) {
        dataManager.set(STATE, state);
        clock(time);
        dataManager.set(BREATH, false);
        step = 0;
        landed = false;
    }

    /** Advances the clock and says whether it has just passed the given second. */
    private boolean passed(float second, float speed) {
        float before = time();
        clock(before + .05F * speed);
        return before < second && time() >= second;
    }

    private void rest(int ticks) {
        begin(HIDDEN, 0);
        attack = HIDDEN;
        wait = ticks;
        held = launched = false;
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        world.playSound(null, posX, posY + 4, posZ, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    private static double ground(double x, double z) {
        return PenaltyDimension.surface((int) Math.floor(x), (int) Math.floor(z)) + 1;
    }

    /** Comes to a spot so that the point {@code reach} ahead of the hole lies on the target. */
    private void lurk(Vec3d target, double reach) {
        float yaw = rand.nextFloat() * 360;
        double angle = Math.toRadians(yaw);
        double x = target.x + Math.sin(angle) * reach, z = target.z - Math.cos(angle) * reach;
        setPositionAndRotation(x, ground(x, z), z, yaw, 0);
    }

    private void face(Entity prey, float step) {
        float want = (float) Math.toDegrees(Math.atan2(-(prey.posX - posX), prey.posZ - posZ));
        float turn = net.minecraft.util.math.MathHelper.wrapDegrees(want - rotationYaw);
        rotationYaw += net.minecraft.util.math.MathHelper.clamp(turn, -step, step);
    }

    private Vec3d strikeSpot() { return getPositionVector().add(SandWormRig.turned(new Vec3d(0, 0, -223), rotationYaw)); }

    private static double flat(Entity entity, Vec3d spot) { return Math.hypot(entity.posX - spot.x, entity.posZ - spot.z); }

    private void sandBurst(Vec3d at, int count, double spread) {
        if (!(world instanceof WorldServer)) return;
        int sand = Block.getStateId(Blocks.SAND.getStateFromMeta(1));
        ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, at.x, at.y + .4, at.z, count, spread, 1.2, spread, .25, sand);
    }

    private void bite(EntityPlayerMP prey, float damage, double up, Vec3d from) {
        if (!prey.attackEntityFrom(DamageSource.causeMobDamage(this), damage)) return;
        Vec3d away = new Vec3d(prey.posX - from.x, 0, prey.posZ - from.z).normalize();
        prey.motionX = away.x * .8;
        prey.motionY = up;
        prey.motionZ = away.z * .8;
        prey.velocityChanged = true;
    }

    private void choose(EntityPlayerMP prey) {
        int[] order = {STALK, GRAB, INHALE, SLAM, STALK, SPIT, INHALE, GRAB};
        attack = turn == 0 && forced < 0 ? ROAR : forced >= 0 ? forced : order[(turn - 1) % order.length];
        forced = -1;
        turn++;
        held = launched = false;
        if (attack == STALK) {
            float yaw = rand.nextFloat() * 360;
            double x = prey.posX + Math.sin(Math.toRadians(yaw)) * 18, z = prey.posZ - Math.cos(Math.toRadians(yaw)) * 18;
            setPosition(x, ground(x, z), z);
            begin(HUNT, 0);
            return;
        }
        // The breath starts from further off: nine blocks stay between the mouth and its victim.
        double reach = attack == INHALE ? SandWormRig.turned(inhaleMouth(), 0).z + 9 : REACH;
        lurk(prey.getPositionVector(), reach);
        face(prey, 360);
        begin(EMERGE, .6F);
        sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 3F, .5F);
    }

    private static Vec3d inhaleMouth() {
        SandWormRig rig = SandWormRig.worm();
        return rig.point(rig.pose("inhale", 3), rig.bone("head"), 0, 350, 0);
    }

    private void think(EntityPlayerMP prey) {
        if (attack == HIDDEN) {
            if (--wait <= 0) choose(prey);
            return;
        }
        int state = state();
        if (state == EMERGE) {
            if (passed(.95F, 1)) {
                sandBurst(getPositionVector(), 150, 3);
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 2F, .5F);
                if (flat(prey, getPositionVector()) < 4) bite(prey, 9, 1, getPositionVector());
            }
            if (time() < 1) sandBurst(getPositionVector(), 12, 2.5);
            face(prey, 3);
            if (time() >= 3.8F) begin(attack, 0);
        } else if (state == HUNT) {
            Vec3d way = new Vec3d(prey.posX - posX, 0, prey.posZ - posZ);
            step++;
            if (step < 70 && way.lengthVector() > 1) {
                Vec3d next = getPositionVector().add(way.normalize().scale(.3));
                setPositionAndRotation(next.x, ground(next.x, next.z), next.z,
                        (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
                if (step % 10 == 0) sound(SoundEvents.BLOCK_GRAVEL_BREAK, 2.5F, .4F);
                clock(time() + .05F);
            } else {
                // The hump stops: a moment to get out of the way.
                if (!landed) {
                    landed = true;
                    hold = step + 18;
                    mark = getPositionVector();
                    sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1F, .4F);
                }
                sandBurst(mark, 14, 1.6);
                if (step >= hold) {
                    lurk(mark, REACH);
                    begin(STALK, 2.9F);
                }
            }
        } else if (state == STALK) {
            if (passed(3.3F, 1)) {
                sandBurst(mark, 170, 2.5);
                sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 3F, .7F);
                if (flat(prey, mark) < 4) {
                    bite(prey, 8, 1.35, mark);
                    prey.motionX *= .1;
                    prey.motionZ *= .1;
                    launched = true;
                }
            }
            if (launched && time() >= 4.6F && flat(prey, mark) < 6) {
                swallow(prey);
                return;
            }
            if (time() >= 6.9F) rest(40);
        } else if (state == GRAB) {
            grab(prey);
        } else if (state == SLAM) {
            if (time() < 1.2F) face(prey, 4);
            if (hold > 0) hold--;
            else if (passed(1.9F, 1)) {
                Vec3d spot = strikeSpot();
                boolean struck = flat(prey, spot) < 5;
                Vec3d line = spot.subtract(getPositionVector());
                for (double f = .35; f < 1; f += .13) {
                    Vec3d along = getPositionVector().add(line.scale(f));
                    sandBurst(along, 50, 2);
                    struck |= flat(prey, along) < 3.5;
                }
                sandBurst(spot, 130, 4);
                sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 3F, .5F);
                if (struck && prey.posY < spot.y + 4) bite(prey, 15, .9, getPositionVector());
                // It lies on the sand: the time to strike back.
                clock(2.4F);
                hold = 45;
            }
            if (time() >= 4.95F) begin(DIVE, 0);
        } else if (state == SPIT) {
            if (time() < 1.6F) face(prey, 5);
            else face(prey, 1);
            if (passed(1.75F, 1)) sound(SoundEvents.ENTITY_ENDERDRAGON_SHOOT, 3F, .5F);
            if (time() > 1.8F && time() < 3.6F) spray(prey);
            if (time() >= 4.95F) begin(DIVE, 0);
        } else if (state == INHALE) {
            inhale(prey);
        } else if (state == ROAR) {
            face(prey, 3);
            if (passed(1.35F, 1)) sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 4F, .4F);
            if (time() >= 4.45F) begin(DIVE, 0);
        } else if (state == DIVE) {
            if (passed(1.9F, 1.6F)) sound(SoundEvents.BLOCK_GRAVEL_BREAK, 3F, .3F);
            if (time() >= 5.4F) rest(30 + rand.nextInt(30));
        }
    }

    private void grab(EntityPlayerMP prey) {
        if (held) {
            clock(time() + .05F);
            Vec3d mouth = mouth();
            prey.connection.setPlayerLocation(mouth.x, mouth.y - 1, mouth.z, prey.rotationYaw, prey.rotationPitch);
            prey.fallDistance = 0;
            if (time() >= 4.3F) swallow(prey);
            return;
        }
        if (time() < 1.4F) face(prey, 4);
        if (hold > 0) {
            // The head is stuck in the sand after a miss.
            if (--hold == 0) clock(2.7F);
            return;
        }
        if (passed(2.05F, 1)) {
            Vec3d spot = strikeSpot();
            sandBurst(spot, 120, 3);
            sound(SoundEvents.ENTITY_GENERIC_EXPLODE, 2F, .7F);
            if (flat(prey, spot) < 4.5 && Math.abs(prey.posY - spot.y) < 5) {
                prey.attackEntityFrom(DamageSource.causeMobDamage(this), 9);
                held = prey.isEntityAlive();
            } else {
                clock(2.5F);
                hold = 50;
            }
        }
        if (time() >= 6.95F) begin(DIVE, 0);
    }

    private void spray(EntityPlayerMP prey) {
        Vec3d ahead = SandWormRig.turned(new Vec3d(0, 0, -16), rotationYaw);
        Vec3d way = new Vec3d(prey.posX - posX, 0, prey.posZ - posZ);
        if (way.lengthVector() > 34 || way.normalize().dotProduct(ahead) < .88 || sheltered(prey, mouth())) return;
        if (ticksExisted % 10 == 0) {
            prey.attackEntityFrom(DamageSource.causeMobDamage(this), 5);
            prey.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS, 60, 1));
            prey.motionX = ahead.x * .7;
            prey.motionZ = ahead.z * .7;
            prey.motionY = .25;
            prey.velocityChanged = true;
        }
    }

    private void inhale(EntityPlayerMP prey) {
        float t = time();
        if (t < 1.6F) {
            face(prey, 3);
            if (passed(1.2F, 1)) sound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 4F, .3F);
            return;
        }
        step++;
        // Eight seconds of breath: the clock runs round and round the open-mouthed part.
        if (step <= 160) {
            clock(t >= 4.8F ? 3F : t + .05F);
            dataManager.set(BREATH, true);
            face(prey, .6F);
            Vec3d mouth = mouth();
            if (step % 12 == 0) sound(SoundEvents.ITEM_ELYTRA_FLYING, 2F, .5F);
            if (step % 22 == 0) tear(prey, mouth);
            if (flat(prey, mouth) < 4.5 && prey.posY < mouth.y + 5) swallow(prey);
        } else {
            if (dataManager.get(BREATH)) {
                dataManager.set(BREATH, false);
                clock(6F);
            }
            clock(time() + .05F);
            if (time() >= 7.95F) begin(DIVE, 0);
        }
    }

    /**
     * The breath tears at the player's own cover, one block at a time. Earth and sand fly at once, all of them. Stone
     * and harder lose only the upper blocks: what stands before the legs holds, so a stone wall always saves.
     */
    private void tear(EntityPlayerMP prey, Vec3d mouth) {
        for (double height : SHELTER) {
            RayTraceResult hit = cover(prey, mouth, height);
            if (hit == null) continue;
            BlockPos pos = hit.getBlockPos();
            if (!PenaltyZone.placed(prey, pos)) continue;
            IBlockState state = world.getBlockState(pos);
            float hardness = state.getBlockHardness(world, pos);
            if (hardness >= 1 && height < 1) return;
            int chance = hardness < 1 ? 1 : hardness < 10 ? 2 : 12;
            ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                    12, .3, .3, .3, .2, Block.getStateId(state));
            if (hardness < 0 || rand.nextInt(chance) != 0) return;
            world.setBlockToAir(pos);
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BREAK, SoundCategory.BLOCKS, 1.5F, .6F);
            return;
        }
    }
    private void swallow(EntityPlayerMP prey) {
        sound(SoundEvents.ENTITY_PLAYER_BURP, 4F, .4F);
        PenaltyZone.swallow(prey);
    }

    @Override public void addTrackingPlayer(EntityPlayerMP player) {
        super.addTrackingPlayer(player);
        if (player.getUniqueID().equals(owner)) bar.addPlayer(player);
    }

    @Override public void removeTrackingPlayer(EntityPlayerMP player) {
        super.removeTrackingPlayer(player);
        bar.removePlayer(player);
    }

    @Override public void setDead() {
        super.setDead();
        for (EntityPlayerMP player : new java.util.ArrayList<>(bar.getPlayers())) bar.removePlayer(player);
    }

    @Override public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(20, 20, 20); }
}
