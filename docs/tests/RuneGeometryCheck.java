package studio.osx2.necrocraft.client;

import java.util.HashSet;
import java.util.Set;
import studio.osx2.necrocraft.PersonalSkill;

public final class RuneGeometryCheck {
    public static void main(String[] args) {
        int[] lifetimes={160,28,30,100,120,22,80,20,19};
        Set<String> fingerprints=new HashSet<>();
        for (PersonalSkill skill:PersonalSkill.values()) {
            int n=lifetimes[skill.ordinal()];
            for (double edge:new double[]{0,n}) RuneGeometry.draw(skill,edge,n,(x,z,u,v,c,a,w) -> {throw new AssertionError("Bad endpoint");});
            StringBuilder[] frames={new StringBuilder(),new StringBuilder()};
            for(int i=0;i<frames.length;i++) {
                StringBuilder frame=frames[i];
                RuneGeometry.draw(skill,n*.38+i*.25,n,(x,z,u,v,c,a,w) -> {
                    if (!Double.isFinite(x+z+u+v+w) || w<=0 || a<=0 || a>1 || Math.hypot(x,z)>1.3 || Math.hypot(u,v)>1.3)
                        throw new AssertionError(skill+" invalid segment");
                    frame.append(skill.id).append(' ').append(x).append(' ').append(z).append(' ').append(u).append(' ').append(v)
                        .append(' ').append(c).append(' ').append(a).append(' ').append(w).append('\n');
                });
            }
            if(frames[0].length()==0 || frames[0].toString().equals(frames[1].toString())) throw new AssertionError(skill+" not moving");
            if(!fingerprints.add(frames[0].substring(skill.id.length(),frames[0].indexOf("\n")))) throw new AssertionError("Duplicate first segment");
            for (double edge:new double[]{0,n}) RuneMotes.draw(skill,edge,n,(x,y,z,size,c,a) -> {throw new AssertionError("Particle visible outside lifespan");});
            String previous="";
            for (int phase=0;phase<3;phase++) {
                final int step=phase;
                double age=Math.min(n*.46,3+step*5);
                StringBuilder particles=new StringBuilder();
                RuneMotes.draw(skill,age,n,(x,y,z,size,c,a) -> {
                    if(!Double.isFinite(x+y+z+size) || size<=0 || !(a>0 && a<=1) || Math.hypot(x,z)>1.4 || y<=0 || y>1.4)
                        throw new AssertionError(skill+" invalid particle");
                    particles.append("P ").append(skill.id).append(' ').append(step).append(' ').append(x).append(' ').append(y).append(' ').append(z)
                             .append(' ').append(size).append(' ').append(c).append(' ').append(a).append('\n');
                });
                if (particles.length()==0 || previous.equals(particles.toString().replace(" "+step+" "," # "))) throw new AssertionError(skill+" no particle change");
                previous=particles.toString().replace(" "+step+" "," # ");
                if(args.length>0) {
                    RuneGeometry.draw(skill,age,n,(x,z,u,v,c,a,w) -> System.out.println("L "+skill.id+" "+step+" "+x+" "+z+" "+u+" "+v+" "+c+" "+a+" "+w));
                    System.out.print(particles);
                }
            }
        }
        System.err.println("Verified geometry and particle phases for all " + PersonalSkill.values().length + " active skills.");
    }
}
