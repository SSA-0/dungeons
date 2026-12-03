package club.akipvp.dungeons.kit;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.io.IOException;
import java.util.Base64;

/**
 * Kit inicial de cada dungeon. El admin lo crea con su propio inventario
 * (menu de la dungeon) y se entrega al empezar la expedicion.
 */
public final class KitService {

    private final DungeonsPlugin plugin;
    private final File file;

    public KitService(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/kits.yml");
    }

    private YamlConfiguration load() {
        return file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
    }

    private void write(YamlConfiguration yaml) {
        try {
            File parent = file.getParentFile();
            if (!parent.exists() && !parent.mkdirs()) throw new IOException("no se pudo crear " + parent);
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar kits.yml: " + ex.getMessage());
        }
    }

    public int count(String dungeonId) {
        ConfigurationSection section = load().getConfigurationSection("kits." + dungeonId);
        return section == null ? 0 : section.getKeys(false).size();
    }

    /** Guarda como kit todo el inventario actual del jugador (respeta los slots). Devuelve cuantos objetos. */
    public int saveFromInventory(String dungeonId, Player player) {
        YamlConfiguration yaml = load();
        yaml.set("kits." + dungeonId, null);

        int count = 0;
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (stack == null || stack.getType().isAir()) continue;
            yaml.set("kits." + dungeonId + "." + slot, Base64.getEncoder().encodeToString(stack.serializeAsBytes()));
            count++;
        }
        write(yaml);
        return count;
    }

    public void clear(String dungeonId) {
        YamlConfiguration yaml = load();
        yaml.set("kits." + dungeonId, null);
        write(yaml);
    }

    /**
     * Entrega el kit. Con exactSlots coloca cada objeto en su slot original (inventario vacio);
     * si no, los anade al inventario y suelta lo que no quepa. Devuelve cuantos objetos dio.
     */
    public int give(Player player, DungeonDefinition dungeon, boolean exactSlots) {
        ConfigurationSection section = load().getConfigurationSection("kits." + dungeon.id());
        if (section == null) return 0;

        PlayerInventory inventory = player.getInventory();
        int given = 0;
        for (String key : section.getKeys(false)) {
            int slot;
            try {
                slot = Integer.parseInt(key);
            } catch (NumberFormatException ex) {
                continue;
            }
            String data = section.getString(key);
            if (data == null) continue;

            ItemStack stack;
            try {
                stack = ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
            } catch (RuntimeException ex) {
                continue;
            }

            if (exactSlots && slot >= 0 && slot < inventory.getSize()) {
                inventory.setItem(slot, stack);
            } else {
                for (ItemStack left : inventory.addItem(stack).values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), left);
                }
            }
            given++;
        }
        if (given > 0) plugin.messages().send(player, "&aHas recibido el kit inicial de la dungeon.");
        return given;
    }
}
