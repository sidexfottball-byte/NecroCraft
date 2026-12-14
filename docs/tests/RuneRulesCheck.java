package studio.osx2.necrocraft;

public final class RuneRulesCheck {
    private static void expect(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args) {
        expect(!RuneRules.recover(6F,20F));
        expect(RuneRules.recover(5.999F,20F));
        expect(!RuneRules.recover(0F,20F));
        expect(!RuneRules.danger(10,8.999F));
        expect(RuneRules.danger(10,9F));
        expect(RuneRules.danger(10,10F));
        expect(RuneRules.danger(10,20F));
        expect(!RuneRules.danger(1,0F));
        expect(RuneRules.SHADOW_CD==6000L);
        expect(!RuneRules.ready(5999,6000));
        expect(RuneRules.ready(6000,6000));
        System.out.println("PASS: 11 health/critical boundary/cooldown checks");
    }
}
