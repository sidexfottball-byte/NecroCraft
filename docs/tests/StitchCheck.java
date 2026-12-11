package studio.osx2.necrocraft;
import static java.lang.Math.*;
import net.minecraft.util.math.AxisAlignedBB;
public class StitchCheck {
 public static void main(String[] args) {
    int samples=0;
    for(int k=0;k<4;k++){
        double axis=k*PI/2;
        for(int i=0;i<StitchSweep.SLOT*8;i++){
            double age=i/8.;
            StitchSweep a=new StitchSweep(0,axis,age),b=new StitchSweep(1,axis,age);
            for(int side=0;side<2;side++)for(int j=0;j<=32;j++){
                double q=j/32.;
                if(abs(a.bend(side,q)+b.bend(side,q))>1e-6||a.vertical(side,q)!=b.vertical(side,q))throw new Error("Mirror");
                if(abs(sin(a.angle+b.angle))>1e-6)throw new Error("Yaw");
                if(i>=8*StitchSweep.WIND&&i<=8*StitchSweep.END&&a.reach(side)<.999)throw new Error("Late cast");
                samples++;
            }
        }
    }
    AxisAlignedBB box=new AxisAlignedBB(-13,-1,-14,13,12,14);
    for(int role=0;role<3;role++){
      double px=role==0?-4:role==1?4:0,pz=role==2?-5:0;
      int first=999,last=0;
      for(int i=StitchSweep.WIND*8;i<StitchSweep.END*8;i++){
        StitchSweep a=new StitchSweep(role,PI/2,i/8.);
        double dx=-px*16,dz=(7-pz)*16;
        double x=dx*cos(a.angle)+dz*sin(a.angle),z=dx*sin(a.angle)-dz*cos(a.angle);
        int side=z<0?0:1;
        double q=(z-a.originZ(side))/(a.wall(box,px,pz,side)-a.originZ(side));
        if(q<0||q>1||abs(x-a.bend(side,q))>5.9)continue;
        double h=(role==2?1:0)+(a.height-a.vertical(side,q))/16.;
        if(h>1.8||h<0||role==2&&h<1.6||role<2&&h>1.1)throw new Error("Height "+h);
        first=min(first,i);last=max(last,i);
      }
      if(first>last)throw new Error("No contact");
      System.out.println("role "+role+" near centre "+first/8.+" to "+last/8.);
    }
    System.out.println("OK samples="+samples);
 }
}
