package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.Selection;
import club.akipvp.dungeons.zone.SpawnZone;
import club.akipvp.dungeons.zone.ZoneVisualizer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Edicion de una zona de mobs. */
public final class ZoneMenu extends Menu {

    private final String dungeonId;
    private final String zoneName;

    public ZoneMenu(DungeonsPlugin plugin, String dungeonId, String zoneName) {
        super(plugin);
        this.dungeonId = dungeonId;
        this.zoneName = zoneName;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Zona &7- " + zoneName);
    }

    @Override
    protected int size() { return 36; }

    private Optional<SpawnZone> zone() {
        return plugin.zones().get(dungeonId, zoneName);
    }

    @Override
    protected void build(Inventory inv) {
        SpawnZone z = zone().orElse(null);
        if (z == null) return;

        inv.setItem(10, MenuItems.item(z.enabled() ? Material.LIME_DYE : Material.RED_DYE,
                "&bEstado: " + (z.enabled() ? "&aACTIVA" : "&cDESACTIVADA"), "", "&eClic para cambiar"));
        inv.setItem(11, MenuItems.item(Material.ZOMBIE_HEAD, "&bMáximo de mobs vivos",
                "&7Actual: &f" + z.maxAlive(), "", MenuItems.ADJUST_HINT));
        inv.setItem(12, MenuItems.item(Material.EGG, "&bCantidad por aparición",
                "&7Actual: &f" + z.spawnAmount(), "&7Mobs que aparecen cada vez.", "", MenuItems.ADJUST_HINT));
        inv.setItem(13, MenuItems.item(Material.CLOCK, "&bTiempo para reaparecer",
                "&7Actual: &f" + z.intervalSeconds() + " s", "&7Segundos entre una aparición y la siguiente.", "", "&7Cambio: 5 s", MenuItems.ADJUST_HINT));
        inv.setItem(14, MenuItems.item(Material.ENDER_EYE, "&bRadio de activación",
                "&7Actual: &f" + z.activationRadius() + " bloques", "",
                "&7Solo aparecen mobs si hay un jugador", "&7con expedición a menos de esta distancia.",
                "", "&7Cambio: 5", MenuItems.ADJUST_HINT));

        List<String> mobLore = new ArrayList<>();
        mobLore.add("&7Se elige uno al azar en cada aparición.");
        mobLore.add("");
        if (z.mobs().isEmpty()) {
            mobLore.add("&c(sin mobs: no aparecerá nada)");
        } else {
            z.mobs().forEach(m -> mobLore.add("&7- &f" + m));
        }
        mobLore.add("");
        mobLore.add("&eClic izq: &7elegir de la lista de MythicMobs");
        mobLore.add("&eClic der: &7quitar el último");
        mobLore.add("&eShift + izq: &7escribir un ID a mano");
        inv.setItem(15, MenuItems.item(Material.NAME_TAG, "&bMobs de MythicMobs", mobLore.toArray(new String[0])));

        inv.setItem(16, MenuItems.item(Material.GOLDEN_AXE, "&bRedefinir área",
                "&7Tamaño actual: &f" + z.size(), "",
                "&eClic: &7usar la selección actual de la varita"));
        inv.setItem(19, MenuItems.item(Material.SPYGLASS, "&bMostrar zona", "&7Dibuja los bordes con partículas."));
        inv.setItem(20, MenuItems.item(Material.ENDER_PEARL, "&bTeletransportarme", "&7Te lleva al centro de la zona."));
        inv.setItem(25, MenuItems.item(Material.BARRIER, "&cEliminar zona", "&7Shift + clic para confirmar."));
        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        SpawnZone z = zone().orElse(null);
        if (z == null) {
            new ZonesMenu(plugin, dungeonId).open(player);
            return;
        }
        switch (slot) {
            case 10 -> {
                z.setEnabled(!z.enabled());
                changed();
            }
            case 11 -> {
                int d = MenuItems.delta(click, 1);
                if (d != 0) {
                    z.setMaxAlive(Math.max(1, z.maxAlive() + d));
                    changed();
                }
            }
            case 12 -> {
                int d = MenuItems.delta(click, 1);
                if (d != 0) {
                    z.setSpawnAmount(Math.max(1, z.spawnAmount() + d));
                    changed();
                }
            }
            case 13 -> {
                int d = MenuItems.delta(click, 5);
                if (d != 0) {
                    z.setIntervalSeconds(Math.max(1, z.intervalSeconds() + d));
                    changed();
                }
            }
            case 14 -> {
                int d = MenuItems.delta(click, 5);
                if (d != 0) {
                    z.setActivationRadius(Math.max(5.0, z.activationRadius() + d));
                    changed();
                }
            }
            case 15 -> mobs(player, z, click);
            case 16 -> redefine(player, z);
            case 19 -> {
                player.closeInventory();
                ZoneVisualizer.show(plugin, player, z);
                plugin.messages().send(player, "&7Mostrando la zona &f" + z.name() + "&7 unos segundos.");
            }
            case 20 -> teleport(player, z);
            case 25 -> {
                if (click.isShiftClick()) {
                    plugin.zones().remove(dungeonId, zoneName);
                    plugin.messages().send(player, "&cZona eliminada.");
                    new ZonesMenu(plugin, dungeonId).open(player);
                } else {
                    plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar la zona.");
                }
            }
            case 31 -> new ZonesMenu(plugin, dungeonId).open(player);
            default -> { }
        }
    }

