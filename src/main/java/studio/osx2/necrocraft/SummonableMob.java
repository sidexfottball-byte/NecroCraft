package studio.osx2.necrocraft;
import java.lang.annotation.*;
/** Opt-in for ordinary hostile mobs only. The id must match the stable registry path. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface SummonableMob {
 String id();
 int mana() default 30;
 int slots() default 1;
 int level() default 1;
}
