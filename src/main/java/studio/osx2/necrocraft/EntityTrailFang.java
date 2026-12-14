package studio.osx2.necrocraft;
import net.minecraft.world.World;
@SummonableMob(id="trail_fang",mana=30,slots=1,level=1)
public final class EntityTrailFang extends EntityMoonWolf {
 public EntityTrailFang(World w){super(w);setSize(.86f,1.08f);}
 public static EntityTrailFang create(World w){return new EntityTrailFang(w);}
}
