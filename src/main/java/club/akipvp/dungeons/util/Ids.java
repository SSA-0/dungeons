package club.akipvp.dungeons.util;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

public final class Ids {

    private Ids() {}

    /**
     * Resuelve un nombre corto a un id: "fire" -> "key_fire" o "fire_seal".
     * Devuelve null si no hay una unica coincidencia.
     */
    public static String resolve(Collection<String> ids, String input) {
        String in = input.toLowerCase(Locale.ROOT);
        for (String id : ids) {
            if (id.equalsIgnoreCase(in)) return id;
        }
        List<String> matches = ids.stream()
                .filter(id -> id.toLowerCase(Locale.ROOT).endsWith("_" + in)
                        || id.toLowerCase(Locale.ROOT).startsWith(in + "_"))
                .toList();
        if (matches.size() == 1) return matches.get(0);

        matches = ids.stream().filter(id -> id.toLowerCase(Locale.ROOT).contains(in)).toList();
        return matches.size() == 1 ? matches.get(0) : null;
    }

    /** Quita los codigos de color con &. */
    public static String stripColors(String text) {
        return text.replaceAll("(?i)&[0-9a-fk-or]", "");
    }
}
