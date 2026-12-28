package com.xyp.gtneverreset.common.me.routing;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import net.minecraft.util.StatCollector;

/** Matching a renamed provider against the NEI tab title ("Fluid Solidifier"). */
final class ProviderNames {

    /** Words too common in machine names to identify one. */
    private static final Set<String> GENERIC_WORDS = new HashSet<>(
        Arrays.asList(
            "большой",
            "большая",
            "малый",
            "мега",
            "промышленный",
            "промышленная",
            "продвинутый",
            "машина",
            // Shared by the EBF, arc, plasma arc, vacuum and electric furnaces: "Доменная печь" must not pull in a
            // provider named "Дуговая печь".
            "печь",
            "электрическая",
            "электрический",
            "large",
            "mega",
            "industrial",
            "advanced",
            "machine",
            "multiblock",
            "furnace",
            "electric"));
    private static final int MIN_WORD_LENGTH = 4;
    /** Words are compared by this many first letters, so word endings don't matter. */
    private static final int COMPARED_PREFIX = 5;

    private static final Pattern FORMATTING_CODES = Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern DIRECT_FLUIDS = Pattern.compile("\\( *(?:直接流体|direct fluids) *\\)");

    private ProviderNames() {}

    static Set<String> recipeNames(String mapKey, String categoryKey, String localizedCategory) {
        if (mapKey.isEmpty()) return Set.of();
        Set<String> names = new HashSet<>();
        names.add(normalize(mapKey));
        names.add(normalize(categoryKey));
        names.add(normalize(StatCollector.translateToLocal(mapKey)));
        names.add(normalize(StatCollector.translateToLocal(categoryKey)));
        names.add(normalize(localizedCategory));
        names.remove("");
        return names;
    }

    static boolean matchesExact(String rawName, Set<String> recipeNames) {
        if (rawName == null || rawName.isEmpty() || recipeNames.isEmpty()) return false;
        return recipeNames.contains(normalize(rawName))
            || recipeNames.contains(normalize(StatCollector.translateToLocal(rawName)));
    }

    private static String normalize(String name) {
        String plain = Normalizer.normalize(
            FORMATTING_CODES.matcher(name)
                .replaceAll(""),
            Normalizer.Form.NFKC);
        return WHITESPACE.matcher(plain)
            .replaceAll(" ")
            .trim()
            .toLowerCase(Locale.ROOT);
    }

    static List<String> searchTerms(String title, String categoryKey) {
        if (title == null || title.isEmpty()) return List.of();
        String normalized = normalize(title);
        // An untranslated key shares its namespace and path with unrelated recipe pools.
        if (title.equals(categoryKey) && title.contains(".")) return List.of(normalized);
        // These pools share both the suffix and the English word "Small". Keep the machine name intact.
        var qualifier = DIRECT_FLUIDS.matcher(normalized);
        if (qualifier.find()) {
            String machine = normalized.substring(0, qualifier.start())
                .trim();
            return machine.isEmpty() ? List.of() : List.of(machine);
        }
        List<String> out = new ArrayList<>();
        for (String word : normalized.split("[^\\p{L}]+")) {
            if (word.length() < MIN_WORD_LENGTH || GENERIC_WORDS.contains(word)) continue;
            out.add(word.length() > COMPARED_PREFIX ? word.substring(0, COMPARED_PREFIX) : word);
        }
        return out;
    }

    /** The provider name contains one of the words ("отвердитель" ~ "Отвердителя", "реактор" ~ "Хим реактор 2"). */
    static boolean containsAny(String name, List<String> words) {
        if (name == null || name.isEmpty() || words.isEmpty()) return false;
        String n = normalize(name);
        if (n.indexOf('(') >= 0) n = DIRECT_FLUIDS.matcher(n)
            .replaceAll(" ");
        for (String word : words) if (n.contains(word)) return true;
        return false;
    }
}
