package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.boss.BossService;
import club.akipvp.dungeons.boss.BossService.Match;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** /dungeons boss ...  (administracion y pruebas de bosses, cooldowns y ventanas). */
final class BossCommand {

    private static final String LINE = "&8&m--------------------------------";
    private static final List<String> SUBS = List.of("status", "damage", "defeat", "window", "clear");

    private final DungeonsPlugin plugin;

    BossCommand(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() { return plugin.messages(); }

    private BossService bosses() { return plugin.bosses(); }

    void handle(CommandSender sender, String label, String[] args) {
        String sub = args.length < 2 ? "help" : args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "status" -> status(sender, label, args);
            case "damage" -> damage(sender, label, args);
            case "defeat" -> defeat(sender, label, args);
            case "window" -> window(sender, label, args);
            case "clear" -> {
                bosses().state().clearAll();
                msg().send(sender, "&aCooldowns y ventanas globales reiniciados.");
            }
            default -> {
                msg().raw(sender, LINE);
                msg().raw(sender, "&b&lDUNGEONS &7- BOSSES");
                msg().raw(sender, "&f/" + label + " boss status <dungeon> <boss>");
                msg().raw(sender, "&f/" + label + " boss damage <jugador> <boss> <dano> &7→ simula dano");
                msg().raw(sender, "&f/" + label + " boss defeat <dungeon> <boss> &7→ simula la muerte");
                msg().raw(sender, "&f/" + label + " boss window <open|close> <dungeon> <ventana> [segundos]");
                msg().raw(sender, "&f/" + label + " boss clear &7→ borra cooldowns y ventanas globales");
                msg().raw(sender, LINE);
            }
        }
    }

    private void status(CommandSender sender, String label, String[] args) {
        if (args.length < 4) {
            msg().send(sender, "&cUso: /" + label + " boss status <dungeon> <boss>");
            return;
        }
        Optional<Match> found = bosses().find(args[2], args[3]);
        if (found.isEmpty()) {
            msg().send(sender, "&cEse boss no existe.");
            return;
        }
        Match match = found.get();
        BossDef boss = match.boss();

        msg().raw(sender, LINE);
        msg().raw(sender, "&b&l" + boss.id().toUpperCase(Locale.ROOT) + " &7- " + boss.displayName());
        msg().raw(sender, "&7Tipo: &f" + boss.type() + " &7Mob de MythicMobs: &f" + boss.mythicMob());

        long cooldown = bosses().state().cooldownRemaining(match.key());
        msg().raw(sender, "&7Cooldown (alcance &f" + bosses().cooldownScope() + "&7): "
                + (bosses().cooldownScope() == BossService.Scope.EXPEDITION ? "&fpor expedición"
                : cooldown > 0 ? "&c" + cooldown + " s" : "&aDisponible"));

        if (boss.opensWindowId() != null) {
            long left = bosses().state().windowRemaining(match.windowKey(boss.opensWindowId()));
            msg().raw(sender, "&7Abre la ventana &f" + boss.opensWindowId() + " &7(" + boss.opensWindowSeconds() + " s): "
                    + (bosses().windowScope() == BossService.Scope.EXPEDITION ? "&fpor expedición"
                    : left > 0 ? "&aabierta " + left + " s" : "&ccerrada"));
        }
        if (boss.requiresWindow() != null) {
            long left = bosses().state().windowRemaining(match.windowKey(boss.requiresWindow()));
            msg().raw(sender, "&7Requiere la ventana &f" + boss.requiresWindow() + "&7: "
                    + (bosses().windowScope() == BossService.Scope.EXPEDITION ? "&fpor expedición"
                    : left > 0 ? "&aabierta " + left + " s" : "&ccerrada"));
        }
        msg().raw(sender, LINE);
    }

