package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.SpawnZone;
import club.akipvp.dungeons.zone.ZoneManager;
import club.akipvp.dungeons.zone.ZoneVisualizer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** /dungeons zone ...  (alternativa por comando al menu de zonas). */
final class ZoneCommand {

    private static final String LINE = "&8&m--------------------------------";
    private static final List<String> SUBS = List.of("create", "remove", "list", "show", "tp");

    private final DungeonsPlugin plugin;

    ZoneCommand(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() { return plugin.messages(); }

    void handle(CommandSender sender, String label, String[] args) {
        String sub = args.length < 2 ? "help" : args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> create(sender, label, args);
            case "remove" -> remove(sender, label, args);
            case "list" -> list(sender, label, args);
            case "show" -> showOrTp(sender, label, args, true);
            case "tp" -> showOrTp(sender, label, args, false);
            default -> {
                msg().raw(sender, LINE);
                msg().raw(sender, "&b&lDUNGEONS &7- ZONAS DE MOBS");
                msg().raw(sender, "&f/" + label + " wand &7→ Varita para marcar la zona");
                msg().raw(sender, "&f/" + label + " zone create <dungeon> <nombre> <mob>");
                msg().raw(sender, "&f/" + label + " zone remove <dungeon> <nombre>");
                msg().raw(sender, "&f/" + label + " zone list <dungeon>");
                msg().raw(sender, "&f/" + label + " zone show|tp <dungeon> <nombre>");
                msg().raw(sender, "&7Tip: &f/" + label + " admin &7→ Dungeons → Zonas de mobs");
                msg().raw(sender, LINE);
            }
        }
    }

    private void create(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        if (args.length < 5) {
            msg().send(player, "&cUso: /" + label + " zone create <dungeon> <nombre> <mob>");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(args[2].toLowerCase(Locale.ROOT));
        if (dungeon.isEmpty()) {
            msg().send(player, "&cEsa dungeon no existe.");
            return;
        }
        ZoneManager.CreateResult result = plugin.zones().create(dungeon.get(), args[3],
                plugin.wands().selection(player.getUniqueId()), args[4]);
        switch (result) {
            case CREATED -> msg().send(player, "&aZona &f" + ZoneManager.sanitize(args[3]) + " &acreada. Edítala en &f/" + label + " admin&a.");
            case EXISTS -> msg().send(player, "&cYa existe una zona con ese nombre.");
            case BAD_SELECTION -> msg().send(player, "&cMarca primero dos esquinas con la varita (&f/" + label + " wand&c).");
            case WRONG_WORLD -> msg().send(player, "&cLa selección debe estar en el mundo &f" + dungeon.get().world() + "&c.");
            case UNKNOWN_MOB -> msg().send(player, "&cEse mob no existe en MythicMobs.");
        }
    }

    private void remove(CommandSender sender, String label, String[] args) {
        if (args.length < 4) {
            msg().send(sender, "&cUso: /" + label + " zone remove <dungeon> <nombre>");
            return;
        }
        boolean removed = plugin.zones().remove(args[2].toLowerCase(Locale.ROOT), ZoneManager.sanitize(args[3]));
        msg().send(sender, removed ? "&aZona eliminada." : "&cEsa zona no existe.");
    }

    private void list(CommandSender sender, String label, String[] args) {
        if (args.length < 3) {
            msg().send(sender, "&cUso: /" + label + " zone list <dungeon>");
            return;
        }
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&lZONAS &7- " + args[2]);
        for (SpawnZone z : plugin.zones().zonesOf(args[2].toLowerCase(Locale.ROOT))) {
            msg().raw(sender, (z.enabled() ? "&a● " : "&c● ") + "&f" + z.name()
                    + " &8- &7" + z.size() + " &8- &7" + String.join(", ", z.mobs()));
        }
        msg().raw(sender, LINE);
    }

    private void showOrTp(CommandSender sender, String label, String[] args, boolean show) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        if (args.length < 4) {
            msg().send(player, "&cUso: /" + label + " zone " + (show ? "show" : "tp") + " <dungeon> <nombre>");
            return;
        }
        Optional<SpawnZone> zone = plugin.zones().get(args[2].toLowerCase(Locale.ROOT), ZoneManager.sanitize(args[3]));
        if (zone.isEmpty()) {
            msg().send(player, "&cEsa zona no existe.");
            return;
        }
        if (show) {
            ZoneVisualizer.show(plugin, player, zone.get());
            return;
        }
        World world = Bukkit.getWorld(zone.get().world());
        if (world == null) {
            msg().send(player, "&cEl mundo de la zona no está cargado.");
            return;
        }
        player.teleportAsync(zone.get().center(world));
    }

    List<String> complete(String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return SUBS.stream().filter(s -> s.startsWith(typed)).toList();
        }
        if (args.length == 3) {
            return plugin.registry().all().stream().map(DungeonDefinition::id)
                    .filter(s -> s.startsWith(typed)).toList();
        }
        if (args.length == 4 && !args[1].equalsIgnoreCase("create") && !args[1].equalsIgnoreCase("list")) {
            return plugin.zones().zonesOf(args[2].toLowerCase(Locale.ROOT)).stream().map(SpawnZone::name)
                    .filter(s -> s.startsWith(typed)).toList();
        }
        return List.of();
    }
}
