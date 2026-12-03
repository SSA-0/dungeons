package club.akipvp.dungeons.expedition;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Guarda las expediciones activas en plugins/Dungeons/data/expeditions.yml */
final class ExpeditionStorage {

    private final DungeonsPlugin plugin;
    private final File file;

    ExpeditionStorage(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/expeditions.yml");
    }

    Map<UUID, Expedition> load() {
        Map<UUID, Expedition> result = new HashMap<>();
        if (!file.exists()) return result;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("expeditions");
        if (section == null) return result;

        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                int id = section.getInt(key + ".id");
                int dungeon = section.getInt(key + ".dungeon", 1);
                long started = section.getLong(key + ".started", System.currentTimeMillis());
                Expedition expedition = new Expedition(uuid, id, dungeon, started);
                for (String puzzleId : section.getStringList(key + ".puzzles")) {
                    expedition.markPuzzleCompleted(puzzleId);
                }
                ConfigurationSection damage = section.getConfigurationSection(key + ".boss-damage");
                if (damage != null) {
                    for (String bossId : damage.getKeys(false)) expedition.addBossDamage(bossId, damage.getDouble(bossId));
                }
                for (String bossId : section.getStringList(key + ".boss-defeated")) expedition.markBossDefeated(bossId);
                for (String bossId : section.getStringList(key + ".boss-rewarded")) expedition.markBossRewarded(bossId);
                ConfigurationSection cooldowns = section.getConfigurationSection(key + ".boss-cooldowns");
                if (cooldowns != null) {
                    for (String bossId : cooldowns.getKeys(false)) expedition.setBossCooldown(bossId, cooldowns.getLong(bossId));
                }
                ConfigurationSection windows = section.getConfigurationSection(key + ".windows");
                if (windows != null) {
                    for (String windowId : windows.getKeys(false)) expedition.setWindow(windowId, windows.getLong(windowId));
                }
                result.put(uuid, expedition);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("expeditions.yml: entrada invalida '" + key + "', se ignora.");
            }
        }
        return result;
    }

    void save(Collection<Expedition> expeditions) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Expedition e : expeditions) {
            String base = "expeditions." + e.playerId() + ".";
            yaml.set(base + "id", e.id());
            yaml.set(base + "dungeon", e.dungeonNumber());
            yaml.set(base + "started", e.startedAt());
            yaml.set(base + "puzzles", new ArrayList<>(e.completedPuzzles()));
            e.bossDamages().forEach((id, value) -> yaml.set(base + "boss-damage." + id, value));
            yaml.set(base + "boss-defeated", new ArrayList<>(e.defeatedBosses()));
            yaml.set(base + "boss-rewarded", new ArrayList<>(e.rewardedBosses()));
            e.bossCooldowns().forEach((id, value) -> yaml.set(base + "boss-cooldowns." + id, value));
            e.windows().forEach((id, value) -> yaml.set(base + "windows." + id, value));
        }

        try {
            File parent = file.getParentFile();
            if (!parent.exists() && !parent.mkdirs()) {
                throw new IOException("no se pudo crear " + parent);
            }
            // Escribe a un temporal y lo mueve: evita dejar el archivo a medias.
            File tmp = new File(parent, "expeditions.yml.tmp");
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar expeditions.yml: " + ex.getMessage());
        }
    }
}
