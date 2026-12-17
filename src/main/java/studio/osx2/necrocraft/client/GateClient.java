package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.BestiaryProgressNetwork;
import studio.osx2.necrocraft.NecroCraft;

/** Session-local state. Only a server-confirmed target can be drawn. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID, value=Side.CLIENT)
public final class GateClient {
    static int[] gates = new int[0], cleared = new int[6];
    static long receivedAt;
    static final int FIELDS = 7, KIND=5, ID=6;
    private static INetHandler session;
    static Target target;
    private static int serial, pendingSerial, pendingKind=-1, pendingId, checkSerial, ticks;
    private static long checkedAt;

    static final class Target {
        final int kind,id,rank,dimension;
        final double x,y,z;
        Target(int kind,int id,int rank,int dimension,double x,double y,double z) {
            this.kind=kind; this.id=id; this.rank=rank; this.dimension=dimension;
            this.x=x; this.y=y; this.z=z;
        }
        boolean same(int kind,int id) {return this.kind==kind && this.id==id;}
    }

    private GateClient() {}
    private static void sync(INetHandler connection) {
        if(session==connection) return;
        session=connection;
        gates=new int[0];
        cleared=new int[6];
        receivedAt=0;
        cancel();
    }
    static boolean tracking(int kind,int id) {return target!=null&&target.same(kind,id);}
    static boolean currentSession(Minecraft mc) {
        return session!=null&&session==mc.getConnection()&&System.nanoTime()-checkedAt<6_000_000_000L;
    }
    static boolean canCancel() {return target!=null||pendingKind>=0;}
    static void cancel() {
        target=null; pendingKind=-1; pendingId=0; pendingSerial=0; checkSerial=0; ticks=0; checkedAt=0;
    }
    static void choose(int kind,int id) {
        sync(Minecraft.getMinecraft().getConnection());
        if(session==null||kind<0||id<=0||tracking(kind,id)) return;
        pendingKind=kind; pendingId=id; pendingSerial=++serial;
        BestiaryProgressNetwork.trackGate(kind,id,pendingSerial);
    }
    public static void receive(INetHandler connection, int[] newGates, int[] newCleared) {
        Minecraft client=Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if(client.getConnection()!=connection) return;
            sync(connection);
            gates=newGates;
            cleared=newCleared;
            receivedAt=System.nanoTime();
        });
    }
    public static void receiveTracking(INetHandler connection,int action,int seq,int kind,int id,
                                       boolean valid,int rank,int dimension,double x,double y,double z) {
        Minecraft mc=Minecraft.getMinecraft();
        mc.addScheduledTask(()->{
            if(connection!=mc.getConnection()) return;
            sync(connection);
            if(action==2) {
                if(pendingKind==kind&&pendingId==id) {pendingKind=-1; pendingSerial=0;}
                if(tracking(kind,id)) {target=null; checkSerial=0;}
                return;
            }
            if(action==0) {
                if(seq!=pendingSerial||kind!=pendingKind||id!=pendingId) return;
                pendingKind=-1; pendingSerial=0;
                if(valid) {
                    target=new Target(kind,id,rank,dimension,x,y,z);
                    checkSerial=0; ticks=0; checkedAt=System.nanoTime();
                }
            } else if(action==1 && seq==checkSerial && tracking(kind,id)) {
                checkSerial=0; ticks=0; checkedAt=System.nanoTime();
                target=valid?new Target(kind,id,rank,dimension,x,y,z):null;
            }
        });
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        sync(mc.getConnection());
        if(target!=null&&mc.player!=null&&++ticks>=(checkSerial==0?20:80)) {
            ticks=0;
            checkSerial=++serial;
            BestiaryProgressNetwork.checkGate(target.kind,target.id,checkSerial);
        }
    }
}
