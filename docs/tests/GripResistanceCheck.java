package studio.osx2.necrocraft;

public final class GripResistanceCheck {
    private static GripResistance start() {return new GripResistance(100,80,8,10);}
    public static void main(String[] args) {
        for(int gap=2;gap<=20;gap++) {
            GripResistance meter=start();
            for(int t=100;t<180;t++) {
                meter.advance(t);
                if((t-100)%gap==0) meter.click(t);
            }
            if(meter.complete()!=(gap<=3)) throw new AssertionError("gap="+gap+" progress="+meter.displayed());
        }
        GripResistance jitter=start();
        for(int t=100,i=0;t<180;t+=i++%2==0?2:4) jitter.click(t);
        if(!jitter.complete() || jitter.click(179) || jitter.click(180)) throw new AssertionError("jitter / completion");
        GripResistance pause=start();
        if(!pause.click(100) || pause.click(100) || pause.click(101) || pause.displayed()!=1) throw new AssertionError("duplicate presses");
        for(int t=103;t<=127;t+=3) pause.click(t);
        int before=pause.displayed();
        if(!pause.steady(128) || pause.steady(134)) throw new AssertionError("tempo expires");
        pause.advance(151);
        if(pause.displayed()>=before || pause.complete() || pause.click(180)) throw new AssertionError("decay/deadline");
        GripResistance held=start();
        held.click(100);
        held.advance(180);
        if(held.displayed()!=0 || held.click(180)) throw new AssertionError("hold / expiry");
        System.out.println("Grip: steady 2–3 tick intervals succeed, 4+ fail, 2/4 jitter tolerated; hold, duplicates, pauses and deadline verified.");
    }
}
