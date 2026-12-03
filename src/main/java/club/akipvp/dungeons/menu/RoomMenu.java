package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.room.BossRoom;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.Selection;
import club.akipvp.dungeons.zone.ZoneVisualizer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Edicion de una sala de boss: llaves, reserva y boss asociado. */
public final class RoomMenu extends Menu {

    private final String dungeonId;
    private final String roomName;

    public RoomMenu(DungeonsPlugin plugin, String dungeonId, String roomName) {
        super(plugin);
        this.dungeonId = dungeonId;
        this.roomName = roomName;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Sala &7- " + roomName);
    }

    @Override
    protected int size() { return 36; }

    private Optional<BossRoom> room() {
        return plugin.rooms().get(dungeonId, roomName);
    }

    private ItemStack toggle(String name, boolean value, String... description) {
        String[] lore = new String[description.length + 3];
        lore[0] = "&7Actual: " + (value ? "&aACTIVADO" : "&cDESACTIVADO");
        lore[1] = "";
        System.arraycopy(description, 0, lore, 2, description.length);
        lore[lore.length - 1] = "&eClic para cambiar";
        return MenuItems.item(value ? Material.LIME_DYE : Material.GRAY_DYE, name, lore);
    }

    @Override
    protected void build(Inventory inv) {
        BossRoom r = room().orElse(null);
        if (r == null) return;

        inv.setItem(10, MenuItems.item(Material.TRIPWIRE_HOOK, "&bLlaves necesarias",
                "&7Actual: &f" + r.required() + " &7de &f" + r.keys().size(), "",
                "&7El grupo debe reunir esta cantidad de", "&7llaves distintas entre todos sus miembros.",
                "&7Un jugador solo debe tenerlas él mismo.", "", MenuItems.ADJUST_HINT));

        List<String> keyLore = new ArrayList<>();
        keyLore.add("&7Objetos de misión que cuentan como llave.");
        keyLore.add("");
        if (r.keys().isEmpty()) {
            keyLore.add("&c(sin llaves: cualquiera con expedición entra)");
        } else {
            r.keys().forEach(k -> keyLore.add("&7- &f" + k));
        }
        keyLore.add("");
        keyLore.add("&eClic izq: &7añadir &8· &eClic der: &7quitar la última");
        inv.setItem(11, MenuItems.item(Material.NAME_TAG, "&bLlaves de la sala", keyLore.toArray(new String[0])));

        inv.setItem(12, toggle("&bReserva para un solo grupo", r.exclusive(),
                "&7El primer grupo que entra bloquea la sala", "&7a los demás hasta que termine."));
        inv.setItem(13, toggle("&bGastar las llaves al entrar", r.consumeKeys(),
                "&7Si se activa, las llaves se consumen", "&7cuando el grupo abre la sala."));
        inv.setItem(14, MenuItems.item(Material.CLOCK, "&bLiberar reserva",
                "&7Actual: &f" + r.releaseSeconds() + " s", "",
                "&7Segundos sin nadie del grupo dentro", "&7para liberar la sala.", "", "&7Cambio: 10 s", MenuItems.ADJUST_HINT));
        inv.setItem(15, MenuItems.item(Material.WITHER_SKELETON_SKULL, "&bBoss de la sala",
                "&7Actual: &f" + (r.boss() == null ? "ninguno" : r.boss()), "",
                "&7Al morir este boss, la reserva se libera.", "", "&eClic para cambiar &7(escribes el ID; &fninguno &7para quitar)"));
        inv.setItem(16, MenuItems.item(Material.GOLDEN_AXE, "&bRedefinir área",
                "&7Tamaño actual: &f" + r.size(), "", "&eClic: &7usar la selección actual de la varita"));

        boolean claimed = plugin.rooms().isClaimed(dungeonId, roomName);
        inv.setItem(22, MenuItems.item(claimed ? Material.IRON_DOOR : Material.OAK_DOOR,
                "&bEstado: " + (claimed ? "&cOCUPADA" : "&aLIBRE"),
                claimed ? "&eClic: &7liberar la reserva ahora" : "&7Nadie ha reservado la sala."));
        inv.setItem(19, MenuItems.item(Material.SPYGLASS, "&bMostrar sala", "&7Dibuja los bordes con partículas."));
        inv.setItem(20, MenuItems.item(Material.ENDER_PEARL, "&bTeletransportarme", "&7Te lleva al centro de la sala."));
        inv.setItem(25, MenuItems.item(Material.BARRIER, "&cEliminar sala", "&7Shift + clic para confirmar."));
        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        BossRoom r = room().orElse(null);
        if (r == null) {
            new RoomsMenu(plugin, dungeonId).open(player);
            return;
        }
        switch (slot) {
            case 10 -> {
                int d = MenuItems.delta(click, 1);
                if (d != 0) {
                    r.setRequired(Math.max(1, Math.min(9, r.required() + d)));
                    changed();
                }
            }
            case 11 -> keys(player, r, click);
            case 12 -> {
                r.setExclusive(!r.exclusive());
                changed();
            }
            case 13 -> {
                r.setConsumeKeys(!r.consumeKeys());
                changed();
            }
            case 14 -> {
                int d = MenuItems.delta(click, 10);
                if (d != 0) {
                    r.setReleaseSeconds(Math.max(0, r.releaseSeconds() + d));
                    changed();
                }
            }
            case 15 -> bossLink(player, r);
            case 16 -> redefine(player, r);
            case 22 -> {
                plugin.rooms().release(dungeonId, roomName);
                redraw();
            }
            case 19 -> {
                player.closeInventory();
                ZoneVisualizer.show(plugin, player, r.world(), r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ());
                plugin.messages().send(player, "&7Mostrando la sala &f" + r.name() + "&7 unos segundos.");
            }
            case 20 -> {
                World world = Bukkit.getWorld(r.world());
                if (world == null) {
                    plugin.messages().send(player, "&cEl mundo de la sala no está cargado.");
                } else {
                    player.closeInventory();
                    player.teleportAsync(r.center(world));
                }
            }
            case 25 -> {
                if (click.isShiftClick()) {
                    plugin.rooms().remove(dungeonId, roomName);
                    plugin.messages().send(player, "&cSala eliminada.");
                    new RoomsMenu(plugin, dungeonId).open(player);
                } else {
                    plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar la sala.");
                }
            }
            case 31 -> new RoomsMenu(plugin, dungeonId).open(player);
            default -> { }
        }
    }

