import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.resources.Locale;

/** Exercise the actual Forge 1.12 client formatter used by inventory and shop hovers. */
public final class TooltipLocalizationCheck {
    private static final Pattern SLOT = Pattern.compile("%(?:(\\d+)\\$)?s|%%");
    private static final String LANG_ROOT = "src/main/resources/assets/necrocraft/lang/";
    private static final String[] LANGUAGES = {"en_us", "ru_ru"};

    public static void main(String[] args) throws Exception {
        Method load = Locale.class.getDeclaredMethod("loadLocaleData", InputStream.class);
        load.setAccessible(true);
        Map<String,Integer> prior = new HashMap<>();
        int count = 0;
        List<String> failures = new ArrayList<>();
        for (String language : LANGUAGES) {
            Path path = Paths.get(LANG_ROOT + language + ".lang");
            Locale locale = new Locale();
            try (InputStream input = Files.newInputStream(path)) {
                load.invoke(locale, input);
            }
            Map<String,String> values = new HashMap<>();
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq > 0 && !line.startsWith("#")) values.put(line.substring(0, eq), line.substring(eq + 1));
            }
            for (Map.Entry<String,String> entry : values.entrySet()) {
                String key = entry.getKey();
                int arity = arity(entry.getValue());
                Integer previous = prior.putIfAbsent(key, arity);
                if (previous != null && previous != arity) failures.add(language + ": parameter count differs: " + key);
                Object[] sample = new Object[arity];
                Arrays.fill(sample, 42);
                if (locale.formatMessage(key, sample).startsWith("Format error:"))
                    failures.add(language + ": " + key);
                // Item names, static descriptions and vendor details are formatted without any arguments.
                if (key.endsWith(".name") && (key.startsWith("item.") || key.startsWith("tile."))
                        || key.startsWith("goblin.shop.") && key.endsWith(".detail")) check(locale, key);
                count++;
            }
            check(locale, "necrocraft.shop.mark.1");
            assertPercent(locale, "necrocraft.shop.mark.2", "5%");
            assertPercent(locale, "necrocraft.shop.mark.3", "10%");
            assertPercent(locale, "necrocraft.rune.wind", "20%");
            assertPercent(locale, "goblin.prop.cauldron.perk.duelbroth", "25%");
            assertPercent(locale, "item.necrocraft.queen_abyss_blade.tooltip", "35%", 35);
            check(locale, "item.necrocraft.queen_void_blade.tooltip", 5, 15);
            check(locale, "item.necrocraft.queen_void_chestplate.tooltip", 15);
            check(locale, "item.necrocraft.queen_abyss_chestplate.tooltip", 10, 15);
            check(locale, "goblin.prop.cauldron.food_stats", 4, "6.0");
            check(locale, "goblin.prop.cauldron.food_effect", "Speed", "II", 20);
        }
        if (!failures.isEmpty()) throw new AssertionError(String.join("\n", failures));
        System.out.println("Minecraft client formatter accepted " + count + " locale entries; tooltip argument counts and literal percentages checked.");
    }

    private static int arity(String template) {
        Matcher matches = SLOT.matcher(template);
        int positional = 0, indexed = 0;
        while (matches.find()) {
            if ("%%".equals(matches.group())) continue;
            if (matches.group(1) == null) positional++;
            else indexed = Math.max(indexed, Integer.parseInt(matches.group(1)));
        }
        return Math.max(positional, indexed);
    }

    private static String check(Locale locale, String key, Object... args) {
        if (!locale.hasKey(key)) throw new AssertionError("Missing tooltip translation " + key);
        String result = locale.formatMessage(key, args);
        if (result.startsWith("Format error:")) throw new AssertionError("Bad tooltip translation " + key + ": " + result);
        return result;
    }

    private static void assertPercent(Locale locale, String key, String percent, Object... args) {
        String result = check(locale, key, args);
        if (!result.contains(percent) || result.contains("%%"))
            throw new AssertionError("Wrong displayed percentage in " + key + ": " + result);
    }
}
