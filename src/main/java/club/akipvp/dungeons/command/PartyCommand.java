package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.party.PartyService;
import club.akipvp.dungeons.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /dungeons party ...  (grupos por invitacion). */
final class PartyCommand {

    private static final String LINE = "&8&m--------------------------------";
    private static final List<String> SUBS =
            List.of("create", "invite", "accept", "deny", "leave", "kick", "promote", "disband", "info");

    private final DungeonsPlugin plugin;

    PartyCommand(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() { return plugin.messages(); }

    void handle(Player player, String label, String[] args) {
        PartyService parties = plugin.parties();
        String sub = args.length < 2 ? "info" : args[1].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "create" -> parties.create(player);
            case "invite" -> {
                if (args.length < 3) {
                    msg().send(player, "&cUso: /" + label + " party invite <jugador>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    msg().send(player, "&cEse jugador no está conectado.");
                    return;
                }
                parties.invite(player, target);
            }
            case "accept" -> parties.accept(player);
            case "deny" -> parties.deny(player);
            case "leave" -> parties.leave(player);
            case "kick" -> {
                if (args.length < 3) {
                    msg().send(player, "&cUso: /" + label + " party kick <jugador>");
                    return;
                }
                parties.kick(player, args[2]);
            }
            case "promote" -> {
                if (args.length < 3) {
                    msg().send(player, "&cUso: /" + label + " party promote <jugador>");
                    return;
                }
                parties.promote(player, args[2]);
            }
            case "disband" -> parties.disband(player);
            case "info" -> parties.info(player);
            default -> {
                msg().raw(player, LINE);
                msg().raw(player, "&b&lDUNGEONS &7- GRUPOS");
                msg().raw(player, "&f/" + label + " party create &7→ Crear un grupo");
                msg().raw(player, "&f/" + label + " party invite <jugador> &7→ Invitar");
                msg().raw(player, "&f/" + label + " party accept|deny &7→ Responder a una invitación");
                msg().raw(player, "&f/" + label + " party info &7→ Ver tu grupo");
                msg().raw(player, "&f/" + label + " party leave &7→ Salir");
                msg().raw(player, "&f/" + label + " party kick|promote <jugador> &7→ Solo el líder");
                msg().raw(player, "&f/" + label + " party disband &7→ Disolver (líder)");
                msg().raw(player, LINE);
            }
        }
    }

    List<String> complete(Player player, String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return SUBS.stream().filter(s -> s.startsWith(typed)).toList();
        }
        if (args.length == 3) {
            String sub = args[1].toLowerCase(Locale.ROOT);
            if (sub.equals("invite")) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
            }
            if (sub.equals("kick") || sub.equals("promote")) {
                return plugin.parties().of(player.getUniqueId())
                        .map(p -> p.members().stream().map((UUID id) -> plugin.parties().nameOf(id))
                                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList())
                        .orElse(List.of());
            }
        }
        return List.of();
    }
}
