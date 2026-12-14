package studio.osx2.necrocraft.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.EntityVoidGuardian;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(value=Side.CLIENT,modid=NecroCraft.ID)
public final class RenderVoidGuardian extends RenderLiving<EntityVoidGuardian> {
    private static final ResourceLocation[] TEXTURES=new ResourceLocation[5];
    static {
        for(int i=0;i<TEXTURES.length;i++)TEXTURES[i]=new ResourceLocation(NecroCraft.ID,"textures/entity/void_guardian_"+i+".png");
    }
    private final ModelBase[] variants;
    private RenderVoidGuardian(RenderManager manager){
        super(manager,new ModelVoidGuardianEarly(0),.7f);
        variants=new ModelBase[]{mainModel,new ModelVoidGuardianEarly(1),new ModelVoidGuardianEarly(2),
            new ModelVoidGuardianLate(3),new ModelVoidGuardianLate(4)};
    }
    @SubscribeEvent public static void models(ModelRegistryEvent e){
        RenderingRegistry.registerEntityRenderingHandler(EntityVoidGuardian.class,RenderVoidGuardian::new);
    }
    private int index(EntityVoidGuardian guardian){return Math.max(0,Math.min(4,guardian.getVariant()));}
    @Override protected void applyRotations(EntityVoidGuardian guardian,float age,float yaw,float pt){
        super.applyRotations(guardian,age,guardian.smoothTurn(pt),pt);
    }
    @Override public void doRender(EntityVoidGuardian guardian,double x,double y,double z,float yaw,float time){
        mainModel=variants[index(guardian)];
        super.doRender(guardian,x,y,z,yaw,time);
    }
    @Override protected ResourceLocation getEntityTexture(EntityVoidGuardian guardian){return TEXTURES[index(guardian)];}
}
