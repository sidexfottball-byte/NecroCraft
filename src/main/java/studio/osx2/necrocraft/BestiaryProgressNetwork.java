package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.client.BestiaryClient;
import studio.osx2.necrocraft.client.FungalMarks;
import studio.osx2.necrocraft.client.RitualRunes;
import studio.osx2.necrocraft.client.LairMusic;
import studio.osx2.necrocraft.client.ParrotScoutCamera;
import studio.osx2.necrocraft.client.QueenGripOverlay;
import studio.osx2.necrocraft.client.PuzzleNotice;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class BestiaryProgressNetwork {
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID);
    private static final QueenVariant[] QUEEN_VARIANTS = QueenVariant.values();

    private BestiaryProgressNetwork() {}

    static void register() {
        CHANNEL.registerMessage(RequestHandler.class, Request.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ProgressHandler.class, Progress.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(ArmyActionHandler.class, ArmyAction.class, 2, Side.SERVER);
        CHANNEL.registerMessage(RankUpgradeHandler.class, RankUpgrade.class, 3, Side.SERVER);
        CHANNEL.registerMessage(DecoyRequestHandler.class, DecoyRequest.class, 4, Side.SERVER);
        CHANNEL.registerMessage(EatGoldenEggHandler.class, EatGoldenEgg.class, 5, Side.SERVER);
        CHANNEL.registerMessage(GoldenEggStateHandler.class, GoldenEggState.class, 6, Side.CLIENT);
        CHANNEL.registerMessage(ParachuteStateHandler.class, ParachuteState.class, 7, Side.CLIENT);
        CHANNEL.registerMessage(RopeArrowRequestHandler.class, RopeArrowRequest.class, 8, Side.SERVER);
        CHANNEL.registerMessage(ZombieCommandHandler.class, ZombieCommand.class, 9, Side.SERVER);
        CHANNEL.registerMessage(SpiderCommandHandler.class, SpiderCommand.class, 10, Side.SERVER);
        CHANNEL.registerMessage(CowCommandHandler.class, CowCommand.class, 11, Side.SERVER);
        CHANNEL.registerMessage(SheepCommandHandler.class, SheepCommand.class, 12, Side.SERVER);
        CHANNEL.registerMessage(PigCommandHandler.class, PigCommand.class, 13, Side.SERVER);
        CHANNEL.registerMessage(MooshroomCommandHandler.class, MooshroomCommand.class, 14, Side.SERVER);
        CHANNEL.registerMessage(FungalMarksHandler.class, FungalMarksState.class, 15, Side.CLIENT);
        CHANNEL.registerMessage(CreeperCommandHandler.class, CreeperCommand.class, 16, Side.SERVER);
        CHANNEL.registerMessage(ArmyMenuQueryHandler.class, ArmyMenuQuery.class, 17, Side.SERVER);
        CHANNEL.registerMessage(ArmyMenuResultHandler.class, ArmyMenuResult.class, 18, Side.CLIENT);
        CHANNEL.registerMessage(RecallOneHandler.class, RecallOne.class, 19, Side.SERVER);
        CHANNEL.registerMessage(TameQueenHandler.class, TameQueen.class, 20, Side.SERVER);
        CHANNEL.registerMessage(BuyPlayerUpgradeHandler.class, BuyPlayerUpgrade.class, 21, Side.SERVER);
        CHANNEL.registerMessage(LairSceneHandler.class, LairSceneMessage.class, 22, Side.CLIENT);
        CHANNEL.registerMessage(CaveCommandHandler.class, CaveCommand.class, 23, Side.SERVER);
        CHANNEL.registerMessage(ParrotCommandHandler.class, ParrotCommand.class, 24, Side.SERVER);
        CHANNEL.registerMessage(ParrotScoutHandler.class, ParrotScout.class, 25, Side.CLIENT);
        CHANNEL.registerMessage(QueenGripHandler.class, QueenGrip.class, 26, Side.CLIENT);
        CHANNEL.registerMessage(QueenGripClickHandler.class, QueenGripClick.class, 27, Side.SERVER);
        CHANNEL.registerMessage(CastRitualHandler.class, CastRitual.class, 28, Side.SERVER);
        CHANNEL.registerMessage(RuneHandler.class, RuneEffect.class, 29, Side.CLIENT);
        CHANNEL.registerMessage(ExchangeStateHandler.class, ExchangeMessage.class, 30, Side.CLIENT);
        CHANNEL.registerMessage(ExchangeActionHandler.class, ExchangeAction.class, 31, Side.SERVER);
        CHANNEL.registerMessage(SummonShortcutHandler.class, SummonShortcut.class, 32, Side.SERVER);
        CHANNEL.registerMessage(PetActionHandler.class,PetMessage.class,33,Side.SERVER);
        CHANNEL.registerMessage(PetStateHandler.class,PetState.class,34,Side.CLIENT);
        CHANNEL.registerMessage(SquadSnapshotHandler.class,SquadSnapshot.class,35,Side.CLIENT);
        CHANNEL.registerMessage(SquadOrderHandler.class,SquadOrder.class,36,Side.SERVER);
        CHANNEL.registerMessage(HarpoonHandler.class,HarpoonVisual.class,37,Side.CLIENT);
        CHANNEL.registerMessage(SquadControlHandler.class,SquadControl.class,38,Side.SERVER);
        CHANNEL.registerMessage(HarpoonUseHandler.class,HarpoonUse.class,39,Side.SERVER);
        CHANNEL.registerMessage(PuzzleHintHandler.class,PuzzleHint.class,40,Side.CLIENT);
        CHANNEL.registerMessage(ArenaPowerHandler.class,ArenaPower.class,41,Side.CLIENT);
        CHANNEL.registerMessage(GreySpiderImpact.Handler.class,GreySpiderImpact.class,42,Side.CLIENT);
        CHANNEL.registerMessage(SystemStateHandler.class,SystemState.class,43,Side.CLIENT);
        CHANNEL.registerMessage(SystemActionHandler.class,SystemAction.class,44,Side.SERVER);
    }

    static void puzzleHint(EntityPlayerMP player, String puzzle, boolean plague) {
        PuzzleHint message=new PuzzleHint();
        message.puzzle=puzzle;
        message.plague=plague;
        CHANNEL.sendTo(message,player);
    }

    public static final class PuzzleHint implements IMessage {
        String puzzle;
        boolean plague;
        @Override public void toBytes(ByteBuf b) { ByteBufUtils.writeUTF8String(b,puzzle); b.writeBoolean(plague); }
        @Override public void fromBytes(ByteBuf b) { puzzle=ByteBufUtils.readUTF8String(b); plague=b.readBoolean(); }
    }

    public static final class PuzzleHintHandler implements IMessageHandler<PuzzleHint,IMessage> {
        @Override public IMessage onMessage(PuzzleHint message, MessageContext ctx) {
            if (message.puzzle.matches("pump|gallery|ossuary|overflow|boulder|power|generator_defense|abyss_mirrors|abyss_seals|abyss_lamps")) {
                PuzzleNotice.receive(ctx.netHandler,message.puzzle,message.plague);
            }
            return null;
        }
    }

    static void greySpiderImpact(GreySpiderImpact message,int dimension,Vec3d point) {
        CHANNEL.sendToAllAround(message,new NetworkRegistry.TargetPoint(dimension,point.x,point.y,point.z,42));
    }

    static void arenaPower(EntityPlayerMP player,net.minecraft.util.math.BlockPos target) {
        ArenaPower message=new ArenaPower();
        message.target=target;
        CHANNEL.sendTo(message,player);
    }

    static void arenaQuake(EntityPlayerMP player) {
        ArenaPower message = new ArenaPower();
        message.quake = true;
        CHANNEL.sendTo(message, player);
    }

    public static final class ArenaPower implements IMessage {
        net.minecraft.util.math.BlockPos target;
        boolean quake;
        @Override public void toBytes(ByteBuf b) {
            b.writeBoolean(target!=null);
            if (target!=null) b.writeLong(target.toLong());
            b.writeBoolean(quake);
        }
        @Override public void fromBytes(ByteBuf b) {
            target=b.readBoolean()?net.minecraft.util.math.BlockPos.fromLong(b.readLong()):null;
            quake=b.isReadable() && b.readBoolean();
        }
    }

    public static final class ArenaPowerHandler implements IMessageHandler<ArenaPower,IMessage> {
        @Override public IMessage onMessage(ArenaPower message,MessageContext ctx) {
            if (message.quake) PuzzleNotice.arenaQuake(ctx.netHandler);
            else PuzzleNotice.arenaPower(ctx.netHandler,message.target);
            return null;
        }
    }

    static void harpoon(EntityPlayerMP player,net.minecraft.util.EnumHand hand,Vec3d contact,int flight,int duration,
                        Vec3d start,Vec3d goal,boolean climb) {
        HarpoonVisual m=new HarpoonVisual();
        m.id=player.getEntityId(); m.dimension=player.dimension; m.hand=hand.ordinal(); m.contact=contact; m.flight=flight; m.duration=duration;
        m.start=start; m.goal=goal; m.climb=climb;
        CHANNEL.sendToAllTracking(m,player);
        CHANNEL.sendTo(m,player);
    }

    public static final class HarpoonVisual implements IMessage {
        int id,dimension,hand,flight,duration;
        Vec3d contact,start,goal;
        boolean climb;
        @Override public void toBytes(ByteBuf b) {
            b.writeInt(id).writeInt(dimension).writeByte(hand).writeByte(flight);
            b.writeDouble(contact.x).writeDouble(contact.y).writeDouble(contact.z).writeInt(duration);
            if (start!=null && goal!=null) {
                b.writeDouble(start.x).writeDouble(start.y).writeDouble(start.z);
                b.writeDouble(goal.x).writeDouble(goal.y).writeDouble(goal.z).writeBoolean(climb);
            }
        }
        @Override public void fromBytes(ByteBuf b) {
            id=b.readInt(); dimension=b.readInt(); hand=b.readUnsignedByte(); flight=b.readUnsignedByte();
            contact=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            duration=b.readableBytes()>=4 ? b.readInt() : PlagueHarpoon.TICKS;
            if (b.readableBytes()>=49) {
                start=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
                goal=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
                climb=b.readBoolean();
            }
        }
    }

    public static final class HarpoonHandler implements IMessageHandler<HarpoonVisual,IMessage> {
        @Override public IMessage onMessage(HarpoonVisual m,MessageContext ctx) {
            if (m.hand<2 && m.flight<=5 && m.duration>=0 && finite(m.contact)
                    && (m.start==null || finite(m.start) && finite(m.goal)))
                studio.osx2.necrocraft.client.HarpoonClient.receive(ctx.netHandler,m.id,m.dimension,m.hand,m.contact,m.flight,
                        m.duration,m.start,m.goal,m.climb);
            return null;
        }

        private static boolean finite(Vec3d point) {
            return Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
        }
    }

    public static void requestHarpoon(net.minecraft.util.EnumHand hand) {
        HarpoonUse message=new HarpoonUse();
        message.hand=hand.ordinal();
        CHANNEL.sendToServer(message);
    }

    public static final class HarpoonUse implements IMessage {
        int hand=-1;
        @Override public void toBytes(ByteBuf b) { b.writeByte(hand); }
        @Override public void fromBytes(ByteBuf b) { if (b.readableBytes()==1) hand=b.readUnsignedByte(); }
    }

    public static final class HarpoonUseHandler implements IMessageHandler<HarpoonUse,IMessage> {
        @Override public IMessage onMessage(HarpoonUse m,MessageContext ctx) {
            if (m.hand>=0 && m.hand<2) onServer(ctx,p->PlagueHarpoon.fire(p,net.minecraft.util.EnumHand.values()[m.hand]));
            return null;
        }
    }

    static void sendSquad(EntityPlayerMP owner,java.util.List<SquadStatus.Entry> entries) {
        SquadSnapshot msg=new SquadSnapshot();
        msg.dimension=owner.dimension;
        msg.protection=PetSafety.enabled(owner);
        msg.entries=entries.toArray(new SquadStatus.Entry[0]);
        CHANNEL.sendTo(msg,owner);
    }
    public static void squadOrder(UUID id,int action) {
        SquadOrder msg=new SquadOrder();msg.id=id;msg.action=action;CHANNEL.sendToServer(msg);
    }
    public static final class SquadSnapshot implements IMessage {
        private static final int ROW_BYTES=29;
        int dimension;
        boolean protection;
        SquadStatus.Entry[] entries;
        @Override public void toBytes(ByteBuf b) {
            b.writeInt(dimension);b.writeBoolean(protection);b.writeByte(entries.length);
            for(SquadStatus.Entry e:entries) {
                b.writeLong(e.id.getMostSignificantBits());b.writeLong(e.id.getLeastSignificantBits());
                b.writeByte(e.type);b.writeByte(e.order);b.writeByte(e.flags);b.writeShort(e.distance);
                b.writeFloat(e.health);b.writeFloat(e.maxHealth);
            }
        }
        @Override public void fromBytes(ByteBuf b) {
            if(b.readableBytes()<6) return;
            dimension=b.readInt();protection=b.readBoolean();int count=b.readUnsignedByte();
            if(count>SquadRules.LIMIT || b.readableBytes()!=count*ROW_BYTES) return;
            SquadStatus.Entry[] next=new SquadStatus.Entry[count];
            java.util.Set<UUID> ids=new java.util.HashSet<>();
            for(int i=0;i<count;i++) {
                UUID id=new UUID(b.readLong(),b.readLong());
                int type=b.readUnsignedByte(),order=b.readUnsignedByte(),flags=b.readUnsignedByte(),distance=b.readUnsignedShort();
                float hp=b.readFloat(),max=b.readFloat();
                if(!ids.add(id) || type>ServantType.values().length || order>PetOrders.PASSIVE || (flags&~15)!=0
                        || !Float.isFinite(hp) || !Float.isFinite(max) || hp<0 || max<0) return;
                next[i]=new SquadStatus.Entry(id,type,order,flags,distance,hp,max);
            }
            entries=next;
        }
    }
    public static final class SquadSnapshotHandler implements IMessageHandler<SquadSnapshot,IMessage> {
        @Override public IMessage onMessage(SquadSnapshot m,MessageContext ctx) {
            if(m.entries!=null) studio.osx2.necrocraft.client.SquadClient.receive(ctx.netHandler,m.dimension,m.protection,m.entries);
            return null;
        }
    }
    public static final class SquadOrder implements IMessage {
        UUID id;
        int action;
        @Override public void toBytes(ByteBuf b) {b.writeLong(id.getMostSignificantBits());b.writeLong(id.getLeastSignificantBits());b.writeByte(action);}
        @Override public void fromBytes(ByteBuf b) {
            if(b.readableBytes()==17) {id=new UUID(b.readLong(),b.readLong());action=b.readUnsignedByte();}
        }
    }
    public static final class SquadOrderHandler implements IMessageHandler<SquadOrder,IMessage> {
        @Override public IMessage onMessage(SquadOrder m,MessageContext ctx) {
            if(m.id!=null && m.action<=PetOrders.RECALL) onServer(ctx,p->SquadStatus.order(p,m.id,m.action));
            return null;
        }
    }

    public static void callSquad() { squadControl(0); }
    public static void setPetProtection(boolean enabled) { squadControl(enabled?2:1); }
    private static void squadControl(int action) {
        SquadControl msg=new SquadControl();msg.action=action;CHANNEL.sendToServer(msg);
    }
    public static final class SquadControl implements IMessage {
        int action=-1;
        @Override public void toBytes(ByteBuf b) {b.writeByte(action);}
        @Override public void fromBytes(ByteBuf b) {if(b.readableBytes()==1) action=b.readUnsignedByte();}
    }
    public static final class SquadControlHandler implements IMessageHandler<SquadControl,IMessage> {
        @Override public IMessage onMessage(SquadControl m,MessageContext ctx) {
            if(m.action==0) onServer(ctx,Servants::callArmy);
            else if(m.action==1 || m.action==2) onServer(ctx,p->PetSafety.set(p,m.action==2));
            return null;
        }
    }

    public static void petAction(int id,UUID uuid,int command,int slot) { CHANNEL.sendToServer(new PetMessage(id,uuid,command,slot)); }
    static void petState(EntityPlayerMP owner,EntityLiving pet,boolean open,int order,boolean auto,int mask) {
        CHANNEL.sendTo(new PetState(pet.getEntityId(),pet.getUniqueID(),order,mask|(open?512:0)|(auto?1024:0)),owner);
    }
    public static class PetMessage implements IMessage {
        int id,action,data; UUID uuid;
        public PetMessage() {}
        PetMessage(int id,UUID uuid,int action,int data) {this.id=id;this.uuid=uuid;this.action=action;this.data=data;}
        @Override public void toBytes(ByteBuf b) {b.writeInt(id);b.writeLong(uuid.getMostSignificantBits());b.writeLong(uuid.getLeastSignificantBits());b.writeByte(action);b.writeShort(data);}
        @Override public void fromBytes(ByteBuf b) {id=b.readInt();uuid=new UUID(b.readLong(),b.readLong());action=b.readUnsignedByte();data=b.readUnsignedShort();}
    }
    public static final class PetState extends PetMessage {
        public PetState() {}
        PetState(int id,UUID uuid,int action,int data) {super(id,uuid,action,data);}
    }
    public static final class PetActionHandler implements IMessageHandler<PetMessage,IMessage> {
        @Override public IMessage onMessage(PetMessage m,MessageContext ctx) {onServer(ctx,p->PetOrders.act(p,m.id,m.uuid,m.action,m.data));return null;}
    }
    public static final class PetStateHandler implements IMessageHandler<PetState,IMessage> {
        @Override public IMessage onMessage(PetState m,MessageContext ctx) {
            studio.osx2.necrocraft.client.PetCommandScreen.receive(ctx.netHandler,m.id,m.uuid,m.action,m.data);return null;
        }
    }

    static void exchangeState(EntityPlayerMP p,long token,int state) { CHANNEL.sendTo(new ExchangeMessage(token,state),p); }
    public static void exchangeAction(long token,int choice) { CHANNEL.sendToServer(new ExchangeAction(token,choice)); }
    public static class ExchangeMessage implements IMessage {
        long token; int value;
        public ExchangeMessage() {}
        ExchangeMessage(long token,int value) { this.token=token; this.value=value; }
        @Override public void toBytes(ByteBuf b) { b.writeLong(token); b.writeByte(value); }
        @Override public void fromBytes(ByteBuf b) { token=b.readLong(); value=b.readUnsignedByte(); }
    }
    public static final class ExchangeAction extends ExchangeMessage {
        public ExchangeAction() {}
        ExchangeAction(long token,int value) { super(token,value); }
    }
    public static final class ExchangeStateHandler implements IMessageHandler<ExchangeMessage,IMessage> {
        @Override public IMessage onMessage(ExchangeMessage m,MessageContext ctx) {
            studio.osx2.necrocraft.client.ExchangeScreen.receive(ctx.netHandler,m.token,m.value);
            return null;
        }
    }
    public static final class ExchangeActionHandler implements IMessageHandler<ExchangeAction,IMessage> {
        @Override public IMessage onMessage(ExchangeAction m,MessageContext ctx) {
            if(m.value<EquivalentExchange.CHOICES || m.value==EquivalentExchange.CANCEL)
                onServer(ctx,p -> EquivalentExchange.respond(p,m.token,m.value));
            return null;
        }
    }

    static void sendLairScene(EntityPlayerMP player, LairSoundscape.Scene scene) {
        CHANNEL.sendTo(new LairSceneMessage(scene.ordinal()), player);
    }

    static void rune(WorldServer world, PersonalSkill skill, Vec3d point, int anchor, int duration, float radius, float height) {
        int dim=world.provider.getDimension();
        RuneEffect msg=new RuneEffect();
        msg.id=skill.ordinal(); msg.dimension=dim; msg.point=point; msg.anchor=anchor;
        msg.duration=duration; msg.radius=radius; msg.height=height;
        CHANNEL.sendToAllAround(msg,new NetworkRegistry.TargetPoint(dim,point.x,point.y,point.z,64));
    }

    static void voidTrace(EntityPlayerMP player,EntitySpiderQueen queen) {
        RuneEffect msg=new RuneEffect();
        msg.id=PersonalSkill.VOID_SENSE.ordinal(); msg.dimension=queen.dimension;
        msg.point=queen.getPositionVector(); msg.anchor=queen.getEntityId();
        msg.duration=60; msg.radius=2.35F; msg.height=.19F;
        CHANNEL.sendTo(msg,player);
    }

    public static final class RuneEffect implements IMessage {
        private int id,dimension,anchor,duration;
        private Vec3d point;
        private float radius,height;
        @Override public void toBytes(ByteBuf b) {
            b.writeByte(id); b.writeInt(dimension); b.writeInt(anchor); b.writeShort(duration);
            b.writeDouble(point.x); b.writeDouble(point.y); b.writeDouble(point.z); b.writeFloat(radius); b.writeFloat(height);
        }
        @Override public void fromBytes(ByteBuf b) {
            id=b.readUnsignedByte(); dimension=b.readInt(); anchor=b.readInt(); duration=b.readUnsignedShort();
            point=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()); radius=b.readFloat(); height=b.readFloat();
        }
    }

    public static final class RuneHandler implements IMessageHandler<RuneEffect,IMessage> {
        @Override public IMessage onMessage(RuneEffect m, MessageContext context) {
            PersonalSkill skill=PersonalSkill.byId(m.id);
            if (skill!=null && m.duration>0 && m.duration<=200 && m.radius>0 && m.radius<=8 && Math.abs(m.height)<=8
                    && Double.isFinite(m.point.x) && Double.isFinite(m.point.y) && Double.isFinite(m.point.z))
                RitualRunes.receive(context.netHandler,m.dimension,skill,m.point,m.anchor,m.duration,m.radius,m.height);
            return null;
        }
    }

    public static final class LairSceneMessage implements IMessage {
        private int scene;
        public LairSceneMessage() {}
        private LairSceneMessage(int scene) { this.scene = scene; }
        @Override public void fromBytes(ByteBuf buffer) { scene = buffer.readUnsignedByte(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeByte(scene); }
    }

    public static final class LairSceneHandler implements IMessageHandler<LairSceneMessage, IMessage> {
        @Override public IMessage onMessage(LairSceneMessage message, MessageContext context) {
            LairMusic.receive(message.scene);
            return null;
        }
    }

    public static void requestProgress() {
        CHANNEL.sendToServer(new Request());
    }

    static void sendProgress(EntityPlayerMP player) {
        sendProgress(player, null);
    }

    static void sendProgress(EntityPlayerMP player, @Nullable ResourceLocation unlockedSoul) {
        BestiaryProgress data = BestiaryProgress.get(player);
        if (data != null) {
            int[] tameChances = new int[QUEEN_VARIANTS.length];
            for (QueenVariant variant : QUEEN_VARIANTS) tameChances[variant.ordinal()] = data.queenTameChance(variant);
            long now = PersonalSkills.clock(player);
            int[] cooldowns = new int[PersonalSkill.values().length];
            for (PersonalSkill skill : PersonalSkill.values()) {
                long ready = skill == PersonalSkill.CIRCLE ? data.circleReadyAt : data.personalReady[skill.ordinal()];
                cooldowns[skill.ordinal()] = (int) Math.max(0, Math.min(65535L, ready - now));
            }
            long availableSouls=0;
            for (ServantType type:ServantType.values()) if (canAssign(data,type)) availableSouls|=1L<<type.ordinal();
            CHANNEL.sendTo(new Progress(data.snapshot(), data.mana(), Servants.activeCount(player),
                    data.playerExperience(), data.soulSnapshot(), tameChances, data.upgradeSnapshot(),
                    PersonalSkills.unlocked(data), data.personalLayout, data.personalTrials, cooldowns,
                    data.summonSlots.clone(),availableSouls,unlockedSoul), player);
            sendSystem(player);
        }
    }

    /** Sends the rank and the contracts of the System, which the bestiary shows on its own page. */
    static void sendSystem(EntityPlayerMP player) {
        BestiaryProgress data = BestiaryProgress.get(player);
        if (data == null) return;
        long day = SystemQuests.day(player);
        SystemQuests.refresh(data.system, day);
        java.util.List<SystemQuests.Quest> offers = SystemQuests.offers(data.system, day, SystemQuests.salt(player));
        SystemState message = new SystemState();
        message.rank = SystemQuests.rank(data.system);
        message.health = SystemQuests.RANK_HEALTH[message.rank];
        message.refresh = (int) (24000L - player.world.getTotalWorldTime() % 24000L);
        int n = offers.size();
        message.ids = new String[n];
        message.target = new int[n]; message.progress = new int[n]; message.status = new int[n];
        message.exp = new int[n]; message.levels = new int[n]; message.rankGain = new int[n]; message.upgrade = new int[n];
        message.trial = new boolean[n];
        for (int i = 0; i < n; i++) {
            SystemQuests.Quest q = offers.get(i);
            message.ids[i] = q.id;
            message.target[i] = q.target;
            message.progress[i] = SystemQuests.progressOf(data.system, q);
            boolean done = q.daily() ? SystemQuests.doneToday(data.system, q) : SystemQuests.doneForever(data.system, q);
            message.status[i] = done ? 3 : SystemQuests.ready(data.system, q) ? 2 : SystemQuests.isActive(data.system, q) ? 1 : 0;
            message.exp[i] = q.reward.experience;
            message.levels[i] = q.reward.levels;
            message.rankGain[i] = q.reward.rank;
            message.upgrade[i] = q.reward.upgrade == null ? -1 : q.reward.upgrade.ordinal();
            message.trial[i] = !q.daily();
        }
        CHANNEL.sendTo(message, player);
    }

    /** Client: asks the server to accept (0) or hand in (1) a quest, or to use the gate (2), return (3) or locate (4). */
    public static void systemAction(int action, String quest) {
        CHANNEL.sendToServer(new SystemAction(action, quest));
    }

    public static void requestSummon(ServantType type) {
        CHANNEL.sendToServer(new ArmyAction(false, type));
    }

    private static boolean canAssign(BestiaryProgress p,ServantType type) {
        return type.isEnabled() && p.hasUnlocked(type.id) && (!type.isQueen() || p.hasTamedQueen(type.queenVariant));
    }

    public static void assignSummonSlot(int slot,@Nullable ServantType type) {
        CHANNEL.sendToServer(new SummonShortcut(0,slot,type==null?0:type.ordinal()+1));
    }
    public static void castSummonSlot(int slot,ServantType type) {
        CHANNEL.sendToServer(new SummonShortcut(1,slot,type.ordinal()+1));
    }
    public static void commandAimedServant(int entity,boolean recall) {
        CHANNEL.sendToServer(new SummonShortcut(recall?2:3,entity,0));
    }

    public static final class SummonShortcut implements IMessage {
        private int action, slotOrEntity, code;
        public SummonShortcut() {}
        private SummonShortcut(int action,int slotOrEntity,int code) {
            this.action=action; this.slotOrEntity=slotOrEntity; this.code=code;
        }
        @Override public void fromBytes(ByteBuf buf) { action=buf.readUnsignedByte(); slotOrEntity=buf.readInt(); code=buf.readUnsignedByte(); }
        @Override public void toBytes(ByteBuf buf) { buf.writeByte(action); buf.writeInt(slotOrEntity); buf.writeByte(code); }
    }

    public static final class SummonShortcutHandler implements IMessageHandler<SummonShortcut,IMessage> {
        @Override public IMessage onMessage(SummonShortcut msg,MessageContext context) {
            onServer(context,player -> {
                if (!player.isEntityAlive() || player.isSpectator()) return;
                if (msg.action==2 || msg.action==3) {
                    EntityLiving servant=Servants.recallTarget(player,msg.slotOrEntity);
                    if (servant==null) return;
                    if (msg.action==2) Servants.recallOne(player,servant.getUniqueID());
                    else player.sendStatusMessage(new TextComponentTranslation(ServantAi.toggleStay(servant)
                            ?"necrocraft.summon.staying":"necrocraft.summon.following"),true);
                    return;
                }
                if (!SummonLayout.validSlot(msg.slotOrEntity)) return;
                BestiaryProgress p=BestiaryProgress.get(player);
                ServantType type=ServantType.forShortcut(msg.code);
                if (p==null) return;
                if (msg.action==0 && (msg.code==0 || type!=null && canAssign(p,type))) {
                    SummonLayout.assign(p.summonSlots,msg.slotOrEntity,msg.code);
                    sendProgress(player);
                } else if (msg.action==1 && type!=null && p.summonSlots[msg.slotOrEntity]==msg.code) Servants.summon(player,type);
            });
            return null;
        }
    }

    public static void requestQueenTaming(QueenVariant variant) { CHANNEL.sendToServer(new TameQueen(variant)); }
    public static void requestPlayerUpgrade(PlayerUpgrade upgrade) { CHANNEL.sendToServer(new BuyPlayerUpgrade(upgrade)); }

    public static void requestPersonalSkill(PersonalSkill skill, int movement) { CHANNEL.sendToServer(new CastRitual(skill.ordinal(), -1 - (movement & 15))); }
    public static void requestKnifeTrial(boolean offer) { CHANNEL.sendToServer(new CastRitual(PersonalSkill.KNIFE.ordinal(), offer ? 101 : 100)); }
    public static void requestSkillSlot(PersonalSkill skill, int slot) { CHANNEL.sendToServer(new CastRitual(skill.ordinal(), slot)); }
    public static void clearSkillSlot(int slot) { CHANNEL.sendToServer(new CastRitual(255, slot)); }

    public static final class CastRitual implements IMessage {
        private int id, slot;
        public CastRitual() {}
        CastRitual(int id, int slot) { this.id = id; this.slot = slot; }
        @Override public void fromBytes(ByteBuf buffer) { id = buffer.readUnsignedByte(); slot = buffer.readByte(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeByte(id); buffer.writeByte(slot); }
    }

    public static final class CastRitualHandler implements IMessageHandler<CastRitual, IMessage> {
        @Override public IMessage onMessage(CastRitual message, MessageContext context) {
            PersonalSkill skill = PersonalSkill.byId(message.id);
            if (skill == null && (message.id != 255 || message.slot < 0 || message.slot >= PersonalSkill.SLOTS)) return null;
            onServer(context, player -> {
                if (skill == PersonalSkill.KNIFE && (message.slot == 100 || message.slot == 101)) {
                    PersonalTrials.action(player, message.slot == 101);
                } else if (message.slot <= -1 && message.slot >= -16 && skill != null) {
                    BestiaryProgress p = BestiaryProgress.get(player);
                    if (p != null) for (int i = 0; i < PersonalSkill.SLOTS; i++) {
                        if (PersonalSkill.at(p.personalLayout, i) == skill) { PersonalSkills.cast(player, skill, -1 - message.slot); break; }
                    }
                } else if (message.slot >= 0 && message.slot < PersonalSkill.SLOTS) {
                    BestiaryProgress p = BestiaryProgress.get(player);
                    if (p != null && (skill == null || (PersonalSkills.unlocked(p) & skill.bit()) != 0)) {
                        p.personalLayout = PersonalSkill.assign(p.personalLayout, message.slot, skill);
                        sendProgress(player);
                    }
                }
            });
            return null;
        }
    }

    public static final class BuyPlayerUpgrade implements IMessage {
        private int slot;
        public BuyPlayerUpgrade() {}
        private BuyPlayerUpgrade(PlayerUpgrade upgrade) { slot = upgrade.ordinal(); }
        @Override public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class BuyPlayerUpgradeHandler implements IMessageHandler<BuyPlayerUpgrade, IMessage> {
        @Override public IMessage onMessage(BuyPlayerUpgrade message, MessageContext context) {
            onServer(context, player -> {
                PlayerUpgrade[] upgrades = PlayerUpgrade.values();
                BestiaryProgress progress = BestiaryProgress.get(player);
                if (progress != null && player.isEntityAlive() && !player.isSpectator()
                        && message.slot < upgrades.length && progress.purchaseUpgrade(player, upgrades[message.slot])) {
                    sendProgress(player);
                }
            });
            return null;
        }
    }

    public static final class TameQueen implements IMessage {
        @Nullable private QueenVariant variant;

        public TameQueen() {}
        private TameQueen(QueenVariant variant) { this.variant = variant; }
        @Override public void fromBytes(ByteBuf buffer) { variant = QueenVariant.byId(ByteBufUtils.readUTF8String(buffer)); }
        @Override public void toBytes(ByteBuf buffer) { ByteBufUtils.writeUTF8String(buffer, variant.id); }
    }

    public static final class TameQueenHandler implements IMessageHandler<TameQueen, IMessage> {
        @Override public IMessage onMessage(TameQueen message, MessageContext context) {
            if (message.variant != null) onServer(context, player -> SpiderQueenTaming.attempt(player, message.variant));
            return null;
        }
    }

    public static void requestRecall() {
        CHANNEL.sendToServer(new ArmyAction(true, null));
    }

    public static void requestRecallOne(UUID id) {
        CHANNEL.sendToServer(new RecallOne(id));
    }

    public static final class RecallOne implements IMessage {
        private UUID servant;

        public RecallOne() {}

        private RecallOne(UUID servant) { this.servant = servant; }

        @Override
        public void fromBytes(ByteBuf buffer) { servant = new UUID(buffer.readLong(), buffer.readLong()); }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeLong(servant.getMostSignificantBits());
            buffer.writeLong(servant.getLeastSignificantBits());
        }
    }

    public static final class RecallOneHandler implements IMessageHandler<RecallOne, IMessage> {
        @Override
        public IMessage onMessage(RecallOne message, MessageContext context) {
            onServer(context, player -> Servants.recallOne(player, message.servant));
            return null;
        }
    }

    public static void requestArmyMenu(int requestId, int entityId) {
        CHANNEL.sendToServer(new ArmyMenuQuery(requestId, entityId));
    }

    public static final class ArmyMenuQuery implements IMessage {
        private int requestId;
        private int entityId;

        public ArmyMenuQuery() {}

        private ArmyMenuQuery(int requestId, int entityId) {
            this.requestId = requestId;
            this.entityId = entityId;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            requestId = buffer.readInt();
            entityId = buffer.readInt();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(requestId);
            buffer.writeInt(entityId);
        }
    }

    public static final class ArmyMenuQueryHandler implements IMessageHandler<ArmyMenuQuery, IMessage> {
        @Override
        public IMessage onMessage(ArmyMenuQuery message, MessageContext context) {
            onServer(context, player -> {
                EntityLiving servant = player.isEntityAlive() && !player.isSpectator()
                        ? Servants.recallTarget(player, message.entityId) : null;
                ServantType type = servant == null ? null : ServantType.of(servant);
                CHANNEL.sendTo(new ArmyMenuResult(message.requestId, type, type == null ? null : servant.getUniqueID()), player);
                sendProgress(player);
            });
            return null;
        }
    }

    public static final class ArmyMenuResult implements IMessage {
        private int requestId;
        @Nullable private ServantType type;
        @Nullable private UUID servant;

        public ArmyMenuResult() {}

        private ArmyMenuResult(int requestId, @Nullable ServantType type, @Nullable UUID servant) {
            this.requestId = requestId;
            this.type = type;
            this.servant = servant;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            requestId = buffer.readInt();
            if (buffer.readBoolean()) {
                type = ServantType.byId(new ResourceLocation(ByteBufUtils.readUTF8String(buffer)));
                servant = new UUID(buffer.readLong(), buffer.readLong());
            }
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(requestId);
            buffer.writeBoolean(type != null && servant != null);
            if (type != null && servant != null) {
                ByteBufUtils.writeUTF8String(buffer, type.id.toString());
                buffer.writeLong(servant.getMostSignificantBits());
                buffer.writeLong(servant.getLeastSignificantBits());
            }
        }
    }

    public static final class ArmyMenuResultHandler implements IMessageHandler<ArmyMenuResult, IMessage> {
        @Override
        public IMessage onMessage(ArmyMenuResult message, MessageContext context) {
            BestiaryClient.receiveArmyMenu(context.netHandler, message.requestId, message.type, message.servant);
            return null;
        }
    }

    public static void requestRank(ResourceLocation mob, int skill) {
        CHANNEL.sendToServer(new RankUpgrade(mob, skill));
    }

    public static void requestDecoyEgg() {
        CHANNEL.sendToServer(new DecoyRequest());
    }

    public static void requestRopeArrow() {
        CHANNEL.sendToServer(new RopeArrowRequest());
    }

    public static void requestZombieSkill(int slot) {
        CHANNEL.sendToServer(new ZombieCommand(slot));
    }

    public static void requestCreeperSkill(int slot, boolean alternate) {
        CHANNEL.sendToServer(new CreeperCommand(slot, alternate));
    }

    public static final class CreeperCommand implements IMessage {
        private int slot;
        private boolean alternate;

        public CreeperCommand() {}

        private CreeperCommand(int slot, boolean alternate) {
            this.slot = slot;
            this.alternate = alternate;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            slot = buffer.readUnsignedByte();
            alternate = buffer.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeByte(slot);
            buffer.writeBoolean(alternate);
        }
    }

    public static final class CreeperCommandHandler implements IMessageHandler<CreeperCommand, IMessage> {
        @Override
        public IMessage onMessage(CreeperCommand message, MessageContext context) {
            onServer(context, player -> CreeperSkills.command(player, message.slot, message.alternate));
            return null;
        }
    }

    public static void requestMooshroomSkill(int slot) {
        CHANNEL.sendToServer(new MooshroomCommand(slot));
    }

    static void sendFungalMarks(EntityPlayerMP player, int[] ids, int duration) {
        CHANNEL.sendTo(new FungalMarksState(ids, duration), player);
    }

    public static final class MooshroomCommand implements IMessage {
        private int slot;

        public MooshroomCommand() {}

        private MooshroomCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class MooshroomCommandHandler implements IMessageHandler<MooshroomCommand, IMessage> {
        @Override
        public IMessage onMessage(MooshroomCommand message, MessageContext context) {
            onServer(context, player -> MooshroomSkills.command(player, message.slot));
            return null;
        }
    }

    public static final class FungalMarksState implements IMessage {
        private int[] ids;
        private int duration;

        public FungalMarksState() {}

        private FungalMarksState(int[] ids, int duration) {
            this.ids = ids;
            this.duration = duration;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            duration = buffer.readInt();
            int count = buffer.readUnsignedShort();
            if (count > FungalNetworkSkill.MAX_MARKS || buffer.readableBytes() != count * Integer.BYTES) {
                throw new IllegalArgumentException("Invalid fungal marks list");
            }
            ids = new int[count];
            for (int i = 0; i < count; i++) ids[i] = buffer.readInt();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(duration);
            buffer.writeShort(ids.length);
            for (int id : ids) buffer.writeInt(id);
        }
    }

    public static final class FungalMarksHandler implements IMessageHandler<FungalMarksState, IMessage> {
        @Override
        public IMessage onMessage(FungalMarksState message, MessageContext context) {
            FungalMarks.receive(context.netHandler, message.ids, message.duration);
            return null;
        }
    }

    public static void requestPigSkill(int slot) {
        CHANNEL.sendToServer(new PigCommand(slot));
    }

    public static final class PigCommand implements IMessage {
        private int slot;

        public PigCommand() {}

        private PigCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class PigCommandHandler implements IMessageHandler<PigCommand, IMessage> {
        @Override
        public IMessage onMessage(PigCommand message, MessageContext context) {
            onServer(context, player -> PigSkills.command(player, message.slot));
            return null;
        }
    }

    public static void requestSheepSkill(int slot) {
        CHANNEL.sendToServer(new SheepCommand(slot));
    }

    public static final class SheepCommand implements IMessage {
        private int slot;

        public SheepCommand() {}

        private SheepCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class SheepCommandHandler implements IMessageHandler<SheepCommand, IMessage> {
        @Override
        public IMessage onMessage(SheepCommand message, MessageContext context) {
            onServer(context, player -> SheepSkills.command(player, message.slot));
            return null;
        }
    }

    public static void requestCowSkill(int slot) {
        CHANNEL.sendToServer(new CowCommand(slot));
    }

    public static final class CowCommand implements IMessage {
        private int slot;

        public CowCommand() {}

        private CowCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class CowCommandHandler implements IMessageHandler<CowCommand, IMessage> {
        @Override
        public IMessage onMessage(CowCommand message, MessageContext context) {
            onServer(context, player -> CowSkills.command(player, message.slot));
            return null;
        }
    }

    public static void requestSpiderSkill(int slot) {
        CHANNEL.sendToServer(new SpiderCommand(slot));
    }

    public static final class SpiderCommand implements IMessage {
        private int slot;

        public SpiderCommand() {}

        private SpiderCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class SpiderCommandHandler implements IMessageHandler<SpiderCommand, IMessage> {
        @Override
        public IMessage onMessage(SpiderCommand message, MessageContext context) {
            onServer(context, player -> SpiderSkills.command(player, message.slot));
            return null;
        }
    }

    static void sendQueenGrip(EntityPlayerMP player, long gripId, int progress, int ticksLeft, boolean steady) {
        CHANNEL.sendTo(new QueenGrip(gripId, progress, ticksLeft, steady), player);
    }

    public static final class QueenGrip implements IMessage {
        private long gripId;
        private int progress, ticksLeft;
        private boolean steady;

        public QueenGrip() {}

        private QueenGrip(long gripId, int progress, int ticksLeft, boolean steady) {
            this.gripId = gripId;
            this.progress = progress;
            this.ticksLeft = ticksLeft;
            this.steady = steady;
        }

        @Override public void fromBytes(ByteBuf buffer) {
            gripId = buffer.readLong();
            progress = buffer.readUnsignedByte();
            ticksLeft = buffer.readShort();
            steady = buffer.readBoolean();
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeLong(gripId);
            buffer.writeByte(progress);
            buffer.writeShort(ticksLeft);
            buffer.writeBoolean(steady);
        }
    }

    public static final class QueenGripHandler implements IMessageHandler<QueenGrip, IMessage> {
        @Override public IMessage onMessage(QueenGrip message, MessageContext context) {
            QueenGripOverlay.receive(context.netHandler, message.gripId, message.progress, message.ticksLeft, message.steady);
            return null;
        }
    }

    public static void sendQueenGripClick(long gripId) {
        CHANNEL.sendToServer(new QueenGripClick(gripId));
    }

    public static final class QueenGripClick implements IMessage {
        private long gripId;

        public QueenGripClick() {}
        private QueenGripClick(long gripId) { this.gripId = gripId; }
        @Override public void fromBytes(ByteBuf buffer) { gripId = buffer.readLong(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeLong(gripId); }
    }

    public static final class QueenGripClickHandler implements IMessageHandler<QueenGripClick, IMessage> {
        @Override public IMessage onMessage(QueenGripClick message, MessageContext context) {
            onServer(context, player -> {
                if (message.gripId < 0) SpiderQueenTaming.click(player, message.gripId);
                else if (HookSpiderShot.isEscapeInput(message.gripId)) HookSpiderShot.clickEscape(player, message.gripId);
                else QueenGrapple.click(player, message.gripId);
            });
            return null;
        }
    }

    public static void requestParrotSkill(int slot) {
        CHANNEL.sendToServer(new ParrotCommand(slot));
    }

    public static final class ParrotCommand implements IMessage {
        private int slot;

        public ParrotCommand() {}
        private ParrotCommand(int slot) { this.slot = slot; }

        @Override public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }
        @Override public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class ParrotCommandHandler implements IMessageHandler<ParrotCommand, IMessage> {
        @Override
        public IMessage onMessage(ParrotCommand message, MessageContext context) {
            onServer(context, player -> ParrotSkills.command(player, message.slot));
            return null;
        }
    }

    static void sendParrotScout(EntityPlayerMP player, int entityId, int ticks) {
        CHANNEL.sendTo(new ParrotScout(entityId, ticks), player);
    }

    public static final class ParrotScout implements IMessage {
        private int entityId;
        private int ticks;

        public ParrotScout() {}

        private ParrotScout(int entityId, int ticks) {
            this.entityId = entityId;
            this.ticks = ticks;
        }

        @Override public void fromBytes(ByteBuf buffer) {
            entityId = buffer.readInt();
            ticks = buffer.readShort();
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeInt(entityId);
            buffer.writeShort(ticks);
        }
    }

    public static final class ParrotScoutHandler implements IMessageHandler<ParrotScout, IMessage> {
        @Override
        public IMessage onMessage(ParrotScout message, MessageContext context) {
            ParrotScoutCamera.receive(message.entityId, message.ticks);
            return null;
        }
    }

    public static void requestCaveSkill(int slot) {
        CHANNEL.sendToServer(new CaveCommand(slot));
    }

    public static final class CaveCommand implements IMessage {
        private int slot;

        public CaveCommand() {}

        private CaveCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class CaveCommandHandler implements IMessageHandler<CaveCommand, IMessage> {
        @Override
        public IMessage onMessage(CaveCommand message, MessageContext context) {
            onServer(context, player -> CaveSpiderSkills.command(player, message.slot));
            return null;
        }
    }

    public static final class ZombieCommand implements IMessage {
        private int slot;

        public ZombieCommand() {}

        private ZombieCommand(int slot) { this.slot = slot; }

        @Override
        public void fromBytes(ByteBuf buffer) { slot = buffer.readUnsignedByte(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeByte(slot); }
    }

    public static final class ZombieCommandHandler implements IMessageHandler<ZombieCommand, IMessage> {
        @Override
        public IMessage onMessage(ZombieCommand message, MessageContext context) {
            onServer(context, player -> ZombieSkills.command(player, message.slot));
            return null;
        }
    }

    public static void requestEatGoldenEgg() {
        CHANNEL.sendToServer(new EatGoldenEgg());
    }

    static void sendGoldenEggState(EntityPlayerMP player, boolean ready) {
        CHANNEL.sendTo(new GoldenEggState(ready), player);
    }

    static void sendParachute(EntityPlayerMP player, int duration, double speed) {
        CHANNEL.sendTo(new ParachuteState(duration, speed), player);
    }

    private static void onServer(MessageContext context, Consumer<EntityPlayerMP> action) {
        EntityPlayerMP player = context.getServerHandler().player;
        player.getServerWorld().addScheduledTask(() -> {
            if (player.getServer().getPlayerList().getPlayerByUUID(player.getUniqueID()) == player) {
                action.accept(player);
            }
        });
    }

    public static final class Request implements IMessage {
        @Override
        public void fromBytes(ByteBuf buffer) {}

        @Override
        public void toBytes(ByteBuf buffer) {}
    }

    public static final class RequestHandler implements IMessageHandler<Request, IMessage> {
        @Override
        public IMessage onMessage(Request message, MessageContext context) {
            onServer(context, player -> {
                sendProgress(player);
                BestiaryProgress progress = BestiaryProgress.get(player);
                if (progress != null) {
                    sendGoldenEggState(player, progress.goldenEggReady());
                }
            });
            return null;
        }
    }

    public static final class DecoyRequest implements IMessage {
        @Override
        public void fromBytes(ByteBuf buffer) {}

        @Override
        public void toBytes(ByteBuf buffer) {}
    }

    public static final class DecoyRequestHandler implements IMessageHandler<DecoyRequest, IMessage> {
        @Override
        public IMessage onMessage(DecoyRequest message, MessageContext context) {
            onServer(context, ServantSkills::activateDecoyEgg);
            return null;
        }
    }

    public static final class RopeArrowRequest implements IMessage {
        @Override
        public void fromBytes(ByteBuf buffer) {}

        @Override
        public void toBytes(ByteBuf buffer) {}
    }

    public static final class RopeArrowRequestHandler implements IMessageHandler<RopeArrowRequest, IMessage> {
        @Override
        public IMessage onMessage(RopeArrowRequest message, MessageContext context) {
            onServer(context, SkeletonArrowSkills::activateRope);
            return null;
        }
    }

    public static final class EatGoldenEgg implements IMessage {
        @Override
        public void fromBytes(ByteBuf buffer) {}

        @Override
        public void toBytes(ByteBuf buffer) {}
    }

    public static final class EatGoldenEggHandler implements IMessageHandler<EatGoldenEgg, IMessage> {
        @Override
        public IMessage onMessage(EatGoldenEgg message, MessageContext context) {
            onServer(context, ServantSkills::eatGoldenEgg);
            return null;
        }
    }

    public static final class GoldenEggState implements IMessage {
        private boolean ready;

        public GoldenEggState() {}

        private GoldenEggState(boolean ready) {
            this.ready = ready;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            ready = buffer.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeBoolean(ready);
        }
    }

    public static final class GoldenEggStateHandler implements IMessageHandler<GoldenEggState, IMessage> {
        @Override
        public IMessage onMessage(GoldenEggState message, MessageContext context) {
            BestiaryClient.receiveGoldenEggState(context.netHandler, message.ready);
            return null;
        }
    }

    public static final class ParachuteState implements IMessage {
        private int duration;
        private double speed;

        public ParachuteState() {}

        private ParachuteState(int duration, double speed) {
            this.duration = duration;
            this.speed = speed;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            duration = buffer.readInt();
            speed = buffer.readDouble();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(duration);
            buffer.writeDouble(speed);
        }
    }

    public static final class ParachuteStateHandler implements IMessageHandler<ParachuteState, IMessage> {
        @Override
        public IMessage onMessage(ParachuteState message, MessageContext context) {
            BestiaryClient.receiveParachute(context.netHandler, message.duration, message.speed);
            return null;
        }
    }

    public static final class Progress implements IMessage {
        private Map<ResourceLocation, Integer> counts;
        private int mana;
        private int active;
        private int playerExperience;
        private int[] queenTameChances;
        private int[] upgrades;
        private int ritualMask, ritualLayout, trialFlags;
        private int[] ritualCooldowns;
        private int[] summonSlots;
        private long availableSouls;
        private Map<ResourceLocation, SoulProgress> souls;
        @Nullable
        private ResourceLocation unlockedSoul;

        public Progress() {}

        private Progress(Map<ResourceLocation, Integer> counts, int mana, int active,
                         int playerExperience, Map<ResourceLocation, SoulProgress> souls,
                         int[] queenTameChances, int[] upgrades, int ritualMask, int ritualLayout, int trialFlags, int[] ritualCooldowns,
                         int[] summonSlots,long availableSouls,@Nullable ResourceLocation unlockedSoul) {
            this.counts = counts;
            this.mana = mana;
            this.active = active;
            this.playerExperience = playerExperience;
            this.souls = souls;
            this.queenTameChances = queenTameChances;
            this.upgrades = upgrades;
            this.ritualMask = ritualMask;
            this.ritualLayout = ritualLayout;
            this.trialFlags = trialFlags;
            this.ritualCooldowns = ritualCooldowns;
            this.summonSlots=summonSlots;
            this.availableSouls=availableSouls;
            this.unlockedSoul = unlockedSoul;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            mana = buffer.readUnsignedShort();
            active = buffer.readUnsignedByte();
            int size = buffer.readUnsignedByte();
            counts = new HashMap<>(size);
            for (int i = 0; i < size; i++) {
                ResourceLocation mob = new ResourceLocation(ByteBufUtils.readUTF8String(buffer));
                int kills = buffer.readUnsignedByte();
                counts.put(mob, kills);
            }
            playerExperience = SoulProgress.cappedExperience(buffer.readUnsignedShort());
            int soulCount = buffer.readUnsignedByte();
            souls = new HashMap<>(soulCount);
            for (int i = 0; i < soulCount; i++) {
                ResourceLocation mob = new ResourceLocation(ByteBufUtils.readUTF8String(buffer));
                int experience = buffer.readUnsignedShort();
                int[] ranks = new int[SoulProgress.NODE_COUNT];
                for (int slot = 0; slot < ranks.length; slot++) {
                    ranks[slot] = buffer.readUnsignedByte();
                }
                souls.put(mob, SoulProgress.restore(experience, ranks));
            }
            queenTameChances = new int[QUEEN_VARIANTS.length];
            for (int i = 0; i < queenTameChances.length; i++) queenTameChances[i] = buffer.readUnsignedByte();
            upgrades = new int[PlayerUpgrade.values().length];
            for (int i = 0; i < upgrades.length; i++) upgrades[i] = buffer.readUnsignedByte();
            ritualMask = buffer.readUnsignedShort();
            ritualLayout = buffer.readInt();
            trialFlags = buffer.readUnsignedByte();
            ritualCooldowns = new int[PersonalSkill.values().length];
            for (int i = 0; i < ritualCooldowns.length; i++) ritualCooldowns[i] = buffer.readUnsignedShort();
            summonSlots=new int[SummonLayout.SLOTS];
            for (int i=0;i<summonSlots.length;i++) summonSlots[i]=buffer.readUnsignedByte();
            availableSouls=buffer.readLong();
            unlockedSoul = buffer.isReadable() ? new ResourceLocation(ByteBufUtils.readUTF8String(buffer)) : null;
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeShort(mana);
            buffer.writeByte(active);
            buffer.writeByte(counts.size());
            for (Map.Entry<ResourceLocation, Integer> entry : counts.entrySet()) {
                ByteBufUtils.writeUTF8String(buffer, entry.getKey().toString());
                buffer.writeByte(entry.getValue());
            }
            buffer.writeShort(playerExperience);
            buffer.writeByte(souls.size());
            for (Map.Entry<ResourceLocation, SoulProgress> entry : souls.entrySet()) {
                ByteBufUtils.writeUTF8String(buffer, entry.getKey().toString());
                SoulProgress soul = entry.getValue();
                buffer.writeShort(soul.experience());
                for (int i = 0; i < SoulProgress.NODE_COUNT; i++) {
                    buffer.writeByte(soul.rank(i));
                }
            }
            for (int chance : queenTameChances) buffer.writeByte(chance);
            for (int rank : upgrades) buffer.writeByte(rank);
            buffer.writeShort(ritualMask);
            buffer.writeInt(ritualLayout);
            buffer.writeByte(trialFlags);
            for (int cooldown : ritualCooldowns) buffer.writeShort(cooldown);
            for (int code:summonSlots) buffer.writeByte(code);
            buffer.writeLong(availableSouls);
            if (unlockedSoul != null) {
                ByteBufUtils.writeUTF8String(buffer, unlockedSoul.toString());
            }
        }
    }

    public static final class ProgressHandler implements IMessageHandler<Progress, IMessage> {
        @Override
        public IMessage onMessage(Progress message, MessageContext context) {
            BestiaryClient.receiveProgress(context.netHandler, message.counts, message.mana, message.active,
                    message.playerExperience, message.souls, message.queenTameChances, message.upgrades,
                    message.ritualMask, message.ritualLayout, message.trialFlags, message.ritualCooldowns,
                    message.summonSlots,message.availableSouls,message.unlockedSoul);
            return null;
        }
    }

    public static final class ArmyAction implements IMessage {
        private boolean recall;
        @Nullable
        private ServantType type;

        public ArmyAction() {}

        private ArmyAction(boolean recall, @Nullable ServantType type) {
            this.recall = recall;
            this.type = type;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            recall = buffer.readBoolean();
            if (!recall) {
                type = buffer.isReadable() ? ServantType.byId(new ResourceLocation(ByteBufUtils.readUTF8String(buffer)))
                        : ServantType.ZOMBIE;
            }
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeBoolean(recall);
            if (!recall && type != null) {
                ByteBufUtils.writeUTF8String(buffer, type.id.toString());
            }
        }
    }

    public static final class ArmyActionHandler implements IMessageHandler<ArmyAction, IMessage> {
        @Override
        public IMessage onMessage(ArmyAction message, MessageContext context) {
            if (message.recall) {
                onServer(context, Servants::recall);
            } else if (message.type != null) {
                onServer(context, player -> Servants.summon(player, message.type));
            }
            return null;
        }
    }

    public static final class RankUpgrade implements IMessage {
        private ResourceLocation mob;
        private int skill;

        public RankUpgrade() {}

        private RankUpgrade(ResourceLocation mob, int skill) {
            this.mob = mob;
            this.skill = skill;
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            mob = new ResourceLocation(ByteBufUtils.readUTF8String(buffer));
            skill = buffer.readUnsignedByte();
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            ByteBufUtils.writeUTF8String(buffer, mob.toString());
            buffer.writeByte(skill);
        }
    }

    public static final class RankUpgradeHandler implements IMessageHandler<RankUpgrade, IMessage> {
        @Override
        public IMessage onMessage(RankUpgrade message, MessageContext context) {
            onServer(context, player -> {
                BestiaryProgress progress = BestiaryProgress.get(player);
                if (progress != null && player.isEntityAlive() && !player.isSpectator()
                        && progress.raiseRank(message.mob, message.skill)) {
                    sendProgress(player);
                }
            });
            return null;
        }
    }

    public static final class SystemState implements IMessage {
        int rank, health, refresh;
        String[] ids = new String[0];
        int[] target = new int[0], progress = new int[0], status = new int[0], exp = new int[0], levels = new int[0], rankGain = new int[0], upgrade = new int[0];
        boolean[] trial = new boolean[0];

        @Override public void fromBytes(ByteBuf buffer) {
            rank = buffer.readUnsignedByte();
            health = buffer.readUnsignedByte();
            refresh = buffer.readInt();
            int n = buffer.readUnsignedByte();
            ids = new String[n]; target = new int[n]; progress = new int[n]; status = new int[n];
            exp = new int[n]; levels = new int[n]; rankGain = new int[n]; upgrade = new int[n]; trial = new boolean[n];
            for (int i = 0; i < n; i++) {
                ids[i] = ByteBufUtils.readUTF8String(buffer);
                target[i] = buffer.readUnsignedShort();
                progress[i] = buffer.readUnsignedShort();
                status[i] = buffer.readUnsignedByte();
                exp[i] = buffer.readUnsignedShort();
                levels[i] = buffer.readUnsignedByte();
                rankGain[i] = buffer.readUnsignedByte();
                upgrade[i] = buffer.readByte();
                trial[i] = buffer.readBoolean();
            }
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeByte(rank);
            buffer.writeByte(health);
            buffer.writeInt(refresh);
            buffer.writeByte(ids.length);
            for (int i = 0; i < ids.length; i++) {
                ByteBufUtils.writeUTF8String(buffer, ids[i]);
                buffer.writeShort(target[i]);
                buffer.writeShort(progress[i]);
                buffer.writeByte(status[i]);
                buffer.writeShort(exp[i]);
                buffer.writeByte(levels[i]);
                buffer.writeByte(rankGain[i]);
                buffer.writeByte(upgrade[i]);
                buffer.writeBoolean(trial[i]);
            }
        }
    }

    public static final class SystemStateHandler implements IMessageHandler<SystemState, IMessage> {
        @Override public IMessage onMessage(SystemState m, MessageContext context) {
            studio.osx2.necrocraft.client.SystemClient.receive(context.netHandler, m.rank, m.health, m.refresh, m.ids, m.target, m.progress,
                    m.status, m.exp, m.levels, m.rankGain, m.upgrade, m.trial);
            return null;
        }
    }

    public static final class SystemAction implements IMessage {
        private int action;
        private String quest = "";

        public SystemAction() {}

        private SystemAction(int action, String quest) {
            this.action = action;
            this.quest = quest;
        }

        @Override public void fromBytes(ByteBuf buffer) {
            action = buffer.readUnsignedByte();
            quest = ByteBufUtils.readUTF8String(buffer);
        }

        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeByte(action);
            ByteBufUtils.writeUTF8String(buffer, quest);
        }
    }

    public static final class SystemActionHandler implements IMessageHandler<SystemAction, IMessage> {
        @Override public IMessage onMessage(SystemAction m, MessageContext context) {
            onServer(context, player -> SystemQuests.act(player, m.action, m.quest));
            return null;
        }
    }}
