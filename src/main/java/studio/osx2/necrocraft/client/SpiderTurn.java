package studio.osx2.necrocraft.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;

/**
 * Evens out how the spiders turn and start to walk. The game's path walking snaps a body by up to a quarter turn in one
 * tick, which a wide spider shows as a jerk; the legs also froze while it turned on the spot.
 */
final class SpiderTurn {
    private static final Map<EntityLivingBase, State> STATES = new WeakHashMap<>();
    /** Fastest the body is drawn turning, in degrees a tick: a little above the aiming of the attacks. */
    private static final float FASTEST = 14F;
    /** How much of the walk cycle one degree of turning on the spot takes. */
    private static final float STRIDE_PER_DEGREE = .035F;

    private static final class State {
        float yaw, age, turned, turning;
        boolean walking;
    }

    private SpiderTurn() {}

    private static State state(EntityLivingBase spider) {
        State state = STATES.get(spider);
        if (state == null) {
            state = new State();
            state.yaw = spider.renderYawOffset;
            state.age = -1000;
            STATES.put(spider, state);
        }
        return state;
    }

    /** The angle to draw the body at, following {@code wanted} smoothly. */
    static float yaw(EntityLivingBase spider, float wanted, float age) {
        State state = state(spider);
        float passed = age - state.age;
        state.age = age;
        // Just come into sight, or a jump of time: stand as it really stands.
        if (passed < 0 || passed > 10) {
            state.yaw = wanted;
            state.turning = 0;
            return wanted;
        }
        if (passed == 0) return state.yaw;
        float step = MathHelper.wrapDegrees(wanted - state.yaw) * (1 - (float) Math.exp(-passed * .45F));
        step = MathHelper.clamp(step, -FASTEST * passed, FASTEST * passed);
        state.yaw += step;
        state.turning = Math.abs(step) / passed;
        state.turned += Math.abs(step);
        return state.yaw;
    }

    /** Whether the walk is shown: it starts and stops at different speeds, so that it cannot flicker between the two. */
    static boolean walking(EntityLivingBase spider, float speed) {
        State state = state(spider);
        state.walking = state.walking ? speed > .025F || state.turning > 1.5F : speed > .08F || state.turning > 3F;
        return state.walking;
    }

    /** The distance walked, with the steps taken while turning added to it. */
    static float stride(EntityLivingBase spider, float step) {
        return step + state(spider).turned * STRIDE_PER_DEGREE;
    }
}
