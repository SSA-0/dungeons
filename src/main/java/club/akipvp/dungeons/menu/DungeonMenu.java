package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class DungeonMenu extends Menu {

    private final String dungeonId;

    public DungeonMenu(DungeonsPlugin plugin, String dungeonId) {
        super(plugin);
        this.dungeonId = dungeonId;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Dungeons &7- " + dungeonId);
    }

    @Override
    protected int size() { return 27; }

    private Optional<DungeonDefinition> dungeon() {
        return plugin.registry().get(dungeonId);
    }

    @Override
    protected void build(Inventory inv) {
        DungeonDefinition d = dungeon().orElse(null);
        if (d == null) return;

        List<BossDef> bosses = new ArrayList<>(d.bosses().values());
        for (int i = 0; i < bosses.size() && i < 7; i++) {
            BossDef b = bosses.get(i);
            inv.setItem(10 + i, MenuItems.item(
                    b.type() == DungeonDefinition.BossType.BOSS ? Material.WITHER_SKELETON_SKULL : Material.ZOMBIE_HEAD,
                    "&b" + b.displayName(),
                    "&7Tipo: &f" + b.type(),
                    "&7Mob: &f" + b.mythicMob(),
                    "&7Cooldown: &f" + b.cooldownSeconds() + " s",
                    "", "&eClic para editar"));
        }
        inv.setItem(22, MenuItems.item(Material.SPAWNER, "&6Zonas de mobs",
                "&7Zonas: &f" + plugin.zones().zonesOf(dungeonId).size(),
                "&7Mobs pequeños que aparecen en la dungeon.", "", "&eClic para abrir"));
        inv.setItem(24, MenuItems.item(Material.IRON_DOOR, "&6Salas de boss",
                "&7Salas: &f" + plugin.rooms().roomsOf(dungeonId).size(),
                "&7Acceso con llaves por grupo.", "", "&eClic para abrir"));
        inv.setItem(1, MenuItems.item(Material.BOOK, "&6Puzzles",
                "&7Puzzles: &f" + d.puzzles().size(), "&7Crear, nombrar y dar llaves.", "", "&eClic para abrir"));
        inv.setItem(2, MenuItems.item(Material.TRIPWIRE_HOOK, "&6Objetos y llaves",
                "&7Objetos: &f" + d.questItems().size(), "&7Crear llaves y objetos de misión.", "", "&eClic para abrir"));
        inv.setItem(3, MenuItems.item(Material.VILLAGER_SPAWN_EGG, "&6NPC de progresión",
                "&7NPC: &f" + (d.npc() == null ? "ninguno" : d.npc().id()),
                "&7Deja pasar a la siguiente dungeon.", "", "&eClic para abrir"));
        inv.setItem(5, MenuItems.item(Material.CHEST, "&6Kit inicial",
                "&7Objetos guardados: &f" + plugin.kits().count(dungeonId),
                d.number() == 1 ? "&7Se entrega al empezar la expedición." : "&7Solo se entrega en la Dungeon 1.", "",
                "&eShift + clic izq: &7guardar MI inventario como kit",
                "&eClic der: &7recibir el kit (prueba)",
                "&eShift + clic der: &7borrar el kit"));
        inv.setItem(6, MenuItems.item(Material.WRITTEN_BOOK, "&6NPC de bienvenida (guía)",
                "&7Páginas propias: &f" + plugin.welcome().customPages(dungeonId).size() + " &7(0 = automática)",
                "&7Conéctalo a tu NPC con:", "&f/dungeons npc welcome %player% " + dungeonId, "",
                "&eClic: &7ver la guía",
                "&eShift + izq: &7añadir una página",
                "&eClic der: &7quitar la última",
                "&eShift + der: &7volver a la automática"));
        inv.setItem(7, MenuItems.item(Material.WRITABLE_BOOK, "&6Revisar configuración",
                "&7Te dice qué falta por configurar.", "", "&eClic para revisar"));
        inv.setItem(4, MenuItems.item(Material.EMERALD, "&aAñadir boss",
                "&7Crea un boss nuevo en esta dungeon.", "&7Eliges su mob de MythicMobs.", "", "&eClic para añadir"));
        inv.setItem(20, MenuItems.item(Material.NAME_TAG, "&bCambiar nombre",
                "&7Actual: &f" + d.displayName(), "", "&eClic para cambiar"));
        inv.setItem(26, MenuItems.item(Material.ENDER_PEARL, "&bEntrada: mi posición",
                "&7Mundo: &f" + d.world(), "&7Guarda tu posición como entrada.", "", "&eClic estando en el mundo de la dungeon"));
        inv.setItem(18, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        DungeonDefinition d = dungeon().orElse(null);
        if (d == null) {
            player.closeInventory();
            return;
        }
        if (slot == 18) {
            new DungeonListMenu(plugin).open(player);
        } else if (slot == 24) {
            new RoomsMenu(plugin, dungeonId).open(player);
        } else if (slot == 22) {
            new ZonesMenu(plugin, dungeonId).open(player);
        } else if (slot == 1) {
            new PuzzlesMenu(plugin, dungeonId).open(player);
        } else if (slot == 2) {
            new ItemsMenu(plugin, dungeonId).open(player);
        } else if (slot == 3) {
            new NpcMenu(plugin, dungeonId).open(player);
        } else if (slot == 5) {
            kit(player, d, click);
        } else if (slot == 6) {
            welcome(player, d, click);
        } else if (slot == 7) {
            checklist(player, d);
        } else if (slot == 4) {
            addBoss(player);
        } else if (slot == 20) {
            rename(player);
        } else if (slot == 26) {
            setEntry(player, d);
        } else if (slot >= 10 && slot < 17) {
            List<BossDef> bosses = new ArrayList<>(d.bosses().values());
            int index = slot - 10;
            if (index < bosses.size()) {
                new BossMenu(plugin, dungeonId, bosses.get(index).id()).open(player);
            }
        }
    }

    private void rename(Player player) {
        plugin.prompts().ask(player, "&eEscribe el nuevo &fnombre visible &ede la dungeon (admite colores con &):", text -> {
            if (plugin.editor().set(dungeonId, "display-name", text)) {
                plugin.messages().send(player, "&aNombre actualizado.");
            }
            new DungeonMenu(plugin, dungeonId).open(player);
        });
    }

    private void setEntry(Player player, DungeonDefinition d) {
        if (!player.getWorld().getName().equals(d.world())) {
            plugin.messages().send(player, "&cDebes estar en el mundo de la dungeon (&f" + d.world() + "&c).");
            return;
        }
        if (plugin.editor().setEntry(dungeonId, player.getLocation())) {
            plugin.messages().send(player, "&aEntrada actualizada a tu posición.");
        }
    }

    private void addBoss(Player player) {
        plugin.prompts().ask(player, "&eEscribe el &fID &edel nuevo boss (letras, números, _ y -):", raw -> {
            String bossId = ZoneManager.sanitize(raw);
            boolean exists = plugin.registry().get(dungeonId).map(x -> x.bosses().containsKey(bossId)).orElse(false);
            if (exists) {
                plugin.messages().send(player, "&cYa existe un boss con ese ID.");
                new DungeonMenu(plugin, dungeonId).open(player);
                return;
            }
            if (plugin.zones().availableMobs().isEmpty()) {
                plugin.prompts().ask(player, "&eEscribe el &fID del mob de MythicMobs &edel boss:",
                        mob -> finishBoss(player, bossId, mob));
                return;
            }
            new MobPickerMenu(plugin, "Mob del boss " + bossId,
                    mob -> finishBoss(player, bossId, mob),
                    mob -> false, false,
                    p -> new DungeonMenu(plugin, dungeonId).open(p)).open(player);
        });
    }

    private void finishBoss(Player player, String bossId, String mob) {
        if (!plugin.zones().mobExists(mob)) {
            plugin.messages().send(player, "&cEse mob no existe en MythicMobs.");
            new DungeonMenu(plugin, dungeonId).open(player);
            return;
        }
        String base = "bosses." + bossId + ".";
        Map<String, Object> values = Map.<String, Object>of(
                base + "type", "BOSS",
                base + "display-name", "&f" + bossId,
                base + "mythic-mob", mob,
                base + "cooldown-seconds", 300,
                base + "min-damage", 1);
        if (plugin.editor().setAll(dungeonId, values)) {
            plugin.messages().send(player, "&aBoss creado. Ajusta su cooldown, tipo y daño mínimo.");
            new BossMenu(plugin, dungeonId, bossId).open(player);
        } else {
            new DungeonMenu(plugin, dungeonId).open(player);
        }
    }

    private void kit(Player player, DungeonDefinition d, ClickType click) {
        switch (click) {
            case SHIFT_LEFT -> {
                int saved = plugin.kits().saveFromInventory(dungeonId, player);
                plugin.messages().send(player, "&aKit guardado: &f" + saved + " &aobjetos de tu inventario actual.");
            }
            case RIGHT -> {
                int given = plugin.kits().give(player, d, false);
                if (given == 0) plugin.messages().send(player, "&cEsta dungeon no tiene kit guardado.");
            }
            case SHIFT_RIGHT -> {
                plugin.kits().clear(dungeonId);
                plugin.messages().send(player, "&cKit eliminado.");
            }
            default -> plugin.messages().send(player,
                    "&7Prepara tu inventario como quieras que sea el kit y usa &fShift + clic izquierdo&7.");
        }
        redraw();
    }

    private void welcome(Player player, DungeonDefinition d, ClickType click) {
        List<String> pages = new ArrayList<>(plugin.welcome().customPages(dungeonId));
        switch (click) {
            case SHIFT_LEFT -> plugin.prompts().ask(player,
                    "&eEscribe el texto de la nueva página.\n&7Usa &f| &7para saltos de línea y &f& &7para colores "
                            + "(en un libro van bien los oscuros: &0 &8 &1 &4).", text -> {
                        pages.add(text.replace("|", "\n"));
                        plugin.editor().set(dungeonId, "welcome.pages", pages);
                        plugin.messages().send(player, "&aPágina añadida (" + pages.size() + ").");
                        new DungeonMenu(plugin, dungeonId).open(player);
                    });
            case RIGHT -> {
                if (!pages.isEmpty()) {
                    pages.remove(pages.size() - 1);
                    plugin.editor().set(dungeonId, "welcome.pages", pages.isEmpty() ? null : pages);
                    plugin.messages().send(player, "&cÚltima página quitada.");
                }
                redraw();
            }
            case SHIFT_RIGHT -> {
                plugin.editor().set(dungeonId, "welcome.pages", null);
                plugin.messages().send(player, "&aGuía restaurada a la automática.");
                redraw();
            }
            default -> {
                player.closeInventory();
                plugin.welcome().open(player, d);
            }
        }
    }

    private void line(Player player, boolean ok, String text) {
        plugin.messages().raw(player, (ok ? "&a✓ &7" : "&e! &7") + text);
    }

    /** Resume que esta configurado y que falta. */
    private void checklist(Player player, DungeonDefinition d) {
        plugin.messages().raw(player, "&8&m--------------------------------");
        plugin.messages().raw(player, "&b&lREVISIÓN &7- " + d.displayName());

        boolean worldOk = Bukkit.getWorld(d.world()) != null;
        line(player, worldOk, "Mundo &f" + d.world() + (worldOk ? "" : " &c(no está cargado)"));
        line(player, true, "Entrada definida");

        List<String> badMobs = d.bosses().values().stream()
                .filter(b -> !plugin.zones().mobExists(b.mythicMob()))
                .map(b -> b.id() + " (" + b.mythicMob() + ")").toList();
        line(player, !d.bosses().isEmpty() && badMobs.isEmpty(), "Bosses: &f" + d.bosses().size()
                + (badMobs.isEmpty() ? "" : " &c- mob que no existe en MythicMobs: " + String.join(", ", badMobs)));

        long keys = d.questItems().keySet().stream().filter(k -> k.startsWith("key")).count();
        line(player, !d.puzzles().isEmpty(), "Puzzles: &f" + d.puzzles().size());
        line(player, keys > 0, "Llaves: &f" + keys);
        line(player, !plugin.rooms().roomsOf(d.id()).isEmpty(), "Salas de boss: &f" + plugin.rooms().roomsOf(d.id()).size());
        line(player, !plugin.zones().zonesOf(d.id()).isEmpty(), "Zonas de mobs: &f" + plugin.zones().zonesOf(d.id()).size());
        line(player, plugin.kits().count(d.id()) > 0 || d.number() != 1, "Kit inicial: &f" + plugin.kits().count(d.id()) + " objetos");

        DungeonDefinition.NpcDef npc = d.npc();
        if (npc == null) {
            line(player, false, "NPC de progresión: &fninguno &7(la última dungeon no lo necesita)");
        } else {
            boolean next = plugin.registry().byNumber(npc.unlocksDungeon()).isPresent();
            line(player, next, "NPC: &f" + npc.id() + " &7→ Dungeon " + npc.unlocksDungeon() + (next ? "" : " &e(aún no existe)"));
        }
        plugin.messages().raw(player, "&8&m--------------------------------");
    }
}
