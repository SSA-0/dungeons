package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Atajos cortos: /dstart /dinfo /dguide /dparty /dkey /dadmin /dwand. Reenvian a /dungeons. */
public final class ShortcutCommands implements CommandExecutor, TabCompleter {

    private final DungeonsPlugin plugin;
    private final DungeonsCommand main;

    public ShortcutCommands(DungeonsPlugin plugin, DungeonsCommand main) {
        this.plugin = plugin;
        this.main = main;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "dstart" -> run(sender, command, "start");
            case "dinfo" -> run(sender, command, "info");
            case "dadmin" -> run(sender, command, "admin");
            case "dwand" -> run(sender, command, "wand");
            case "dguide" -> run(sender, command, prepend("guide", args));
            case "dparty" -> run(sender, command, prepend("party", args));
            case "dkey" -> key(sender, command, args);
            default -> { }
        }
        return true;
    }

    private void run(CommandSender sender, Command command, String... args) {
        main.onCommand(sender, command, "dungeons", args);
    }

    private static String[] prepend(String first, String[] rest) {
        String[] result = new String[rest.length + 1];
        result[0] = first;
        System.arraycopy(rest, 0, result, 1, rest.length);
        return result;
    }

    /** /dkey <llave|all> [jugador]: da una llave (admite nombres cortos: fire -> key_fire). */
    private void key(CommandSender sender, Command command, String[] args) {
        if (args.length == 0) {
            plugin.messages().send(sender, "&cUso: /dkey <llave|all> [jugador]  &7(ej: /dkey fire Santiago)");
            return;
        }
        Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
        if (target == null) {
            plugin.messages().send(sender, "&cIndica un jugador conectado: /dkey <llave|all> <jugador>");
            return;
        }
        if (args[0].equalsIgnoreCase("all")) {
            for (String keyId : keysOf(target)) {
                run(sender, command, "item", "give", target.getName(), keyId);
            }
            return;
        }
        run(sender, command, "item", "give", target.getName(), args[0]);
    }

    private List<String> keysOf(Player target) {
        return plugin.expeditions().get(target.getUniqueId())
                .flatMap(e -> plugin.registry().byNumber(e.dungeonNumber()))
                .map(d -> d.questItems().keySet().stream().filter(k -> k.startsWith("key")).toList())
                .orElse(List.of());
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("dparty")) {
            return main.onTabComplete(sender, command, "dungeons", prepend("party", args));
        }
        if (name.equals("dguide")) {
            return main.onTabComplete(sender, command, "dungeons", prepend("guide", args));
        }
        if (name.equals("dkey")) {
            String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
            if (args.length == 1) {
                List<String> options = new ArrayList<>();
                options.add("all");
                plugin.registry().all().forEach(d -> d.questItems().keySet().stream()
                        .filter(k -> k.startsWith("key")).forEach(options::add));
                return options.stream().filter(s -> s.startsWith(typed)).toList();
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
            }
        }
        return List.of();
    }
}
