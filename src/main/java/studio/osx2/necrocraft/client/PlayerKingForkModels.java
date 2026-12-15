package studio.osx2.necrocraft.client;

import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import studio.osx2.necrocraft.EntityPlayerKingFork;
import studio.osx2.necrocraft.GoblinKingForkItem;
import studio.osx2.necrocraft.NecroCraft;

@Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
public final class PlayerKingForkModels {
    private PlayerKingForkModels(){}
    @SubscribeEvent public static void registry(ModelRegistryEvent e){
        ModelLoader.setCustomModelResourceLocation(GoblinKingForkItem.INSTANCE,0,
                new ModelResourceLocation(GoblinKingForkItem.ID,"inventory"));
        RenderingRegistry.registerEntityRenderingHandler(EntityPlayerKingFork.class,PlayerKingForkRenderer::new);
    }
}
