package studio.osx2.necrocraft.client;

import net.minecraft.client.renderer.entity.RenderCaveSpider;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSpider;

/** Preserve vanilla textures, cave scaling, eye layer, shadow and render hooks. */
final class FluidSpiderRenderers {
    private FluidSpiderRenderers() {}
    static final class Normal extends RenderSpider<net.minecraft.entity.monster.EntitySpider> {
        Normal(RenderManager manager) {super(manager); mainModel=new FluidSpiderModel(false);}
        @Override protected void applyRotations(net.minecraft.entity.monster.EntitySpider mob, float age, float bodyYaw, float partial) {
            super.applyRotations(mob, age, SpiderTurn.yaw(mob, bodyYaw, age), partial);
        }
    }
    static final class Cave extends RenderCaveSpider {
        Cave(RenderManager manager) {super(manager); mainModel=new FluidSpiderModel(true);}
        @Override protected void applyRotations(net.minecraft.entity.monster.EntityCaveSpider mob, float age, float bodyYaw, float partial) {
            super.applyRotations(mob, age, SpiderTurn.yaw(mob, bodyYaw, age), partial);
        }
    }
}
