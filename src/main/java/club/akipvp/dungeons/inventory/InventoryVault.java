package club.akipvp.dungeons.inventory;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * Inventarios separados: al empezar una expedicion el inventario normal del jugador se
 * guarda en disco y se vacia; cuando la expedicion termina (por la razon que sea) se le
 * devuelve. Sobrevive a reinicios y desconexiones.
 */
public final class InventoryVault {

    private final DungeonsPlugin plugin;
    private final File dir;

    public InventoryVault(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data/inventories");
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("expedition.separate-inventories", true);
    }

    private File file(UUID playerId) {
        return new File(dir, playerId + ".yml");
    }

    /** true si el jugador tiene su inventario normal guardado (esta en una expedicion con inventario aparte). */
    public boolean has(UUID playerId) {
        return file(playerId).exists();
    }

    /** Guarda el inventario normal en disco y lo vacia. Devuelve false si no se pudo guardar. */
    public boolean store(Player player) {
        UUID id = player.getUniqueId();
        if (has(id)) return true; // nunca se sobrescribe el original

        PlayerInventory inventory = player.getInventory();
        List<String> encoded = new ArrayList<>();
        for (ItemStack stack : inventory.getContents()) {
            encoded.add(stack == null || stack.getType().isAir()
                    ? "" : Base64.getEncoder().encodeToString(stack.serializeAsBytes()));
        }

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("contents", encoded);
        yaml.set("level", player.getLevel());
        yaml.set("exp", (double) player.getExp());
        try {
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("no se pudo crear " + dir);
            yaml.save(file(id));
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar el inventario de " + player.getName() + ": " + ex.getMessage());
            return false;
        }

        inventory.clear();
        player.setLevel(0);
        player.setExp(0f);
        return true;
    }

    /**
     * Devuelve el inventario original si ya no hay una expedicion activa.
     * No hace nada si el jugador esta muerto (se restaura al reaparecer).
     */
    public void restoreIfNeeded(Player player) {
        UUID id = player.getUniqueId();
        if (!has(id) || plugin.expeditions().has(id) || player.isDead()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file(id));
        List<String> encoded = yaml.getStringList("contents");

        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = new ItemStack[inventory.getSize()];
        for (int i = 0; i < encoded.size() && i < contents.length; i++) {
            String data = encoded.get(i);
            if (data.isEmpty()) continue;
            try {
                contents[i] = ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Objeto corrupto en el inventario guardado de " + player.getName() + " (slot " + i + ").");
            }
        }

        inventory.clear();
        inventory.setContents(contents);
        player.setLevel(yaml.getInt("level"));
        player.setExp((float) yaml.getDouble("exp"));

        if (!file(id).delete()) {
            plugin.getLogger().warning("No se pudo borrar el inventario guardado de " + player.getName());
        }
        plugin.messages().send(player, "&7Tu inventario original ha sido restaurado.");
    }
}
