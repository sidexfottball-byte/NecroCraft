package studio.osx2.necrocraft;
import net.minecraft.world.World;
@SummonableMob(id="bell_mane",mana=40,slots=1,level=1)
public final class EntityBellMane extends EntityMoonWolf {
 public EntityBellMane(World w){super(w);setSize(.96f,1.65f);}
 public static EntityBellMane create(World w){return new EntityBellMane(w);}
 public int kind(){return 1;}
}
