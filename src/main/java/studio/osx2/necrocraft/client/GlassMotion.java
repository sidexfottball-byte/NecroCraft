package studio.osx2.necrocraft.client;

/** Shared, frame-sampled geometry for HUD-only transitions. No event timers or queues live here. */
final class GlassMotion {
    private static final float SPAN=.25F, LEAD=.038F;
    private GlassMotion() {}

    static final class Pose {
        final float alpha, glint, glintAlpha;
        final int dx, dy;

        Pose(float alpha, int dx, int dy) {this(alpha,dx,dy,0F,0F);}
        Pose(float alpha,int dx,int dy,float glint,float glintAlpha) {
            this.alpha=alpha; this.dx=dx; this.dy=dy;
            this.glint=glint; this.glintAlpha=glintAlpha;
        }
        boolean visible() {return alpha>=.016F||glintAlpha>=.016F;}
    }

    private static float edge(float seconds, float duration) {
        if (!(seconds > 0F)) return 0F;
        if (!(duration > 0F) || seconds >= duration) return 1F;
        float t = seconds / duration;
        return t * t * (3F - 2F * t);
    }

    static Pose sample(float elapsed, float remaining, float opening, float closing,
                       int inX, int inY, int outX, int outY) {
        float in = edge(elapsed, opening);
        float out = edge(remaining, closing);
        return new Pose(in * out, Math.round(inX * (1F - in) + outX * (1F - out)),
                Math.round(inY * (1F - in) + outY * (1F - out)));
    }

    /** The notice's own clock supplies elapsed and remaining; the outer timing is not modified. */
    static Pose popup(float elapsed,float remaining,int inX,int inY,int outX,int outY) {
        float sweep=clamp(elapsed/SPAN);
        float in=edge(elapsed-LEAD,SPAN-LEAD), out=edge(remaining-LEAD,SPAN-LEAD);
        float motionIn=edge(elapsed,SPAN), motionOut=edge(remaining,SPAN);
        // A very thin highlight arrives first, runs once, then dissolves into the rim.
        float glintAlpha=.72F*(float)Math.sin(Math.PI*sweep)*motionOut;
        return new Pose(in*out,Math.round(inX*(1F-motionIn)+outX*(1F-motionOut)),
                Math.round(inY*(1F-motionIn)+outY*(1F-motionOut)),sweep,glintAlpha);
    }
    private static float clamp(float t) {return t<0F?0F:Math.min(1F,t);}
}
