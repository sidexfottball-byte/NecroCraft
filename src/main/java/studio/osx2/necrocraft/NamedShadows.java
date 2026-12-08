package studio.osx2.necrocraft;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Shadows with names of their own: Fang from the boss of an A gate, Igris from the boss of an S gate, Bellion from his own
 * hall, which opens to a Monarch. Each wears an ordinary creature's body; a health modifier of zero marks it, because modifiers are both
 * saved with the entity and sent to the client.
 */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class NamedShadows {
    /** Tries at a named shadow after one gate. */
    public static final int ATTEMPTS = 3;
    /** True while Bellion's sweep strikes those who are not its chosen target. */
    static boolean sweeping;
    private static final String DASH = "NecroCraftShadowDash", SWEEP = "NecroCraftShadowSweep";

    private NamedShadows() {}

    private static UUID mark(ServantType type) {
        return new UUID(0x4e6563726f536861L, 0x646f770000000000L + type.ordinal());
    }

    @Nullable
    public static ServantType of(Entity entity) {
        if (!(entity instanceof EntityWitherSkeleton) && !(entity instanceof EntityHammerSpider)) return null;
        IAttributeInstance life = ((EntityLivingBase) entity).getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        for (ServantType type : new ServantType[]{ServantType.FANG, ServantType.IGRIS, ServantType.BELLION})
            if (life.getModifier(mark(type)) != null) return type;
        return null;
    }

    /** The body, the arms and the strength of a named shadow. Safe to call again on the same body. */
    static void dress(ServantType type, EntityLiving body) {
        IAttributeInstance life = body.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
        if (life.getModifier(mark(type)) == null) life.applyModifier(new AttributeModifier(mark(type), "named shadow", 0, 0));
        life.setBaseValue(type == ServantType.FANG ? 90 : type == ServantType.IGRIS ? 110 : 150);
        IAttributeInstance attack = body.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
        if (attack != null) attack.setBaseValue(type == ServantType.FANG ? 9 : type == ServantType.IGRIS ? 10 : 13);
        body.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.7);
        body.setHealth(body.getMaxHealth());
        if (type == ServantType.IGRIS) {
            wear(body, EntityEquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            armour(body, 0x7a1018);
        } else if (type == ServantType.BELLION) {
            wear(body, EntityEquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            armour(body, 0x34205c);
        }
    }

    private static void armour(EntityLiving body, int color) {
        EntityEquipmentSlot[] slots = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET};
        Item[] pieces = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = new ItemStack(pieces[i]);
            ((ItemArmor) pieces[i]).setColor(stack, color);
            wear(body, slots[i], stack);
        }
    }

    private static void wear(EntityLiving body, EntityEquipmentSlot slot, ItemStack stack) {
        body.setItemStackToSlot(slot, stack);
        body.setDropChance(slot, 0);
    }

    // ------------------------------------------------------------------------------------------------ getting them

    /** The shadow that the boss of a gate of this rank leaves behind, or null. */
    @Nullable
    static ServantType ofRank(int rank) {
        return rank == 4 ? ServantType.FANG : rank == 5 ? ServantType.IGRIS : null;
    }

    static int chance(ServantType type) { return type == ServantType.FANG ? 40 : 30; }

    /** After a gate is closed its master's shadow rises, unless it already serves this player. */
    static void offer(EntityPlayerMP player, int rank, BlockPos pos) {
        ServantType type = ofRank(rank);
        BestiaryProgress progress = BestiaryProgress.get(player);
        // Igris and Bellion leave their own bodies where they fall.
        if (type == null || type == ServantType.IGRIS || progress == null || progress.hasUnlocked(type.id)) return;
        ShadowExtraction.offerNamed(player, progress, type, pos.getX() + .5, pos.getY(), pos.getZ() + .5, false, player.rotationYaw + 180F);
        PenaltySystem.announce(player, "necrocraft.named.rises." + type.id.getResourcePath());
    }

    /** A defeated knight lies where he fell, and every player who fought nearby gets three tries to raise him. */
    static void fallen(EntityLiving knight, ServantType type) {
        for (EntityPlayerMP player : knight.world.getEntitiesWithinAABB(EntityPlayerMP.class, knight.getEntityBoundingBox().grow(48, 24, 48))) {
            BestiaryProgress progress = BestiaryProgress.get(player);
            if (progress == null || progress.hasUnlocked(type.id)) continue;
            ShadowExtraction.offerNamed(player, progress, type, knight.posX, knight.posY, knight.posZ, true, knight.rotationYaw);
            PenaltySystem.announce(player, "necrocraft.named.rises." + type.id.getResourcePath());
        }
    }

    // ------------------------------------------------------------------------------------------------ their gifts

    /** Called twice a second for a named shadow that is out. */
    static void tick(EntityPlayerMP owner, EntityLiving pet, ServantType type) {
        WorldServer world = (WorldServer) pet.world;
        world.spawnParticle(type == ServantType.IGRIS ? EnumParticleTypes.REDSTONE : EnumParticleTypes.SPELL_WITCH,
                pet.posX, pet.posY + pet.height * .5, pet.posZ, 6, pet.width * .35, pet.height * .35, pet.width * .35, 0D);
        if (type == ServantType.BELLION) {
            // The Grand Marshal leads: the other shadows near it hit harder and endure more.
            for (EntityLiving ally : Servants.servantsOf(owner)) {
                if (ally == pet || ally.world != world || ally.getDistanceSq(pet) > 16 * 16) continue;
                ally.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 40, 0));
                ally.addPotionEffect(new PotionEffect(MobEffects.RESISTANCE, 40, 0));
            }
        } else if (type == ServantType.IGRIS && !(pet instanceof EntityIgris)) {
            // A body raised before he had his own moves.
            dash(world, pet);
        }
    }

    /** Igris closes the distance to a far enemy in one step. */
    private static void dash(WorldServer world, EntityLiving pet) {
        EntityLivingBase target = pet.getAttackTarget();
        long now = world.getTotalWorldTime();
        if (target == null || !target.isEntityAlive() || pet.getEntityData().getLong(DASH) > now) return;
        double distance = pet.getDistanceSq(target);
        if (distance < 5 * 5 || distance > 16 * 16 || !pet.canEntityBeSeen(target)) return;
        double dx = pet.posX - target.posX, dz = pet.posZ - target.posZ, length = Math.max(.01, Math.sqrt(dx * dx + dz * dz));
        double x = target.posX + dx / length * 1.4, y = target.posY, z = target.posZ + dz / length * 1.4;
        if (!world.getBlockState(new BlockPos(x, y - .5, z)).getMaterial().blocksMovement()
                || !Servants.hasRoom(pet, world, pet.getEntityBoundingBox().offset(x - pet.posX, y - pet.posY, z - pet.posZ))) return;
        pet.getEntityData().setLong(DASH, now + 120);
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, pet.posX, pet.posY + 1, pet.posZ, 20, .3, .7, .3, .01D);
        pet.setPositionAndUpdate(x, y, z);
        world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, x, y + 1, z, 3, .4, .2, .4, 0D);
        world.playSound(null, x, y, z, SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.PLAYERS, .7F, .7F);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void strike(LivingHurtEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (target.world.isRemote || event.getAmount() <= 0 || source == null || source != event.getSource().getImmediateSource()) return;
        ServantType type = of(source);
        if (type == null || Servants.ownerOf(source) == null) return;
        EntityLiving shadow = (EntityLiving) source;
        WorldServer world = (WorldServer) target.world;
        if (type == ServantType.FANG) {
            target.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 60, 1));
            target.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 60, 0));
        } else if (type == ServantType.IGRIS) {
            shadow.heal(event.getAmount() * .2F);
        } else if (!(shadow instanceof EntityBellion) && shadow.getEntityData().getLong(SWEEP) != world.getTotalWorldTime()) {
            // The marker keeps the sweep from setting off another sweep.
            shadow.getEntityData().setLong(SWEEP, world.getTotalWorldTime());
            float splash = event.getAmount() * .5F;
            sweeping = true;
            try {
                for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class, target.getEntityBoundingBox().grow(3, 1, 3),
                        e -> e != target && e != shadow && e instanceof IMob && e.isEntityAlive() && Servants.ownerOf(e) == null))
                    near.attackEntityFrom(DamageSource.causeMobDamage(shadow), splash);
            } finally {
                sweeping = false;
            }
            world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, target.posX, target.posY + target.height * .5, target.posZ, 5, 1.2, .2, 1.2, 0D);
        }
    }
}
