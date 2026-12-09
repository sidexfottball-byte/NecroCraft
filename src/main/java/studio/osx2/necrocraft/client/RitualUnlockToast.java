package studio.osx2.necrocraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.INetHandler;
import studio.osx2.necrocraft.PersonalSkill;

final class RitualUnlockToast implements IToast {
    private final PersonalSkill skill;
    private final INetHandler connection;
    private boolean chimed;

    RitualUnlockToast(PersonalSkill skill, INetHandler connection) {
        this.skill=skill;
        this.connection=connection;
    }

    @Override public Visibility draw(GuiToast toast, long elapsed) {
        Minecraft mc=toast.getMinecraft();
        if (mc.getConnection()!=connection || elapsed>=3800) return Visibility.HIDE;
        if (!chimed && elapsed>=120) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_CHIME,1.27F));
            chimed=true;
        }
        // A window opened while the card is up stays clear.
        if (mc.currentScreen!=null) return Visibility.SHOW;
        double reveal=RuneGeometry.smooth(elapsed/340.0);
        RitualGilding.button(mc,0,0,160,32,(float)(.3+.63*(1-reveal)),true);
        int size=21+(int)Math.round(6*reveal);
        RitualWheel.icon(mc,skill,18,16,size,true);
        if (elapsed<720) {
            int shine=RitualGilding.mix(0xff926645,0xffffe5a6,(float)(1-RuneGeometry.smooth(elapsed/720.0)));
            RitualGilding.gem(31,6,2,shine);
            RitualGilding.gem(6,24,1,shine);
        }
        label(mc,I18n.format("necrocraft.ritual.unlock.title"),38,6,0xffffdf9a);
        label(mc,I18n.format(skill.nameKey()),38,18,0xfffff0d5);
        return Visibility.SHOW;
    }

    private static void label(Minecraft mc,String text,int x,int y,int color) {
        float scale=Math.min(1,114F/Math.max(1,SmoothFont.get().getStringWidth(text)));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x,y,0);
            GlStateManager.scale(scale,scale,1);
            SmoothFont.get().drawStringWithShadow(text,0,0,color);
        } finally { GlStateManager.popMatrix(); }
    }
}
