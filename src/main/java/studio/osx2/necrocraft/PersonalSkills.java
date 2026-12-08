package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class PersonalSkills {
    private PersonalSkills() {}
    private static final ResourceLocation SKELETON = new ResourceLocation("minecraft", "skeleton");
    private static final String BLOOD = "NecroBloodUntil";
    private static final String BLOOD_OWNER = "NecroBloodCaster";

    static long clock(EntityPlayerMP p) { return p.getServerWorld().getMinecraftServer().getWorld(0).getTotalWorldTime(); }
    static int unlocked(BestiaryProgress p) {
        return p.personalUnlocked | PlayerStats.skillMask(p.system) | (p.hasUnlocked(RestorationCircle.CHALLENGE_MOB) ? PersonalSkill.CIRCLE.bit() : 0)
                | (p.hasUnlocked(SKELETON) ? PersonalSkill.BLOOD.bit() : 0);
    }
    static void unlock(EntityPlayerMP player, PersonalSkill skill) {
        BestiaryProgress p = BestiaryProgress.get(player);
        if (p != null && (unlocked(p) & skill.bit()) == 0) {
            p.personalUnlocked |= skill.bit();
            player.sendStatusMessage(new TextComponentTranslation("necrocraft.ritual.learned", new TextComponentTranslation(skill.nameKey())), skill!=PersonalSkill.VOID_SENSE);
            BestiaryProgressNetwork.sendProgress(player);
        }
    }
    static void tick(EntityPlayerMP player, BestiaryProgress p) {
        if (Servants.servantsOf(player).stream().filter(e -> e.isEntityAlive() && e.world == player.world).limit(2).count() == 2)
            unlock(player, PersonalSkill.EXCHANGE);
        if (p.domainUntil > clock(player) && p.domainWorld == player.world && player.ticksExisted % 10 == 0)
            ring(player.getServerWorld(), player.getPositionVector().addVector(0,.12,0), 6, 16, 1,.58,.16);
    }
    static void cast(EntityPlayerMP player, PersonalSkill skill, int movement) {
        if (skill == null || !player.isEntityAlive() || player.isSpectator()) return;
        BestiaryProgress p = BestiaryProgress.get(player);
        if (p == null) return;
        if ((unlocked(p) & skill.bit()) == 0) { tell(player,"locked_skill"); return; }
        if (skill == PersonalSkill.CIRCLE) { RestorationCircle.cast(player); return; }
        long now = clock(player), remaining = p.personalReady[skill.ordinal()] - now;
        if (remaining > 0) { tell(player,"wait", (remaining + 19) / 20); return; }
        if (p.mana() < skill.cost) { tell(player,"low_mana", skill.cost); return; }
        WorldServer world = player.getServerWorld();
        switch (skill) {
            case CLEANSE:
                if (player.isPotionActive(MobEffects.POISON)) player.removePotionEffect(MobEffects.POISON);
                else if (player.isPotionActive(SpiderQueenLoot.VENOM)) player.removePotionEffect(SpiderQueenLoot.VENOM);
                else if (player.isPotionActive(MobEffects.SLOWNESS)) player.removePotionEffect(MobEffects.SLOWNESS);
                else { tell(player,"no_effect"); return; }
                ring(world,player.getPositionVector().addVector(0,.15,0),1.25,20,1,.75,.26);
                BestiaryProgressNetwork.rune(world,skill,player.getPositionVector().addVector(0,.09,0),-1,28,1.25F,0);
                world.spawnParticle(EnumParticleTypes.SPELL, player.posX, player.posY+.65, player.posZ, 20,.4,.55,.4,.12);
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, player.posX, player.posY+.35, player.posZ, 13,.45,.25,.45,.03);
                break;
            case EXCHANGE:
                if (!exchange(player)) { tell(player,"no_exchange"); return; }
                break;
            case BLOOD: {
                Entity enemy = ServantSkills.aim(player, 12, e -> e instanceof EntityLiving && e instanceof IMob
                        && e.isEntityAlive() && Servants.ownerOf(e) == null && !(e instanceof EntityShadowDouble));
                if (enemy == null || enemy.getEntityData().getLong(BLOOD) > world.getTotalWorldTime()) { tell(player,"no_enemy"); return; }
                enemy.getEntityData().setLong(BLOOD, world.getTotalWorldTime()+100);
                enemy.getEntityData().setUniqueId(BLOOD_OWNER, player.getUniqueID());
                ring(world, enemy.getPositionVector().addVector(0,.8,0),Math.max(.8,enemy.width*.65),16,.92,.13,.17);
                BestiaryProgressNetwork.rune(world,skill,enemy.getPositionVector().addVector(0,.8,0),enemy.getEntityId(),100,Math.max(.8F,enemy.width*.65F),.8F);
                break;
            }
            case DOMAIN:
                if (Servants.servantsOf(player).stream().noneMatch(e -> e.world == world && e.isEntityAlive() && e.getDistanceSq(player) <= 36)) {
                    tell(player,"no_servant"); return;
                }
                p.domainUntil = now + 120; p.domainWorld = world;
                ring(world,player.getPositionVector().addVector(0,.12,0),6,32,1,.58,.16);
                BestiaryProgressNetwork.rune(world,skill,player.getPositionVector().addVector(0,.12,0),player.getEntityId(),120,6F,.12F);
                break;
            case SLASH: {
                Entity enemy = ServantSkills.aim(player, 6, e -> e instanceof EntitySpiderQueen && !e.isNonBoss());
                if (!(enemy instanceof EntitySpiderQueen) || !((EntitySpiderQueen) enemy).interruptPersonalAttack(player)) {
                    tell(player,"no_windup"); return;
                }
                world.spawnParticle(EnumParticleTypes.SWEEP_ATTACK, enemy.posX, enemy.posY+1.3, enemy.posZ, 4,.65,.3,.65,.01);
                ring(world,enemy.getPositionVector().addVector(0,.9,0),1.4,20,.58,.8,1);
                BestiaryProgressNetwork.rune(world,skill,enemy.getPositionVector().addVector(0,1,0),enemy.getEntityId(),22,1.65F,1F);
                break;
            }
            case DECOY:
                if (!EntityShadowDouble.place(player)) { tell(player,"no_decoy"); return; }
                break;
            case KNIFE: knife(player); break;
            case STEP:
                if (!step(player, movement)) { tell(player,"no_step"); return; }
                break;
            case VOID_SENSE: {
                EntitySpiderQueen hidden=world.getEntitiesWithinAABB(EntitySpiderQueen.class,player.getEntityBoundingBox().grow(28),
                        q -> q.ambushHidden() && q.partyContains(player) && q.combatant(player) && q.isEntityAlive()
                                && q.getDistanceSq(player)<=28*28).stream()
                        .min(java.util.Comparator.comparingDouble(q -> q.getDistanceSq(player))).orElse(null);
                if (hidden==null) { tell(player,"no_void_sense"); return; }
                BestiaryProgressNetwork.voidTrace(player,hidden);
                break;
            }
            default: return;
        }
        p.changeMana(-skill.cost);
        p.personalReady[skill.ordinal()] = now + 20L * skill.seconds;
        RitualSounds.play(world, player.getPositionVector(), skill);
        BestiaryProgressNetwork.sendProgress(player);
    }

    private static void knife(EntityPlayerMP p) {
        WorldServer w = p.getServerWorld();
        Vec3d start = p.getPositionEyes(1), direction = p.getLookVec(), end = start.add(direction.scale(18));
        RayTraceResult wall = w.rayTraceBlocks(start, end);
        if (wall != null) end = wall.hitVec;
        double best = start.squareDistanceTo(end);
        Entity target = null;
        Vec3d tip = end;
        for (Entity e : w.getEntitiesWithinAABBExcludingEntity(p, new AxisAlignedBB(start.x,start.y,start.z,end.x,end.y,end.z).grow(1))) {
            if (!e.canBeCollidedWith() || !e.isEntityAlive() || e instanceof EntityShadowDouble
                    || e instanceof net.minecraft.entity.player.EntityPlayer || Servants.ownerOf(e) != null) continue;
            AxisAlignedBB bounds = e.getEntityBoundingBox().grow(.08);
            RayTraceResult hit = bounds.calculateIntercept(start,end);
            Vec3d at = bounds.contains(start) ? start : hit == null ? null : hit.hitVec;
            if (at != null && start.squareDistanceTo(at) < best) {
                target = e; tip = at; best = start.squareDistanceTo(at);
            }
        }
        if (target instanceof EntityLivingBase && !(target instanceof net.minecraft.entity.player.EntityPlayer)
                && Servants.ownerOf(target) == null)
            target.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(p), 6F);
        for (double d = .35; d <= Math.sqrt(best); d += .32) {
            Vec3d at = start.add(direction.scale(d));
            w.spawnParticle(EnumParticleTypes.REDSTONE,at.x,at.y,at.z,0,.70,.26,.96,1);
        }
        w.spawnParticle(EnumParticleTypes.SPELL_WITCH,tip.x,tip.y,tip.z,7,.11,.11,.11,.035);
        BestiaryProgressNetwork.rune(w,PersonalSkill.KNIFE,start.add(direction.scale(.6)),-1,20,.65F,0);
    }

    private static boolean step(EntityPlayerMP p, int movement) {
        if (!p.onGround || p.isRiding() || p.isElytraFlying() || !QueenGrapple.available(p) || QueenVariantCombat.teleportLocked(p)) return false;
        Vec3d forward = Vec3d.fromPitchYaw(0,p.rotationYaw), left = new Vec3d(forward.z,0,-forward.x);
        int f = (movement & 1) - ((movement >>> 1) & 1), l = ((movement >>> 2) & 1) - ((movement >>> 3) & 1);
        Vec3d direction = f == 0 && l == 0 ? forward : forward.scale(f).add(left.scale(l)).normalize();
        WorldServer w = p.getServerWorld();
        Vec3d start = p.getPositionVector(), end = start;
        for (int i = 1; i <= 16; i++) {
            Vec3d next = start.add(direction.scale(i * .25));
            if (!safe(w,p,null,next)) break;
            end = next;
        }
        if (start.squareDistanceTo(end) < .25) return false;
        p.connection.setPlayerLocation(end.x,end.y,end.z,p.rotationYaw,p.rotationPitch);
        double length = start.distanceTo(end);
        for (double i = 0; i < length; i += .7) {
            Vec3d at = start.add(direction.scale(i));
            BestiaryProgressNetwork.rune(w,PersonalSkill.STEP,at,-1,19,.7F,0);
            w.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,at.x,at.y+.8,at.z,4,.19,.45,.19,.02);
        }
        return true;
    }

    private static boolean exchange(EntityPlayerMP p) {
        if (p.isRiding() || !QueenGrapple.available(p) || QueenVariantCombat.teleportLocked(p)) return false;
        WorldServer w=p.getServerWorld();
        Vec3d a=p.getPositionVector();
        Vec3d eyes=p.getPositionEyes(1),look=p.getLookVec();
        java.util.function.Predicate<EntityLiving> eligible=s -> s.world==w && s.isEntityAlive() && !s.isRiding()
                && !s.isBeingRidden() && w.getEntityByID(s.getEntityId())==s
                && safe(w,p,s,s.getPositionVector()) && safe(w,s,p,a);
        EntityLiving s=null,aimed=null;
        double nearest=Double.POSITIVE_INFINITY,nearestHit=Double.POSITIVE_INFINITY;
        for(EntityLiving candidate:Servants.servantsOf(p)) {
            if(!eligible.test(candidate)) continue;
            double distance=candidate.getDistanceSq(p);
            if(s==null || distance<nearest || distance==nearest && candidate.getUniqueID().compareTo(s.getUniqueID())<0) {
                s=candidate; nearest=distance;
            }
            // Intersect the servant's box, not the blocks between us. No long world ray trace.
            Vec3d end=eyes.add(look.scale(Math.sqrt(distance)+candidate.width+candidate.height+2));
            net.minecraft.util.math.RayTraceResult hit=candidate.getEntityBoundingBox().grow(.25).calculateIntercept(eyes,end);
            if(hit==null) continue;
            double hitDistance=hit.hitVec.squareDistanceTo(eyes);
            if(aimed==null || hitDistance<nearestHit || hitDistance==nearestHit && candidate.getUniqueID().compareTo(aimed.getUniqueID())<0) {
                aimed=candidate; nearestHit=hitDistance;
            }
        }
        if(aimed!=null) s=aimed;
        if(s==null) return false;
        Vec3d b=s.getPositionVector();
        p.connection.setPlayerLocation(b.x,b.y,b.z,p.rotationYaw,p.rotationPitch);
        s.setPositionAndUpdate(a.x,a.y,a.z);
        ServantAi.holdAfterExchange(s);
        p.fallDistance=s.fallDistance=0;
        for (Vec3d v:new Vec3d[]{a,b}) {
            BestiaryProgressNetwork.rune(w,PersonalSkill.EXCHANGE,v.addVector(0,.08,0),-1,30,1.14F,0);
            ring(w,v.addVector(0,.1,0),1,16,.65,.28,.95);
            w.spawnParticle(EnumParticleTypes.PORTAL,v.x,v.y+.8,v.z,28,.52,.72,.52,.35);
        }
        return true;
    }
    static boolean safe(WorldServer w, Entity e, Entity ignored, Vec3d point) {
        AxisAlignedBB box=e.getEntityBoundingBox().offset(point.x-e.posX,point.y-e.posY,point.z-e.posZ).shrink(.01);
        BlockPos ground=new BlockPos(point.addVector(0,-.15,0));
        if (!w.getWorldBorder().contains(ground) || !w.isAreaLoaded(new BlockPos(box.minX,box.minY,box.minZ),new BlockPos(box.maxX,box.maxY,box.maxZ),false)
                || w.collidesWithAnyBlock(box) || w.containsAnyLiquid(box) || w.getCollisionBoxes(e,box.offset(0,-.2,0)).isEmpty()) return false;
        for (BlockPos pos : BlockPos.getAllInBox(new BlockPos(box.minX,box.minY-.2,box.minZ), new BlockPos(box.maxX,box.maxY,box.maxZ))) {
            net.minecraft.block.Block block = w.getBlockState(pos).getBlock();
            if (block == Blocks.FIRE || block == Blocks.MAGMA || block == Blocks.CACTUS || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA) return false;
        }
        return w.getEntitiesWithinAABBExcludingEntity(e,box).stream().noneMatch(other -> other != ignored && other instanceof EntityLivingBase && other.isEntityAlive());
    }

    @SubscribeEvent
    public static void timingTrial(AttackEntityEvent event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP) || !(event.getTarget() instanceof EntitySpiderQueen)) return;
        EntityPlayerMP p = (EntityPlayerMP) event.getEntityPlayer();
        EntitySpiderQueen queen = (EntitySpiderQueen) event.getTarget();
        BestiaryProgress data = BestiaryProgress.get(p);
        if (data == null || !queen.ritualParticipant(p) || !queen.personalWindow() || !p.canEntityBeSeen(queen) || p.getDistanceSq(queen) > 36) return;
        int distinct = 0;
        java.util.Map<ResourceLocation,Integer> counts = data.snapshot();
        for (QueenVariant v : QueenVariant.values()) if (counts.getOrDefault(v.soulId,0) > 0) distinct++;
        if (distinct >= 2) unlock(p,PersonalSkill.SLASH);
    }

    @SubscribeEvent
    public static void damage(LivingHurtEvent event) {
        Entity source = event.getSource().getTrueSource();
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote || !(source instanceof EntityLiving)) return;
        Entity immediate = event.getSource().getImmediateSource();
        java.util.UUID protectedOwner = victim instanceof EntityPlayerMP ? victim.getUniqueID() : Servants.ownerOf(victim);
        if (source.getEntityData().getLong(BLOOD) > victim.world.getTotalWorldTime()
                && protectedOwner != null && protectedOwner.equals(source.getEntityData().getUniqueId(BLOOD_OWNER)))
            event.setAmount(event.getAmount() * (source.isNonBoss() ? .85F : .95F));
        if (immediate != source || !"mob".equals(event.getSource().damageType) || source instanceof EntitySpiderQueen) return;
        java.util.UUID id=Servants.ownerOf(source);
        if (id == null) return;
        EntityPlayerMP owner=((WorldServer) victim.world).getMinecraftServer().getPlayerList().getPlayerByUUID(id);
        if (owner == null || !owner.isEntityAlive() || owner.world != victim.world || source.getDistanceSq(owner)>36) return;
        BestiaryProgress p=BestiaryProgress.get(owner);
        if (p != null && p.domainWorld == owner.world && p.domainUntil > clock(owner)) event.setAmount(event.getAmount()*1.10F);
    }
    static void ring(WorldServer world, Vec3d p, double radius, int n, double r, double g, double b) {
        for (int i=0;i<n;i++) {
            double a=2*Math.PI*i/n;
            world.spawnParticle(EnumParticleTypes.REDSTONE,p.x+radius*Math.cos(a),p.y,p.z+radius*Math.sin(a),0,r,g,b,1);
        }
    }
    private static void tell(EntityPlayerMP player,String key,Object... args) {
        player.sendStatusMessage(new TextComponentTranslation("necrocraft.ritual."+key,args),true);
    }
}
