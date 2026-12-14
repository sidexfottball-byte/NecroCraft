package studio.osx2.necrocraft.client;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.ItemVenomDagger;
import studio.osx2.necrocraft.NecroCraft;

/** How the twin daggers look in the hands: the player's arms in third person and the blades in first person. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class DaggerArms {
    private static final float QUICK = 330, CROSS = 600;
    private static boolean fitted;

    private DaggerArms() {}

    @SubscribeEvent
    public static void models(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(ItemVenomDagger.ITEM, 0,
                new ModelResourceLocation(NecroCraft.ID + ":venom_dagger", "inventory"));
    }

    /** How far the movement being played has come, 0..1, or -1; the movement itself goes to out[0]. */
    private static float progress(int entity, int[] out) {
        long[] heard = ItemVenomDagger.MOVES.get(entity);
        if (heard == null) return -1;
        out[0] = (int) heard[0];
        float t = (System.currentTimeMillis() - heard[1]) / (out[0] == ItemVenomDagger.CROSS ? CROSS : QUICK);
        return t >= 0 && t < 1 ? t : -1;
    }

    /** A swing at the air is only the client's to know. */
    @SubscribeEvent
    public static void air(PlayerInteractEvent.LeftClickEmpty event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!player.world.isRemote || !ItemVenomDagger.dual(player)) return;
        long[] before = ItemVenomDagger.MOVES.get(player.getEntityId());
        int move = before != null && before[0] == ItemVenomDagger.CUT ? ItemVenomDagger.BACKHAND : ItemVenomDagger.CUT;
        ItemVenomDagger.MOVES.put(player.getEntityId(), new long[]{move, System.currentTimeMillis()});
    }

    // ------------------------------------------------------------------------------------------------ first person

    private static float ease(float t) { return t * t * (3 - 2 * t); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Draws back for a quarter, cuts through the next third, and comes home. */
    private static float[] swing(float t, float[] ready, float[] back, float[] through) {
        float[] out = new float[ready.length];
        for (int i = 0; i < out.length; i++)
            out[i] = t < .22F ? mix(ready[i], back[i], ease(t / .22F)) : t < .55F ? mix(back[i], through[i], ease((t - .22F) / .33F))
                    : mix(through[i], ready[i], ease((t - .55F) / .45F));
        return out;
    }

    @SubscribeEvent
    public static void hand(RenderSpecificHandEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        AbstractClientPlayer player = mc.player;
        if (player == null || !ItemVenomDagger.dual(player)) return;
        int[] move = new int[1];
        float t = progress(player.getEntityId(), move);
        if (t < 0) return;
        boolean off = event.getHand() == EnumHand.OFF_HAND;
        boolean mine = move[0] == ItemVenomDagger.CROSS || off == (move[0] == ItemVenomDagger.OFF_CUT || move[0] == ItemVenomDagger.OFF_BACKHAND);
        if (!mine) return;
        float side = off == (player.getPrimaryHand() == EnumHandSide.RIGHT) ? -1 : 1;
        // {x, y, z, turn about z, about x, about y} for the right hand; the left one mirrors it.
        float[] none = new float[6], at;
        if (move[0] == ItemVenomDagger.CROSS) at = swing(t, none, new float[]{.18F, .32F, 0, -35, 25, 0}, new float[]{-.62F, -.18F, -.18F, 78, -45, 12});
        else if (move[0] == ItemVenomDagger.CUT || move[0] == ItemVenomDagger.OFF_CUT)
            at = swing(t, none, new float[]{.16F, .3F, 0, -30, 22, 0}, new float[]{-.7F, -.24F, -.2F, 72, -58, 8});
        else at = swing(t, none, new float[]{-.42F, .04F, 0, 62, -8, 28}, new float[]{.28F, .06F, -.22F, -48, -30, -34});
        GlStateManager.pushMatrix();
        GlStateManager.translate(side * at[0], at[1], at[2]);
        // Turned about the fist, not about the eye.
        GlStateManager.translate(side * .56F, -.52F, -.72F);
        GlStateManager.rotate(side * at[3], 0, 0, 1);
        GlStateManager.rotate(at[4], 1, 0, 0);
        GlStateManager.rotate(side * at[5], 0, 1, 0);
        GlStateManager.translate(-side * .56F, .52F, .72F);
        mc.getItemRenderer().renderItemInFirstPerson(player, event.getPartialTicks(), event.getInterpolatedPitch(), event.getHand(), 0,
                event.getItemStack(), 0);
        GlStateManager.popMatrix();
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------------------------------------ third person

    private static void pose(ModelBiped model, Entity entity) {
        if (!(entity instanceof EntityPlayer) || !ItemVenomDagger.dual((EntityPlayer) entity)) return;
        ModelRenderer right = model.bipedRightArm, left = model.bipedLeftArm;
        // On guard: both blades carried forward and a little out.
        right.rotateAngleX = right.rotateAngleX * .5F - .35F;
        left.rotateAngleX = left.rotateAngleX * .5F - .35F;
        right.rotateAngleZ += .12F;
        left.rotateAngleZ -= .12F;
        int[] move = new int[1];
        float t = progress(entity.getEntityId(), move);
        if (t < 0) return;
        float twist = 0;
        // {x, y, z, twist of the body} of the right arm.
        if (move[0] == ItemVenomDagger.CROSS) {
            float[] at = swing(t, new float[]{-.35F, 0, .12F}, new float[]{-2.9F, .55F, .55F}, new float[]{-.75F, -.95F, -.3F});
            right.rotateAngleX = left.rotateAngleX = at[0];
            right.rotateAngleY = at[1];
            right.rotateAngleZ = at[2];
            left.rotateAngleY = -at[1];
            left.rotateAngleZ = -at[2];
        } else {
            boolean off = move[0] == ItemVenomDagger.OFF_CUT || move[0] == ItemVenomDagger.OFF_BACKHAND;
            boolean back = move[0] == ItemVenomDagger.BACKHAND || move[0] == ItemVenomDagger.OFF_BACKHAND;
            float[] ready = {-.35F, 0, .12F, 0};
            float[] at = back ? swing(t, ready, new float[]{-1.45F, -1.15F, 0, -.45F}, new float[]{-1.5F, 1.05F, .15F, .45F})
                    : swing(t, ready, new float[]{-2.75F, .45F, .5F, .45F}, new float[]{-.45F, -.7F, -.25F, -.45F});
            ModelRenderer arm = off ? left : right;
            float side = off ? -1 : 1;
            arm.rotateAngleX = at[0];
            arm.rotateAngleY = side * at[1];
            arm.rotateAngleZ = side * at[2];
            twist = side * at[3];
        }
        model.bipedBody.rotateAngleY = twist;
        right.rotationPointZ = MathHelper.sin(twist) * 5;
        right.rotationPointX = -MathHelper.cos(twist) * 5;
        left.rotationPointZ = -MathHelper.sin(twist) * 5;
        left.rotationPointX = MathHelper.cos(twist) * 5;
    }

    private static final class Posed extends ModelPlayer {
        Posed(boolean slim) { super(0, slim); }

        @Override public void setRotationAngles(float step, float speed, float age, float yaw, float pitch, float scale, Entity entity) {
            super.setRotationAngles(step, speed, age, yaw, pitch, scale, entity);
            pose(this, entity);
            copyModelAngles(bipedLeftArm, bipedLeftArmwear);
            copyModelAngles(bipedRightArm, bipedRightArmwear);
            copyModelAngles(bipedBody, bipedBodyWear);
            if(ExecutionerSwordPose.active(entity)){
                boolean right=((EntityPlayer)entity).getPrimaryHand()==EnumHandSide.RIGHT;
                boolean free=((EntityPlayer)entity).getHeldItemOffhand().isEmpty();
                if(right||free){bipedRightArm.showModel=false;bipedRightArmwear.showModel=false;}
                if(!right||free){bipedLeftArm.showModel=false;bipedLeftArmwear.showModel=false;}
            }
        }
    }

    private static final class PosedArmor extends ModelBiped {
        PosedArmor(float grow) { super(grow); }

        @Override public void setRotationAngles(float step, float speed, float age, float yaw, float pitch, float scale, Entity entity) {
            super.setRotationAngles(step, speed, age, yaw, pitch, scale, entity);
            pose(this, entity);
            if(ExecutionerSwordPose.active(entity)){
                boolean mainRight=((EntityPlayer)entity).getPrimaryHand()==EnumHandSide.RIGHT;
                boolean emptyOffhand=((EntityPlayer)entity).getHeldItemOffhand().isEmpty();
                if(mainRight||emptyOffhand)bipedRightArm.showModel=false;
                if(!mainRight||emptyOffhand)bipedLeftArm.showModel=false;
            }
        }
    }

    /** The game offers no hook for the pose of an arm, so the player renderers are given models that have one. */
    @SubscribeEvent
    public static void fit(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (fitted || event.phase != TickEvent.Phase.END || mc.getRenderManager().getSkinMap().isEmpty()) return;
        fitted = true;
        try {
            Field main = ReflectionHelper.findField(RenderLivingBase.class, "mainModel", "field_77045_g");
            Field layers = ReflectionHelper.findField(RenderLivingBase.class, "layerRenderers", "field_177097_h");
            Field leggings = ReflectionHelper.findField(LayerArmorBase.class, "modelLeggings", "field_177189_c");
            Field armour = ReflectionHelper.findField(LayerArmorBase.class, "modelArmor", "field_177186_d");
            for (java.util.Map.Entry<String, RenderPlayer> entry : mc.getRenderManager().getSkinMap().entrySet()) {
                RenderPlayer renderer = entry.getValue();
                ModelBase old = (ModelBase) main.get(renderer);
                // Another mod's model is left alone.
                if (old.getClass() != ModelPlayer.class) continue;
                Posed model = new Posed("slim".equals(entry.getKey()));
                // Layers made earlier hold on to the old head, so the new model keeps it.
                model.bipedHead = ((ModelPlayer) old).bipedHead;
                model.bipedHeadwear = ((ModelPlayer) old).bipedHeadwear;
                main.set(renderer, model);
                @SuppressWarnings("unchecked")
                List<Object> layerList=(List<Object>)layers.get(renderer);
                for(int i=0;i<layerList.size();i++)if(layerList.get(i).getClass()==LayerHeldItem.class)
                    layerList.set(i,new ExecutionerSwordPose.HeldLayer(renderer));
                for (Object layer : layerList) {
                    if (!(layer instanceof LayerArmorBase)) continue;
                    leggings.set(layer, new PosedArmor(.5F));
                    armour.set(layer, new PosedArmor(1F));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException failed) {
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").warn("Dagger poses are off", failed);
        }
    }
}
