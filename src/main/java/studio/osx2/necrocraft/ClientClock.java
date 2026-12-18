package studio.osx2.necrocraft;

import net.minecraft.util.math.MathHelper;

/**
 * The clock of an attack as the client draws it. The server's tick counter arrives in packets that come a little early or
 * late; drawing straight from it makes the motion stall and then leap. This clock runs on its own every tick and is only
 * nudged towards the server's value, so it never stands still and never runs backwards.
 */
public final class ClientClock {
    private float value;
    private int lastServer = -1, lastMode = -1;

    /** Once per client tick. */
    public void tick(int mode, int server) {
        if (server <= 0 || mode != lastMode || server < lastServer) {
            value = Math.max(0, server);
        } else {
            float predicted = value + 1;
            value = predicted + MathHelper.clamp(.25F * (server - predicted), -.7F, 1F);
        }
        lastMode = mode;
        lastServer = server;
    }

    public float value() { return value; }
}