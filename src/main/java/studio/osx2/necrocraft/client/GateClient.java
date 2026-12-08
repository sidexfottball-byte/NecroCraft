package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;

/** The open gates as the server last told them, for the System window. */
public final class GateClient {
    static int[] gates = new int[0], cleared = new int[6];
    static long receivedAt;
    /** Fields of one gate inside the array: rank, x, y, z, seconds left. */
    static final int FIELDS = 5;

    private GateClient() {}

    public static void receive(INetHandler connection, int[] newGates, int[] newCleared) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.getConnection() != connection) return;
            gates = newGates;
            cleared = newCleared;
            receivedAt = System.nanoTime();
        });
    }
}
