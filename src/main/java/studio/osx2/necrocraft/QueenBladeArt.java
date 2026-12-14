package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.*;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;

/** Authoritative monster-only casts. Only geometry travels over the wire. */
public final class QueenBladeArt {
    private static final String SHELL = "necrocraft.scarletShellUntil";
    private static final SimpleNetworkWrapper NET = NetworkRegistry.INSTANCE.newSimpleChannel("nc_queen_art");
    public static volatile Consumer<Flash> draw;
    private static boolean ready;

    static void register() {
        if (!ready) {
            NET.registerMessage(Receiver.class, Flash.class, 0, Side.CLIENT);
            ready = true;
        }
    }

    static int cooldown(QueenVariant v) {
        switch (v) {
            case CRIMSON: return 9;
            case PLAGUE: return 12;
            case VOID: return 8;
            default: return 10;
        }
    }

    private static boolean enemy(EntityPlayer p, EntityLivingBase t) {
        return t instanceof IMob && !(t instanceof EntityMercenary) && t.world == p.world
            && ServantAi.isAttackable(t) && !p.isOnSameTeam(t) && !t.isOnSameTeam(p)
            && p.canEntityBeSeen(t);
    }

    private static Vec3d center(Entity e) {
        return e.getPositionVector().addVector(0, e.height * .55, 0);
    }

    static void guard(LivingHurtEvent e) {
        if (!(e.getEntityLiving() instanceof EntityPlayer) || e.getSource().isUnblockable()) return;
        EntityPlayer p = (EntityPlayer)e.getEntityLiving();
        Entity attacker = e.getSource().getTrueSource();
        long left = p.getEntityData().getLong(SHELL) - p.world.getTotalWorldTime();
        if (left <= 0 || left > 60 || !(attacker instanceof EntityLivingBase)
                || !enemy(p, (EntityLivingBase)attacker) || attacker.getDistanceSq(p) > 16*16) return;
        p.getEntityData().removeTag(SHELL);
        e.setAmount(e.getAmount() * .30f);
        flash(p, 4, center(p), center(attacker));
        attacker.attackEntityFrom(DamageSource.causePlayerDamage(p), 6f);
    }

    static boolean cast(EntityPlayer p, QueenVariant v) {
        if (!(p.world instanceof WorldServer) || !p.isEntityAlive() || p.isSpectator()) return false;
        Vec3d start = p.getPositionEyes(1f), axis = p.getLookVec();
        if (v == QueenVariant.CRIMSON) {
            p.getEntityData().setLong(SHELL, p.world.getTotalWorldTime() + 60);
            flash(p, 0, center(p), axis);
            return true;
        }
        Vec3d end = start.add(axis.scale(v == QueenVariant.VOID ? 5 : 7));
        RayTraceResult wall = p.world.rayTraceBlocks(start, end, false, true, false);
        if (wall != null) end = wall.hitVec.subtract(axis.scale(.1));
        final Vec3d focus = v == QueenVariant.VOID ? end : center(p);
        if (v == QueenVariant.VOID && start.distanceTo(end) < 1) return false;
        if (v == QueenVariant.VOID) flash(p, 2, focus, axis);
        if (v == QueenVariant.ABYSS) flash(p, 3, start, end);
        List<EntityLivingBase> mobs = p.world.getEntitiesWithinAABB(EntityLivingBase.class,
            p.getEntityBoundingBox().grow(10), t -> enemy(p,t));
        mobs.sort(Comparator.comparingDouble(t -> center(t).squareDistanceTo(focus)));
        int hits = 0;
        for (EntityLivingBase t : mobs) {
            Vec3d mid = center(t);
            if (v == QueenVariant.ABYSS) {
                AxisAlignedBB box = t.getEntityBoundingBox().grow(.48);
                if (!box.contains(start) && box.calculateIntercept(start, end) == null) continue;
                t.attackEntityFrom(DamageSource.causePlayerDamage(p), t.getHealth()*3 <= t.getMaxHealth() ? 12 : 6);
            } else if (mid.squareDistanceTo(focus) <= 16) {
                if (v == QueenVariant.PLAGUE) {
                    if (t.attackEntityFrom(DamageSource.causePlayerDamage(p), 4)) {
                        flash(p, 1, mid, focus);
                        if (++hits == 4) break;
                    }
                } else if (p.world.rayTraceBlocks(mid, focus, false, true, false) == null
                        && t.attackEntityFrom(DamageSource.causePlayerDamage(p), 3) && t.isEntityAlive()) {
                    Vec3d delta = focus.subtract(mid);
                    double k = Math.min(.38, 1.15 / Math.max(.01,delta.lengthVector()));
                    t.motionX = delta.x*k;
                    t.motionZ = delta.z*k;
                    t.motionY = MathHelper.clamp(delta.y*k, -.3, .32);
                    t.velocityChanged = true;
                }
            }
        }
        if (v == QueenVariant.PLAGUE) {
            if (hits == 0) return false;
            p.heal(hits);
        }
        return true;
    }

    private static void flash(EntityPlayer p, int kind, Vec3d a, Vec3d b) {
        Flash f = new Flash();
        f.dim = p.dimension; f.kind = kind; f.a = a; f.b = b; f.owner = p.getEntityId();
        NET.sendToAllAround(f,new NetworkRegistry.TargetPoint(p.dimension,p.posX,p.posY,p.posZ,56));
    }

    public static final class Flash implements IMessage {
        public int dim, kind, owner;
        public Vec3d a,b;
        public void toBytes(ByteBuf out) {
            out.writeInt(dim).writeByte(kind).writeInt(owner);
            out.writeDouble(a.x).writeDouble(a.y).writeDouble(a.z);
            out.writeDouble(b.x).writeDouble(b.y).writeDouble(b.z);
        }
        public void fromBytes(ByteBuf in) {
            dim=in.readInt(); kind=in.readUnsignedByte(); owner=in.readInt();
            a=new Vec3d(in.readDouble(),in.readDouble(),in.readDouble());
            b=new Vec3d(in.readDouble(),in.readDouble(),in.readDouble());
        }
    }

    public static final class Receiver implements IMessageHandler<Flash,IMessage> {
        public IMessage onMessage(Flash msg, MessageContext ctx) {
            Consumer<Flash> consumer=draw;
            if (consumer!=null) consumer.accept(msg);
            return null;
        }
    }
}