    private void damage(CommandSender sender, String label, String[] args) {
        if (args.length < 5) {
            msg().send(sender, "&cUso: /" + label + " boss damage <jugador> <boss> <dano>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            msg().send(sender, "&cEse jugador no está conectado.");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[4]);
        } catch (NumberFormatException ex) {
            msg().send(sender, "&cEl daño debe ser un número.");
            return;
        }
        Optional<Expedition> expedition = plugin.expeditions().get(target.getUniqueId());
        Optional<DungeonDefinition> dungeon = expedition.flatMap(e -> plugin.registry().byNumber(e.dungeonNumber()));
        BossDef boss = dungeon.map(d -> d.bosses().get(args[3].toLowerCase(Locale.ROOT))).orElse(null);
        if (boss == null) {
            msg().send(sender, "&cEse boss no existe en la Dungeon actual de " + target.getName() + ".");
            return;
        }
        bosses().registerDamage(target, boss.mythicMob(), amount);
        msg().send(sender, "&aDaño simulado: &f" + amount + " &aa &f" + boss.id() + " &ade &f" + target.getName() + "&a.");
    }

    private void defeat(CommandSender sender, String label, String[] args) {
        if (args.length < 4) {
            msg().send(sender, "&cUso: /" + label + " boss defeat <dungeon> <boss>");
            return;
        }
        Optional<Match> found = bosses().find(args[2], args[3]);
        if (found.isEmpty()) {
            msg().send(sender, "&cEse boss no existe.");
            return;
        }
        bosses().defeat(found.get());
        msg().send(sender, "&aMuerte simulada de &f" + found.get().boss().id() + "&a.");
    }

    private void window(CommandSender sender, String label, String[] args) {
        if (args.length < 5) {
            msg().send(sender, "&cUso: /" + label + " boss window <open|close> <dungeon> <ventana> [segundos]");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(args[3].toLowerCase(Locale.ROOT));
        if (dungeon.isEmpty()) {
            msg().send(sender, "&cEsa dungeon no existe.");
            return;
        }
        String key = dungeon.get().id() + "__" + args[4].toLowerCase(Locale.ROOT);
        if (args[2].equalsIgnoreCase("open")) {
            int seconds = 300;
            if (args.length >= 6) {
                try {
                    seconds = Integer.parseInt(args[5]);
                } catch (NumberFormatException ex) {
                    msg().send(sender, "&cLos segundos deben ser un número entero.");
                    return;
                }
            }
            bosses().state().openWindow(key, seconds);
            bosses().state().save();
            msg().send(sender, "&aVentana abierta durante &f" + seconds + " s&a.");
        } else if (args[2].equalsIgnoreCase("close")) {
            bosses().state().closeWindow(key);
            bosses().state().save();
            msg().send(sender, "&aVentana cerrada.");
        } else {
            msg().send(sender, "&cUsa open o close.");
        }
    }

    List<String> complete(String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return SUBS.stream().filter(s -> s.startsWith(typed)).toList();
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 3) {
            return switch (sub) {
                case "status", "defeat" -> plugin.registry().all().stream().map(DungeonDefinition::id)
                        .filter(s -> s.startsWith(typed)).toList();
                case "damage" -> Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
                case "window" -> List.of("open", "close").stream().filter(s -> s.startsWith(typed)).toList();
                default -> List.of();
            };
        }
        if (args.length == 4) {
            return switch (sub) {
                case "status", "defeat" -> plugin.registry().get(args[2].toLowerCase(Locale.ROOT))
                        .map(d -> d.bosses().keySet().stream().filter(s -> s.startsWith(typed)).toList())
                        .orElse(List.of());
                case "damage" -> plugin.registry().all().stream().flatMap(d -> d.bosses().keySet().stream())
                        .filter(s -> s.startsWith(typed)).toList();
                case "window" -> plugin.registry().all().stream().map(DungeonDefinition::id)
                        .filter(s -> s.startsWith(typed)).toList();
                default -> List.of();
            };
        }
        if (args.length == 5 && sub.equals("window")) {
            return plugin.registry().get(args[3].toLowerCase(Locale.ROOT))
                    .map(d -> d.bosses().values().stream()
                            .flatMap(b -> java.util.stream.Stream.of(b.opensWindowId(), b.requiresWindow()))
                            .filter(java.util.Objects::nonNull)
                            .distinct().filter(s -> s.startsWith(typed)).toList())
                    .orElse(List.of());
        }
        return List.of();
    }
}
