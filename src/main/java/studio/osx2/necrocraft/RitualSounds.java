package studio.osx2.necrocraft;

import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

/** Repeatable sound signatures, assembled from Minecraft's sound library. */
final class RitualSounds {
    private RitualSounds() {}

    static void play(WorldServer w, Vec3d p, PersonalSkill skill) {
        switch (skill) {
            case CIRCLE: sound(w,p,SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,.58F,.89F); sound(w,p,SoundEvents.BLOCK_NOTE_CHIME,.40F,1.28F); break;
            case CLEANSE: sound(w,p,SoundEvents.BLOCK_GLASS_BREAK,.34F,1.68F); sound(w,p,SoundEvents.BLOCK_NOTE_BELL,.46F,1.59F); break;
            case EXCHANGE: sound(w,p,SoundEvents.ENTITY_ENDERMEN_TELEPORT,.62F,1.19F); break;
            case BLOOD: sound(w,p,SoundEvents.BLOCK_NOTE_BASEDRUM,.57F,.68F); sound(w,p,SoundEvents.ENTITY_WITCH_AMBIENT,.16F,.71F); break;
            case DOMAIN: sound(w,p,SoundEvents.BLOCK_NOTE_BELL,.57F,.61F); sound(w,p,SoundEvents.BLOCK_NOTE_BASS,.46F,.74F); break;
            case SLASH: sound(w,p,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,.84F,1.55F); sound(w,p,SoundEvents.BLOCK_NOTE_HAT,.31F,1.43F); break;
            case DECOY: sound(w,p,SoundEvents.ENTITY_ENDERMEN_AMBIENT,.30F,.68F); sound(w,p,SoundEvents.BLOCK_FIRE_EXTINGUISH,.28F,.79F); break;
            case KNIFE: sound(w,p,SoundEvents.ENTITY_ARROW_SHOOT,.55F,1.58F); sound(w,p,SoundEvents.BLOCK_NOTE_CHIME,.27F,1.31F); break;
            case STEP: sound(w,p,SoundEvents.ENTITY_ENDERMEN_TELEPORT,.34F,1.49F); break;
            case VOID_SENSE: sound(w,p,SoundEvents.BLOCK_NOTE_CHIME,.37F,.84F); break;
        }
    }

    private static void sound(WorldServer w,Vec3d p,SoundEvent event,float volume,float pitch) {
        w.playSound(null,p.x,p.y,p.z,event,SoundCategory.PLAYERS,volume,pitch);
    }
}
