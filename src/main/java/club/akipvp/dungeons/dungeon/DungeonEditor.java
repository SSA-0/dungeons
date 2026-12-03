package club.akipvp.dungeons.dungeon;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.room.BossRoom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Crea y edita los YAML de las dungeons desde los menus, y recarga las dungeons. */
public final class DungeonEditor {

    public enum CreateResult { CREATED, EXISTS, ERROR }

    private final DungeonsPlugin plugin;

    public DungeonEditor(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    // ============================================================
    // BASE
    // ============================================================

    /** Carga el YAML de la dungeon, aplica el cambio, lo guarda y recarga las dungeons. */
    private boolean edit(String dungeonId, Consumer<YamlConfiguration> change) {
        File file = plugin.registry().fileOf(dungeonId).orElse(null);
        if (file == null) return false;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        change.accept(yaml);
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar " + file.getName() + ": " + ex.getMessage());
            return false;
        }
        plugin.registry().load();
        return true;
    }

    public boolean set(String dungeonId, String path, Object value) {
        return edit(dungeonId, yaml -> yaml.set(path, value));
    }

    /** Cambia varios valores a la vez (un solo guardado y una sola recarga). */
    public boolean setAll(String dungeonId, Map<String, Object> values) {
        return edit(dungeonId, yaml -> values.forEach(yaml::set));
    }

    private static void removeFromList(YamlConfiguration yaml, String path, String value) {
        List<String> list = new ArrayList<>(yaml.getStringList(path));
        if (list.remove(value)) yaml.set(path, list);
    }

    // ============================================================
    // DUNGEON
    // ============================================================

    /** Crea una dungeon nueva (siguiente numero) con la ubicacion dada como entrada. */
    public CreateResult create(String id, String displayName, Location entry) {
        if (plugin.registry().get(id).isPresent()) return CreateResult.EXISTS;

        File dir = new File(plugin.getDataFolder(), "dungeons");
        File file = new File(dir, id + ".yml");
        if (file.exists()) return CreateResult.EXISTS;

        int number = plugin.registry().all().stream().mapToInt(DungeonDefinition::number).max().orElse(0) + 1;

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", id);
        yaml.set("number", number);
        yaml.set("display-name", displayName);
        yaml.set("world", entry.getWorld().getName());
        yaml.set("entry", "entry");
        writeEntry(yaml, entry);

        try {
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("no se pudo crear " + dir);
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo crear " + file.getName() + ": " + ex.getMessage());
            return CreateResult.ERROR;
        }
        plugin.registry().load();
        return plugin.registry().get(id).isPresent() ? CreateResult.CREATED : CreateResult.ERROR;
    }

    /** Define la entrada de la dungeon en la posicion dada. */
    public boolean setEntry(String dungeonId, Location location) {
        return edit(dungeonId, yaml -> {
            yaml.set("entry", "entry");
            writeEntry(yaml, location);
        });
    }

    private void writeEntry(YamlConfiguration yaml, Location location) {
        yaml.set("locations.entry.x", location.getX());
        yaml.set("locations.entry.y", location.getY());
        yaml.set("locations.entry.z", location.getZ());
        yaml.set("locations.entry.yaw", (double) location.getYaw());
        yaml.set("locations.entry.pitch", (double) location.getPitch());
    }

    // ============================================================
    // PUZZLES
    // ============================================================

    public static String keyIdFor(String puzzleId) {
        return "key_" + puzzleId;
    }

    public boolean addPuzzle(String dungeonId, String puzzleId, String displayName) {
        return edit(dungeonId, yaml -> yaml.set("puzzles." + puzzleId + ".display-name", displayName));
    }

    /** Activa o quita la llave que da el puzzle al completarse (crea el objeto llave si hace falta). */
    public boolean setPuzzleKey(String dungeonId, String puzzleId, boolean enabled) {
        return edit(dungeonId, yaml -> {
            if (enabled) {
                String keyId = keyIdFor(puzzleId);
                if (!yaml.contains("quest-items." + keyId)) {
                    String name = yaml.getString("puzzles." + puzzleId + ".display-name", puzzleId);
                    yaml.set("quest-items." + keyId + ".display-name", "&6Llave: " + name);
                    yaml.set("quest-items." + keyId + ".material", "TRIPWIRE_HOOK");
                }
                yaml.set("puzzles." + puzzleId + ".reward-item", keyId);
            } else {
                yaml.set("puzzles." + puzzleId + ".reward-item", null);
            }
        });
    }

    /** Elimina el puzzle y lo quita de las puertas y del NPC que lo usaban. */
    public boolean removePuzzle(String dungeonId, String puzzleId) {
        return edit(dungeonId, yaml -> {
            yaml.set("puzzles." + puzzleId, null);
            ConfigurationSection gates = yaml.getConfigurationSection("gates");
            if (gates != null) {
                for (String gate : gates.getKeys(false)) {
                    removeFromList(yaml, "gates." + gate + ".group-requires-puzzles", puzzleId);
                }
            }
            removeFromList(yaml, "npc.requires.puzzles", puzzleId);
        });
    }

    // ============================================================
    // OBJETOS DE MISION
    // ============================================================

    public boolean addItem(String dungeonId, String itemId, String displayName, Material material) {
        return edit(dungeonId, yaml -> {
            yaml.set("quest-items." + itemId + ".display-name", displayName);
            yaml.set("quest-items." + itemId + ".material", material.name());
        });
    }

    /** Elimina el objeto y toda referencia a el (puzzles, bosses, NPC y salas). */
    public boolean removeItem(String dungeonId, String itemId) {
        boolean ok = edit(dungeonId, yaml -> {
            yaml.set("quest-items." + itemId, null);
            clearReward(yaml, "puzzles", itemId);
            clearReward(yaml, "bosses", itemId);
            removeFromList(yaml, "npc.requires.items", itemId);
            if (itemId.equals(yaml.getString("npc.requires-item"))) yaml.set("npc.requires-item", null);
        });
        if (ok) {
            for (BossRoom room : plugin.rooms().roomsOf(dungeonId)) {
                room.keys().remove(itemId);
            }
            plugin.rooms().save();
        }
        return ok;
    }

    private static void clearReward(YamlConfiguration yaml, String section, String itemId) {
        ConfigurationSection sec = yaml.getConfigurationSection(section);
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            if (itemId.equals(yaml.getString(section + "." + key + ".reward-item"))) {
                yaml.set(section + "." + key + ".reward-item", null);
            }
        }
    }

    // ============================================================
    // BOSSES
    // ============================================================

    public boolean removeBoss(String dungeonId, String bossId) {
        boolean ok = edit(dungeonId, yaml -> {
            yaml.set("bosses." + bossId, null);
            removeFromList(yaml, "npc.requires.bosses-defeated", bossId);
        });
        if (ok) {
            for (BossRoom room : plugin.rooms().roomsOf(dungeonId)) {
                if (bossId.equals(room.boss())) room.setBoss(null);
            }
            plugin.rooms().save();
        }
        return ok;
    }

    // ============================================================
    // NPC
    // ============================================================

    public boolean createNpc(String dungeonId, String npcId, String displayName) {
        int next = plugin.registry().get(dungeonId).map(DungeonDefinition::number).orElse(1) + 1;
        return edit(dungeonId, yaml -> {
            yaml.set("npc.id", npcId);
            yaml.set("npc.display-name", displayName);
            yaml.set("npc.unlocks-dungeon", next);
        });
    }

    public boolean removeNpc(String dungeonId) {
        return edit(dungeonId, yaml -> yaml.set("npc", null));
    }
}
