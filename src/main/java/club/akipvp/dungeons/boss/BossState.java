package club.akipvp.dungeons.boss;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Cooldowns y ventanas GLOBALES (compartidos por todo el servidor).
 * Se guardan como marca de tiempo en milisegundos en data/bosses.yml,
 * asi sobreviven a reinicios.
 */
public final class BossState {

    private final DungeonsPlugin plugin;
    private final File file;
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<String, Long> windows = new HashMap<>();

    public BossState(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/bosses.yml");
    }

    // ---------------- persistencia ----------------

    public void load() {
        cooldowns.clear();
        windows.clear();
        if (!file.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        readInto(yaml.getConfigurationSection("cooldowns"), cooldowns);
        readInto(yaml.getConfigurationSection("windows"), windows);
    }

    private static void readInto(ConfigurationSection section, Map<String, Long> target) {
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            target.put(key, section.getLong(key));
        }
    }

    public void save() {
        long now = System.currentTimeMillis();
        YamlConfiguration yaml = new YamlConfiguration();
        cooldowns.forEach((key, until) -> {
            if (until > now) yaml.set("cooldowns." + key, until);
        });
        windows.forEach((key, until) -> {
            if (until > now) yaml.set("windows." + key, until);
        });

        try {
            File parent = file.getParentFile();
            if (!parent.exists() && !parent.mkdirs()) {
                throw new IOException("no se pudo crear " + parent);
            }
            File tmp = new File(parent, "bosses.yml.tmp");
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar bosses.yml: " + ex.getMessage());
        }
    }

    // ---------------- cooldowns ----------------

    public void startCooldown(String key, int seconds) {
        cooldowns.put(key, System.currentTimeMillis() + seconds * 1000L);
    }

    public boolean isOnCooldown(String key) {
        return remaining(cooldowns, key) > 0;
    }

    public long cooldownRemaining(String key) {
        return remaining(cooldowns, key);
    }

    public void clearCooldown(String key) {
        cooldowns.remove(key);
    }

    // ---------------- ventanas ----------------

    public void openWindow(String key, int seconds) {
        windows.put(key, System.currentTimeMillis() + seconds * 1000L);
    }

    public void closeWindow(String key) {
        windows.remove(key);
    }

    public boolean isWindowOpen(String key) {
        return remaining(windows, key) > 0;
    }

    public long windowRemaining(String key) {
        return remaining(windows, key);
    }

    public void clearAll() {
        cooldowns.clear();
        windows.clear();
        save();
    }

    /** Segundos restantes (redondeado hacia arriba); 0 si no hay o ya vencio. */
    private static long remaining(Map<String, Long> map, String key) {
        Long until = map.get(key);
        if (until == null) return 0;
        long millis = until - System.currentTimeMillis();
        if (millis <= 0) {
            map.remove(key);
            return 0;
        }
        return (millis + 999) / 1000;
    }
}