    private void changed() {
        plugin.rooms().save();
        redraw();
    }

    private void keys(Player player, BossRoom r, ClickType click) {
        if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
            if (!r.keys().isEmpty()) {
                r.keys().remove(r.keys().size() - 1);
                changed();
            }
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(dungeonId);
        String available = dungeon.map(d -> String.join(", ", d.questItems().keySet())).orElse("");
        plugin.prompts().ask(player, "&eEscribe el &fID del objeto de misión &eque cuenta como llave.\n&7Disponibles: &f" + available, text -> {
            if (dungeon.isEmpty() || !dungeon.get().questItems().containsKey(text)) {
                plugin.messages().send(player, "&cEse objeto no existe en esta Dungeon.");
            } else if (r.keys().contains(text)) {
                plugin.messages().send(player, "&cEsa llave ya está en la lista.");
            } else {
                r.keys().add(text);
                plugin.rooms().save();
                plugin.messages().send(player, "&aLlave añadida: &f" + text);
            }
            new RoomMenu(plugin, dungeonId, roomName).open(player);
        });
    }

    private void bossLink(Player player, BossRoom r) {
        Optional<DungeonDefinition> dungeon = plugin.registry().get(dungeonId);
        String available = dungeon.map(d -> String.join(", ", d.bosses().keySet())).orElse("");
        plugin.prompts().ask(player, "&eEscribe el &fID del boss &ede esta sala (o &fninguno&e).\n&7Disponibles: &f" + available, text -> {
            if (text.equalsIgnoreCase("ninguno")) {
                r.setBoss(null);
                plugin.rooms().save();
                plugin.messages().send(player, "&aBoss desvinculado.");
            } else if (dungeon.isEmpty() || !dungeon.get().bosses().containsKey(text)) {
                plugin.messages().send(player, "&cEse boss no existe en esta Dungeon.");
            } else {
                r.setBoss(text);
                plugin.rooms().save();
                plugin.messages().send(player, "&aBoss vinculado: &f" + text);
            }
            new RoomMenu(plugin, dungeonId, roomName).open(player);
        });
    }

    private void redefine(Player player, BossRoom r) {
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
        r.setBounds(selection);
        changed();
        plugin.messages().send(player, "&aÁrea actualizada: &f" + r.size());
    }
}
