package studio.osx2.necrocraft.client;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.NecroCraft;
import studio.osx2.necrocraft.ServantType;

/** The name over a named shadow, in the language of whoever is looking: it is set on the client only. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID, value = Side.CLIENT)
public final class NamedShadowTags {
    private NamedShadowTags() {}

    @SubscribeEvent
    public static void tick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving)) return;
        EntityLiving body = (EntityLiving) event.getEntityLiving();
        if (!body.world.isRemote || body.ticksExisted % 20 != 1 || body.hasCustomName()) return;
        ServantType type = ServantType.of(body);
        if (type == null || !type.isNamed()) return;
        body.setCustomNameTag(TextFormatting.GOLD + SummonWheel.name(type));
        body.setAlwaysRenderNameTag(true);
    }
}
