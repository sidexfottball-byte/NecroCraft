package studio.osx2.necrocraft;

import java.util.Arrays;
import java.util.Random;

public final class PetTrainingCheck {
    private static void require(boolean ok) {if(!ok) throw new AssertionError();}
    public static void main(String[] args) {
        SoulProgress old=SoulProgress.restore(1000,new int[]{4,3,2,1,0});
        require(old.rank(0)==4 && old.rank(3)==1 && old.rank(SoulProgress.VITALITY)==0);
        SoulProgress first=SoulProgress.EMPTY.raise(SoulProgress.VITALITY);
        require(first.freePoints()==0 && first.raise(SoulProgress.WARD)==first);
        SoulProgress lvl5=SoulProgress.EMPTY.gain(90);
        require(lvl5.level()==5 && lvl5.raise(SoulProgress.BREATH).freePoints()==3);
        require(first.raise(-1)==first && first.raise(10)==first);
        Random random=new Random(2301);
        for(int run=0;run<10000;run++) {
            int[] invalid=new int[10];
            for(int n=0;n<10;n++) invalid[n]=random.nextInt(30)-10;
            SoulProgress p=SoulProgress.restore(random.nextInt(3000),invalid);
            for(int attempt=0;attempt<50;attempt++) {
                int node=random.nextInt(10), points=p.freePoints();
                boolean can=p.canRaise(node);
                SoulProgress next=p.raise(node);
                require(next.freePoints()==points-(can?SoulProgress.cost(node):0));
                require(next.freePoints()>=0 && next.rank(node)<=SoulProgress.maxRank(node));
                require(Arrays.equals(next.savedRanks(),SoulProgress.restore(next.experience(),next.savedRanks()).savedRanks()));
                p=next;
            }
        }
        System.out.println("Legacy soul ranks, weighted costs, bounds, and 500000 rank/persistence cases passed.");
    }
}
