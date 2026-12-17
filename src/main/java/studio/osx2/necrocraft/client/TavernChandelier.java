package studio.osx2.necrocraft.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.TavernFurniture;
import studio.osx2.necrocraft.TavernFurniture.Suspension;

/** Candle wheels. One shared, immutable display list per design/state; no per-light updates.
 * Coordinates are blocks from the underside of the beam, Y positive upwards. */
final class TavernChandelier extends TileEntitySpecialRenderer<Suspension> {
    private static final ResourceLocation ATLAS = new ResourceLocation(NecroCraft.ID, "textures/blocks/mug/wheels.png");
    private static final int IRON=0, WOOD=1, COPPER=2, BRASS=3, WAX=4, FIRE=5, CORE=6, DARK=7;
    private final int[] lists = new int[4];

    // The anchoring chunk can be outside the camera while half the ring is still in view.
    @Override public boolean isGlobalRenderer(Suspension tile) { return true; }

    @Override public void render(Suspension tile, double x, double y, double z, float partial, int damage, float alpha) {
        if (x*x+y*y+z*z > 96*96) return;
        BlockPos at = tile.getPos();
        IBlockState state = tile.getWorld().getBlockState(at);
        Block block = state.getBlock();
        boolean big = block == TavernFurniture.IRON_CHANDELIER;
        if (!big && block != TavernFurniture.CHANDELIER) return;
        boolean lit = (block.getMetaFromState(state) & 4) != 0;
        int key = (big ? 2 : 0) + (lit ? 1 : 0);
        // Pre-redesign galleries put a wheel between uprights just four metres apart.
        // Keep those saves intact, using a close-fitting pendant only in the old narrow bay.
        boolean narrow = big && tile.getWorld().isBlockLoaded(at.east(2)) && tile.getWorld().isBlockLoaded(at.west(2))
                && tile.getWorld().getBlockState(at.east(2)).isFullCube()
                && tile.getWorld().getBlockState(at.west(2)).isFullCube();
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        try {
            bindTexture(ATLAS);
            GlStateManager.translate(x+.5,y+1,z+.5);
            GlStateManager.rotate(-state.getValue(BlockHorizontal.FACING).getHorizontalAngle(),0,1,0);
            if (narrow) GlStateManager.scale(.37,.72,.37);
            GlStateManager.color(1,1,1,1);
            if (lists[key]==0) {
                lists[key] = GL11.glGenLists(1);
                if (lists[key]==0) { wheel(big, lit); return; }
                GL11.glNewList(lists[key], GL11.GL_COMPILE);
                wheel(big, lit);
                GL11.glEndList();
            }
            GL11.glCallList(lists[key]);
        } finally {
            GL11.glColor4f(1,1,1,1);
            GlStateManager.enableLighting();
            GlStateManager.popMatrix();
        }
    }

    private static void wheel(boolean big, boolean lit) {
        double r=big?3.29:2.18;
        int n=big?24:16;
        int metal=big?IRON:COPPER;
        box(0,-.17,0,.24,.42,.24,IRON);
        box(0,-.39,0,.35,.15,.35,BRASS);
        box(0,-.55,0,.22,.21,.22,COPPER);
        for(int i=0;i<4;i++) {
            GL11.glPushMatrix();
            GL11.glRotated(i*90+45,0,1,0);
            chain(.15,-.34,r,-1.47,big?17:12);
            GL11.glPopMatrix();
        }
        rim(n,r,-1.56,.23,.20,big?IRON:WOOD);
        rim(n,r,-1.43,.27,.065,BRASS);
        rim(n,r,-1.69,.27,.073,metal);
        if (big) {
            rim(12,1.52,-1.19,.18,.17,COPPER);
            rim(12,1.52,-1.30,.20,.05,BRASS);
            for (int i=0;i<12;i++) {
                GL11.glPushMatrix(); GL11.glRotated(30*i,0,1,0);
                if(i%3==0) chain(.13,-.45,1.52,-1.17,8);
                else candle(1.52,-1.09,.21,lit);
                GL11.glPopMatrix();
            }
        }
        for(int i=0;i<n;i++) {
            GL11.glPushMatrix();
            GL11.glRotated(i*360.0/n,0,1,0);
            box(r,-1.57,0,.32,.37,.11,metal);
            box(r+.17,-1.56,0,.035,.086,.084,BRASS);
            if(i%2==0) {
                box(r,-1.77,0,.13,.14,.13,IRON);
                box(r,-1.86,0,.10,.08,.10,BRASS);
            } else {
                box(r+.13,-1.47,0,.41,.09,.13,metal);
                candle(r+.26,-1.42,.34+(i%4)*.06,lit);
            }
            GL11.glPopMatrix();
        }
    }