    private void changed() {
        plugin.zones().save();
        redraw();
    }

    private void mobs(Player player, SpawnZone z, ClickType click) {
        if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
            if (!z.mobs().isEmpty()) {
                z.mobs().remove(z.mobs().size() - 1);
                changed();
            }
            return;
        }
        // Sin lista de MythicMobs (o con Shift) se escribe el ID a mano.
        if (click == ClickType.SHIFT_LEFT || plugin.zones().availableMobs().isEmpty()) {
            plugin.prompts().ask(player, "&eEscribe el &fID del mob de MythicMobs &ea añadir a &f" + z.name() + "&e:", text -> {
                if (!plugin.zones().mobExists(text)) {
                    plugin.messages().send(player, "&cEse mob no existe en MythicMobs.");
                } else {
                    z.mobs().add(text);
                    plugin.zones().save();
                    plugin.messages().send(player, "&aMob añadido: &f" + text);
                }
                new ZoneMenu(plugin, dungeonId, zoneName).open(player);
            });
            return;
        }
        // Lista de MythicMobs: clic para añadir o quitar; el menu sigue abierto.
        new MobPickerMenu(plugin, "Mobs de " + zoneName,
                mob -> {
                    SpawnZone current = zone().orElse(null);
                    if (current == null) return;
                    if (!current.mobs().remove(mob)) current.mobs().add(mob);
                    plugin.zones().save();
                },
                mob -> zone().map(zone -> zone.mobs().contains(mob)).orElse(false),
                true,
                p -> new ZoneMenu(plugin, dungeonId, zoneName).open(p)).open(player);
    }

    private void redefine(Player player, SpawnZone z) {
        Selection selection = plugin.wands().selection(player.getUniqueId());
        if (!selection.complete()) {
            plugin.messages().send(player, "&cMarca primero dos esquinas con la varita.");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(dungeonId);
        if (dungeon.isEmpty() || !selection.world().equals(dungeon.get().world())) {
            plugin.messages().send(player, "&cLa selección debe estar en el mundo de la dungeon.");
            return;
        }
        z.setBounds(selection);
        changed();
        plugin.messages().send(player, "&aÁrea actualizada: &f" + z.size());
    }

    private void teleport(Player player, SpawnZone z) {
        World world = Bukkit.getWorld(z.world());
        if (world == null) {
            plugin.messages().send(player, "&cEl mundo de la zona no está cargado.");
            return;
        }
        Location center = z.center(world);
        player.closeInventory();
        player.teleportAsync(center);
    }
}
