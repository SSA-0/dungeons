package club.akipvp.dungeons.dungeon;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Collection;
import java.util.HashMap;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Carga y guarda en memoria todas las dungeons de plugins/Dungeons/dungeons/*.yml */
public final class DungeonRegistry {

    private final DungeonsPlugin plugin;
    private final Map<String, DungeonDefinition> dungeons = new LinkedHashMap<>();
    private final Map<String, File> files = new HashMap<>();

    public DungeonRegistry(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        dungeons.clear();
        files.clear();

        File dir = new File(plugin.getDataFolder(), "dungeons");
        File[] yamlFiles = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (yamlFiles == null) {
            plugin.getLogger().warning("No se encontro la carpeta dungeons/.");
            return;
        }

        for (File file : yamlFiles) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                DungeonDefinition def = DungeonParser.parse(yaml);
                if (dungeons.containsKey(def.id())) {
                    plugin.getLogger().warning(file.getName() + ": id duplicado '" + def.id() + "', se ignora.");
                    continue;
                }
                dungeons.put(def.id(), def);
                files.put(def.id(), file);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Error en " + file.getName() + ": " + ex.getMessage());
            }
        }
    }

    public Optional<DungeonDefinition> get(String id) {
        return Optional.ofNullable(dungeons.get(id));
    }

    /** Archivo YAML de una dungeon (para editarlo desde los menus). */
    public Optional<File> fileOf(String id) {
        return Optional.ofNullable(files.get(id));
    }

    public Optional<DungeonDefinition> byNumber(int number) {
        return dungeons.values().stream().filter(d -> d.number() == number).findFirst();
    }

    /** true si ese mundo pertenece a alguna dungeon cargada. */
    public boolean isDungeonWorld(String worldName) {
        return dungeons.values().stream().anyMatch(d -> d.world().equals(worldName));
    }

    /** Ordenadas por numero (progresion secuencial). */
    public Collection<DungeonDefinition> all() {
        return dungeons.values().stream()
                .sorted(Comparator.comparingInt(DungeonDefinition::number))
                .toList();
    }
}