    private static void candle(double r,double y,double h,boolean lit) {
        box(r,y,0,.25,.085,.25,COPPER);
        box(r,y+.057,0,.29,.042,.29,BRASS);
        box(r,y+.073+h/2,0,.14,h,.14,WAX);
        box(r+.067,y+h-.01,.02,.052,.17,.052,WAX);
        box(r,y+h+.105,0,.032,.07,.032,DARK);
        if(lit) {
            box(r,y+h+.18,0,.136,.154,.136,FIRE);
            box(r,y+h+.293,0,.077,.085,.077,CORE);
        }
    }

    private static void chain(double a,double y,double b,double v,int count) {
        GL11.glPushMatrix();
        GL11.glTranslated(a,y,0);
        GL11.glRotated(Math.toDegrees(Math.atan2(v-y,b-a)),0,0,1);
        double stride=Math.hypot(v-y,b-a)/count;
        for(int j=0;j<count;j++) {
            GL11.glRotated(90,1,0,0);
            for(int s=-1;s<=1;s+=2) {
                box(stride/2,.055*s,0,stride+.044,.041,.046,IRON);
                box(stride/2+s*stride*.54,0,0,.044,.094,.046,IRON);
            }
            GL11.glTranslated(stride,0,0);
        }
        GL11.glPopMatrix();
    }

    private static void rim(int n,double r,double y,double w,double h,int t) {
        for(int i=0;i<n;i++) {
            GL11.glPushMatrix(); GL11.glRotated((i+.5)*360/n,0,1,0);
            box(r*Math.cos(Math.PI/n),y,0,w,h,2*r*Math.sin(Math.PI/n)+w*Math.tan(Math.PI/n),t);
            GL11.glPopMatrix();
        }
    }
    private static void box(double cx,double cy,double cz,double w,double h,double d,int t) {
        double x=cx-w/2,y=cy-h/2,z=cz-d/2,X=x+w,Y=y+h,Z=z+d;
        GL11.glBegin(GL11.GL_QUADS);
        face(t,.91,x,y,z,x,Y,z,X,Y,z,X,y,z);
        face(t,.94,X,y,Z,X,Y,Z,x,Y,Z,x,y,Z);
        face(t,.78,X,y,z,X,Y,z,X,Y,Z,X,y,Z);
        face(t,.80,x,y,Z,x,Y,Z,x,Y,z,x,y,z);
        face(t,1,x,Y,z,x,Y,Z,X,Y,Z,X,Y,z);
        face(t,.68,x,y,Z,x,y,z,X,y,z,X,y,Z);
        GL11.glEnd();
    }
    private static void face(int t,double c,double... a) {
        if(t==FIRE||t==CORE)c=1;
        GL11.glColor3d(c,c,c);
        for(int i=0;i<4;i++) {
            GL11.glTexCoord2d((t+(i>=2?.978:.022))/8,(i==0||i==3)?.98:.02);
            GL11.glVertex3d(a[i*3],a[i*3+1],a[i*3+2]);
        }
    }
}
