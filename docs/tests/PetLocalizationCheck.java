import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Check literal percentages using the zero-argument format call used by the skill UI. */
public final class PetLocalizationCheck {
    public static void main(String[] args) throws Exception {
        String root = "src/main/resources/assets/necrocraft/lang/";
        for (String language : new String[]{"ru_ru", "en_us"}) {
            Map<String,String> lines = new HashMap<>();
            for (String line : Files.readAllLines(Paths.get(root+language+".lang"), StandardCharsets.UTF_8)) {
                int separator = line.indexOf('=');
                if (separator > 0) lines.put(line.substring(0,separator),line.substring(separator+1));
            }
            for (String stat : new String[]{"vitality", "power", "ward", "agility", "breath"}) {
                check(lines, "necrocraft.pet."+stat+"_desc", stat.equals("breath") ? 2 : 1);
            }
            check(lines,"necrocraft.bestiary.skill.parrot.5.description",1);
        }
        System.out.println("Pet skill percentages format correctly in RU and EN (12 descriptions).");
    }

    private static void check(Map<String,String> lines, String key, int percentages) {
        String template = lines.get(key);
        if (template == null) throw new AssertionError("Missing key: "+key);
        String formatted = String.format(Locale.ROOT,template);
        if (formatted.chars().filter(c -> c=='%').count()!=percentages || formatted.contains("%%"))
            throw new AssertionError("Bad percentage in "+key+": "+formatted);
    }
}
