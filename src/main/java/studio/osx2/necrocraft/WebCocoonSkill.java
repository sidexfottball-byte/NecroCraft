package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;

final class WebCocoonSkill implements SpiderSkill {
    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return SpiderSkills.CONFIG.cocoonCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntitySpider spider, int rank) {
        NecroCraftConfig.SpiderSkills config = SpiderSkills.CONFIG;
        EntityLivingBase ally = (EntityLivingBase) ServantSkills.aim(owner, config.cocoonReach,
                entity -> entity != owner && entity instanceof EntityLivingBase && entity.isEntityAlive()
                        && SpiderSkills.ally(owner, entity));
        if (ally == null) ally = owner;
        if (ally.getDistanceSq(spider) > (double) config.cocoonReach * config.cocoonReach
                || (ally != spider && !spider.getEntitySenses().canSee(ally)) || ally.getHealth() >= ally.getMaxHealth()) {
            SpiderSkills.status(owner, "cocoon_target");
            return false;
        }
        ally.heal((float) atRank(config.cocoonFirstHealing, config.cocoonLastHealing, rank));
        owner.getServerWorld().spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                ally.posX, ally.posY + ally.height * .5, ally.posZ, 50,
                ally.width * .45, ally.height * .35, ally.width * .45, .03,
                Block.getStateId(Blocks.WEB.getDefaultState()));
        return true;
    }
}
