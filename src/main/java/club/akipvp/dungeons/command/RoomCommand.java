package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.room.BossRoom;
import club.akipvp.dungeons.room.RoomManager;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.ZoneManager;
import club.akipvp.dungeons.zone.ZoneVisualizer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** /dungeons room ...  (salas de boss; el resto se edita en /dungeons admin). */
final class RoomCommand {

    private static final String LINE = "&8&m--------------------------------";
    private static final List<String> SUBS = List.of("create", "remove", "list", "show");

    private final DungeonsPlugin plugin;

    RoomCommand(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() { return plugin.messages(); }

    void handle(CommandSender sender, String label, String[] args) {
        String sub = args.length < 2 ? "help" : args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> create(sender, label, args);
            case "remove" -> remove(sender, label, args);
            case "list" -> list(sender, label, args);
            case "show" -> show(sender, label, args);
            default -> {
                msg().raw(sender, LINE);
                msg().raw(sender, "&b&lDUNGEONS &7- SALAS DE BOSS");
                msg().raw(sender, "&f/" + label + " wand &7→ Marca la sala con la varita");
                msg().raw(sender, "&f/" + label + " room create <dungeon> <nombre>");
                msg().raw(sender, "&f/" + label + " room remove <dungeon> <nombre>");
                msg().raw(sender, "&f/" + label + " room list <dungeon>");
                msg().raw(sender, "&f/" + label + " room show <dungeon> <nombre>");
                msg().raw(sender, "&7Llaves, reserva y boss se editan en &f/" + label + " admin &7→ Dungeons → Salas de boss");
                msg().raw(sender, LINE);
            }
        }
    }

    private void create(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        if (args.length < 4) {
            msg().send(player, "&cUso: /" + label + " room create <dungeon> <nombre>");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(args[2].toLowerCase(Locale.ROOT));
        if (dungeon.isEmpty()) {
            msg().send(player, "&cEsa dungeon no existe.");
            return;
        }
        RoomManager.CreateResult result = plugin.rooms().create(dungeon.get(), args[3],
                plugin.wands().selection(player.getUniqueId()));
        switch (result) {
            case CREATED -> msg().send(player, "&aSala &f" + ZoneManager.sanitize(args[3])
                    + " &acreada. Ajusta llaves y reserva en &f/" + label + " admin&a.");
            case EXISTS -> msg().send(player, "&cYa existe una sala con ese nombre.");
            case BAD_SELECTION -> msg().send(player, "&cMarca primero dos esquinas con la varita (&f/" + label + " wand&c).");
            case WRONG_WORLD -> msg().send(player, "&cLa selección debe estar en el mundo &f" + dungeon.get().world() + "&c.");
        }
    }

    private void remove(CommandSender sender, String label, String[] args) {
        if (args.length < 4) {
            msg().send(sender, "&cUso: /" + label + " room remove <dungeon> <nombre>");
            return;
        }
        boolean removed = plugin.rooms().remove(args[2].toLowerCase(Locale.ROOT), ZoneManager.sanitize(args[3]));
        msg().send(sender, removed ? "&aSala eliminada." : "&cEsa sala no existe.");
    }

    private void list(CommandSender sender, String label, String[] args) {
        if (args.length < 3) {
            msg().send(sender, "&cUso: /" + label + " room list <dungeon>");
            return;
        }
        String dungeonId = args[2].toLowerCase(Locale.ROOT);
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&lSALAS &7- " + dungeonId);
        for (BossRoom r : plugin.rooms().roomsOf(dungeonId)) {
            msg().raw(sender, (plugin.rooms().isClaimed(dungeonId, r.name()) ? "&c● " : "&a● ") + "&f" + r.name()
                    + " &8- &7" + r.size() + " &8- &7llaves: " + r.required() + "/" + r.keys().size());
        }
        msg().raw(sender, LINE);
    }

    private void show(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        if (args.length < 4) {
            msg().send(player, "&cUso: /" + label + " room show <dungeon> <nombre>");
            return;
        }
        Optional<BossRoom> room = plugin.rooms().get(args[2].toLowerCase(Locale.ROOT), ZoneManager.sanitize(args[3]));
        if (room.isEmpty()) {
            msg().send(player, "&cEsa sala no existe.");
            return;
        }
        BossRoom r = room.get();
        ZoneVisualizer.show(plugin, player, r.world(), r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ());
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
        if (args.length == 4 && (args[1].equalsIgnoreCase("remove") || args[1].equalsIgnoreCase("show"))) {
            return plugin.rooms().roomsOf(args[2].toLowerCase(Locale.ROOT)).stream().map(BossRoom::name)
                    .filter(s -> s.startsWith(typed)).toList();
        }
        return List.of();
    }
}
