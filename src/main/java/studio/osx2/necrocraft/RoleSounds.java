package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The calls of the roles in the E gate: runner and elder, switchman and foreman, idol guardian and thrower, young asps. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RoleSounds {
    static final SoundEvent RUNNER=sound("runner_skitter"), ELDER=sound("elder_rally"), HOOK=sound("hook_throw"),
        FOREMAN=sound("foreman_rally"), GUARD=sound("idol_guard"), THROW=sound("idol_throw"),
        SCOUT=sound("asp_scout"), BRUISER=sound("asp_bruiser");
    private static SoundEvent sound(String name){
        ResourceLocation id=new ResourceLocation(NecroCraft.ID,"role_"+name);
        return new SoundEvent(id).setRegistryName(id);
    }
    private RoleSounds(){}
    @SubscribeEvent public static void register(RegistryEvent.Register<SoundEvent> e){
        e.getRegistry().registerAll(RUNNER,ELDER,HOOK,FOREMAN,GUARD,THROW,SCOUT,BRUISER);
    }
    static void play(Entity who,SoundEvent s,float volume,float pitch){
        if(who.world.isRemote)return;
        who.world.playSound(null,who.posX,who.posY+.7,who.posZ,s,SoundCategory.HOSTILE,volume,pitch);
    }
}
