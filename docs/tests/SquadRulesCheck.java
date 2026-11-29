import studio.osx2.necrocraft.SquadRules;

public final class SquadRulesCheck {
    public static void main(String[] args) {
        for(int flags=0;flags<16;flags++) for(int action=-2;action<=10;action++) {
            boolean valid=action>=0 && action<=4 && (flags==3 || flags==7) && (action!=2 || flags==7);
            if(SquadRules.permitted(action,flags)!=valid) throw new AssertionError(flags+":"+action);
        }
        if(SquadRules.LIMIT!=5 || SquadRules.RANGE!=6 || !SquadRules.within(0) || !SquadRules.within(36)
                || SquadRules.within(Math.nextUp(36.0)) || SquadRules.within(-1) || SquadRules.within(Double.NaN)
                || SquadRules.within(Double.POSITIVE_INFINITY)) throw new AssertionError("range");
        System.out.println("Squad policy: all 208 action/flag pairs and exact six-block boundary verified.");
    }
}
