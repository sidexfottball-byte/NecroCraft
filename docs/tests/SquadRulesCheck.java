import studio.osx2.necrocraft.SquadRules;

public final class SquadRulesCheck {
    public static void main(String[] args) {
        for(int flags=0;flags<16;flags++) for(int action=-2;action<=10;action++) {
            boolean valid=action>=0 && action<=4 && (flags==3 || flags==7) && (action!=2 || flags==7);
            if(SquadRules.permitted(action,flags)!=valid) throw new AssertionError(flags+":"+action);
        }
        if(SquadRules.BASE!=5 || SquadRules.LIMIT!=7 || SquadRules.limit(false)!=5 || SquadRules.limit(true)!=7 || SquadRules.RANGE!=6 || !SquadRules.within(0) || !SquadRules.within(36)
                || SquadRules.within(Math.nextUp(36.0)) || SquadRules.within(-1) || SquadRules.within(Double.NaN)
                || SquadRules.within(Double.POSITIVE_INFINITY)) throw new AssertionError("range");
        for(int size=1;size<=SquadRules.LIMIT;size++) {
            if(SquadRules.adjacent(-1,size,1)!=0 || SquadRules.adjacent(-1,size,-1)!=size-1) throw new AssertionError("missing target");
            for(int i=0;i<size;i++) {
                if(SquadRules.adjacent(i,size,1)!=(i==size-1?0:i+1)
                        || SquadRules.adjacent(i,size,-1)!=(i==0?size-1:i-1)) throw new AssertionError("cycle: "+size+":"+i);
            }
        }
        if(SquadRules.adjacent(-1,0,1)!=-1 || SquadRules.adjacent(0,SquadRules.LIMIT+1,1)!=-1
                || SquadRules.adjacent(0,1,0)!=-1) throw new AssertionError("invalid cycle");
        System.out.println("Squad policy: all 208 action/flag pairs and exact six-block boundary verified.");
        System.out.println("Pet menu: both directions, wrapping, missing selection and empty roster verified.");
    }
}
