package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Locale;

/** Ajustes de config.yml editables desde el juego. */
public final class SettingsMenu extends Menu {

    private static final List<String> SCOPES = List.of("GLOBAL", "EXPEDITION");
    private static final List<String> ANNOUNCE = List.of("WORLD", "SERVER", "NONE");

    public SettingsMenu(DungeonsPlugin plugin) {
        super(plugin);
    }

    @Override
    protected Component title() { return Messages.color("&8Dungeons &7- Ajustes"); }

    @Override
    protected int size() { return 36; }

    @Override
    protected void build(Inventory inv) {
        FileConfiguration c = plugin.getConfig();

        inv.setItem(10, MenuItems.item(Material.CLOCK, "&bAlcance de cooldowns",
                "&7Actual: &f" + c.getString("bosses.cooldown-scope", "GLOBAL"), "",
                "&7GLOBAL: compartido por el servidor", "&7EXPEDITION: propio de cada expedición", "", "&eClic para cambiar"));
        inv.setItem(11, MenuItems.item(Material.COMPASS, "&bAlcance de ventanas",
                "&7Actual: &f" + c.getString("bosses.window-scope", "GLOBAL"), "",
                "&7GLOBAL: se abre para todos", "&7EXPEDITION: solo para quien participó", "", "&eClic para cambiar"));
        inv.setItem(12, toggle("&bBloquear spawn en cooldown", c.getBoolean("bosses.block-spawn-on-cooldown", true),
                "&7Cancela el spawn del boss mientras", "&7esté en cooldown (alcance GLOBAL)."));
        inv.setItem(13, toggle("&bBloquear spawn sin ventana", c.getBoolean("bosses.block-spawn-without-window", true),
                "&7Cancela el spawn de un boss que", "&7requiere ventana cerrada (alcance GLOBAL)."));
        inv.setItem(14, MenuItems.item(Material.OAK_SIGN, "&bAnuncios de muerte del boss",
                "&7Actual: &f" + c.getString("bosses.announce", "WORLD"), "",
                "&7WORLD: mundo de la dungeon", "&7SERVER: todo el servidor", "&7NONE: sin anuncio", "", "&eClic para cambiar"));

        inv.setItem(15, toggle("&bInventarios separados", c.getBoolean("expedition.separate-inventories", true),
                "&7Guarda tu inventario normal al empezar", "&7y lo devuelve al terminar la expedición."));
        inv.setItem(19, MenuItems.item(Material.ZOMBIE_HEAD, "&6Zonas: máximo de mobs vivos",
                "&7Por defecto: &f" + c.getInt("zones.default-max-alive", 6), "",
                "&7Se aplica a las zonas nuevas.", MenuItems.ADJUST_HINT));
        inv.setItem(20, MenuItems.item(Material.EGG, "&6Zonas: mobs por oleada",
                "&7Por defecto: &f" + c.getInt("zones.default-spawn-amount", 2), "",
                "&7Se aplica a las zonas nuevas.", MenuItems.ADJUST_HINT));
        inv.setItem(21, MenuItems.item(Material.CLOCK, "&6Zonas: segundos entre oleadas",
                "&7Por defecto: &f" + c.getInt("zones.default-interval-seconds", 15) + " s", "",
                "&7Se aplica a las zonas nuevas.", MenuItems.ADJUST_HINT));
        inv.setItem(22, MenuItems.item(Material.ENDER_EYE, "&6Zonas: radio de activación",
                "&7Por defecto: &f" + c.getDouble("zones.default-activation-radius", 40.0) + " bloques", "",
                "&7Los mobs solo aparecen si hay un jugador", "&7con expedición a menos de esta distancia.", MenuItems.ADJUST_HINT));

        inv.setItem(23, MenuItems.item(Material.PLAYER_HEAD, "&dGrupos: tamaño máximo",
                "&7Actual: &f" + c.getInt("parties.max-size", 5) + " jugadores", "", MenuItems.ADJUST_HINT));
        inv.setItem(24, MenuItems.item(Material.PAPER, "&dGrupos: caducidad de invitaciones",
                "&7Actual: &f" + c.getInt("parties.invite-expire-seconds", 60) + " s", "",
                "&7Cambio: 15 s", MenuItems.ADJUST_HINT));

        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    private org.bukkit.inventory.ItemStack toggle(String name, boolean value, String... description) {
        String[] lore = new String[description.length + 3];
        lore[0] = "&7Actual: " + (value ? "&aACTIVADO" : "&cDESACTIVADO");
        lore[1] = "";
        System.arraycopy(description, 0, lore, 2, description.length);
        lore[lore.length - 1] = "&eClic para cambiar";
        return MenuItems.item(value ? Material.LIME_DYE : Material.GRAY_DYE, name, lore);
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        switch (slot) {
            case 10 -> cycle("bosses.cooldown-scope", SCOPES);
            case 11 -> cycle("bosses.window-scope", SCOPES);
            case 12 -> toggleBool("bosses.block-spawn-on-cooldown");
            case 13 -> toggleBool("bosses.block-spawn-without-window");
            case 14 -> cycle("bosses.announce", ANNOUNCE);
            case 15 -> toggleBool("expedition.separate-inventories");
            case 19 -> adjustInt("zones.default-max-alive", 6, MenuItems.delta(click, 1), 1);
            case 20 -> adjustInt("zones.default-spawn-amount", 2, MenuItems.delta(click, 1), 1);
            case 21 -> adjustInt("zones.default-interval-seconds", 15, MenuItems.delta(click, 5), 1);
            case 22 -> adjustDouble("zones.default-activation-radius", 40.0, MenuItems.delta(click, 5), 5.0);
            case 23 -> adjustInt("parties.max-size", 5, MenuItems.delta(click, 1), 2);
            case 24 -> adjustInt("parties.invite-expire-seconds", 60, MenuItems.delta(click, 15), 15);
            case 31 -> new AdminMenu(plugin).open(player);
            default -> { }
        }
    }

    private void cycle(String path, List<String> options) {
        String current = plugin.getConfig().getString(path, options.get(0)).toUpperCase(Locale.ROOT);
        int next = (options.indexOf(current) + 1) % options.size();
        plugin.getConfig().set(path, options.get(next));
        saveAndRedraw();
    }

    private void toggleBool(String path) {
        plugin.getConfig().set(path, !plugin.getConfig().getBoolean(path, true));
        saveAndRedraw();
    }

    private void adjustInt(String path, int fallback, int delta, int min) {
        if (delta == 0) return;
        plugin.getConfig().set(path, Math.max(min, plugin.getConfig().getInt(path, fallback) + delta));
        saveAndRedraw();
    }

    private void adjustDouble(String path, double fallback, int delta, double min) {
        if (delta == 0) return;
        plugin.getConfig().set(path, Math.max(min, plugin.getConfig().getDouble(path, fallback) + delta));
        saveAndRedraw();
    }

    private void saveAndRedraw() {
        plugin.saveConfig();
        redraw();
    }
}
