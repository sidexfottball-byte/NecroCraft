package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.world.World;

public final class GoblinBannerMenu extends Container {
    public static final int ID = 7, PATTERN_COUNT = 60;
    private final EntityGoblinProp banner;
    private GoblinBannerMenu(EntityGoblinProp banner) { this.banner = banner; }
    public int pattern() { return banner.bannerPattern(); }
    public int dye() { return banner.bannerDye(); }
    public static GoblinBannerMenu open(EntityPlayer player, World world, int target) {
        Entity entity = world.getEntityByID(target);
        if (!(entity instanceof EntityGoblinProp)) return null;
        GoblinBannerMenu menu = new GoblinBannerMenu((EntityGoblinProp) entity);
        return menu.canInteractWith(player) ? menu : null;
    }
    @Override public boolean canInteractWith(EntityPlayer player) {
        return !banner.isDead && banner.kind() == EntityGoblinProp.BANNER_POLE && !player.isSpectator()
                && player.world == banner.world && player.getDistanceSq(banner) <= 64D;
    }
    @Override public boolean enchantItem(EntityPlayer player, int action) {
        if (banner.world.isRemote || !canInteractWith(player) || action < 0 || action >= PATTERN_COUNT) return false;
        banner.setBannerPattern(action);
        return true;
    }
}
