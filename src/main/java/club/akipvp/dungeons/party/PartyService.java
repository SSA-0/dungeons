package club.akipvp.dungeons.party;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Grupos (parties) por invitacion. Viven en memoria: se pierden al reiniciar el servidor. */
public final class PartyService {

    public static final class Party {
        private final UUID id = UUID.randomUUID();
        private UUID leader;
        private final Set<UUID> members = new LinkedHashSet<>();

        private Party(UUID leader) {
            this.leader = leader;
            this.members.add(leader);
        }

        public UUID id() { return id; }

        public UUID leader() { return leader; }

        public Set<UUID> members() { return Collections.unmodifiableSet(members); }
    }

    private record Invite(UUID partyId, UUID inviter, long expiresAt) {}

    private final DungeonsPlugin plugin;
    private final Map<UUID, Party> byPlayer = new HashMap<>();
    private final Map<UUID, Party> byId = new HashMap<>();
    private final Map<UUID, Invite> invites = new HashMap<>();

    public PartyService(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    // ============================================================
    // CONSULTAS
    // ============================================================

    public Optional<Party> of(UUID playerId) {
        return Optional.ofNullable(byPlayer.get(playerId));
    }

    /** Identificador del grupo: el id del party, o el del propio jugador si va solo. */
    public UUID groupId(UUID playerId) {
        Party party = byPlayer.get(playerId);
        return party == null ? playerId : party.id;
    }

    public List<Player> onlineMembers(Party party) {
        List<Player> result = new ArrayList<>();
        for (UUID id : party.members) {
            Player online = Bukkit.getPlayer(id);
            if (online != null) result.add(online);
        }
        return result;
    }

    public String nameOf(UUID id) {
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "?" : name;
    }

    private int maxSize() {
        return Math.max(2, plugin.getConfig().getInt("parties.max-size", 5));
    }

    private int expireSeconds() {
        return Math.max(5, plugin.getConfig().getInt("parties.invite-expire-seconds", 60));
    }

    private void tell(Player player, String text) {
        plugin.messages().send(player, text);
    }

    private void broadcast(Party party, String text) {
        for (Player member : onlineMembers(party)) {
            tell(member, text);
        }
    }

    private UUID findMember(Party party, String name) {
        for (UUID id : party.members) {
            if (nameOf(id).equalsIgnoreCase(name)) return id;
        }
        return null;
    }

    // ============================================================
    // ACCIONES
    // ============================================================

    private Party createParty(Player leader) {
        Party party = new Party(leader.getUniqueId());
        byPlayer.put(leader.getUniqueId(), party);
        byId.put(party.id, party);
        return party;
    }

    public void create(Player player) {
        if (byPlayer.containsKey(player.getUniqueId())) {
            tell(player, "&cYa estás en un grupo.");
            return;
        }
        createParty(player);
        tell(player, "&aHas creado un grupo. Invita con &f/dungeons party invite <jugador>&a.");
    }

    public void invite(Player inviter, Player target) {
        if (inviter.getUniqueId().equals(target.getUniqueId())) {
            tell(inviter, "&cNo puedes invitarte a ti mismo.");
            return;
        }
        Party party = byPlayer.get(inviter.getUniqueId());
        if (party == null) {
            party = createParty(inviter);
        } else if (!party.leader.equals(inviter.getUniqueId())) {
            tell(inviter, "&cSolo el líder del grupo puede invitar.");
            return;
        }
        if (byPlayer.containsKey(target.getUniqueId())) {
            tell(inviter, "&c" + target.getName() + " ya está en un grupo.");
            return;
        }
        if (party.members.size() >= maxSize()) {
            tell(inviter, "&cEl grupo está lleno (máximo " + maxSize() + ").");
            return;
        }

        invites.put(target.getUniqueId(),
                new Invite(party.id, inviter.getUniqueId(), System.currentTimeMillis() + expireSeconds() * 1000L));

        tell(inviter, "&aInvitación enviada a &f" + target.getName() + "&a.");
        tell(target, "&e" + inviter.getName() + " &fte invita a su grupo de Dungeons &7(caduca en "
                + expireSeconds() + " s)&f.");
        Component buttons = Messages.color("&a&l[ACEPTAR]")
                .clickEvent(ClickEvent.runCommand("/dungeons party accept"))
                .hoverEvent(HoverEvent.showText(Messages.color("&7Unirte al grupo")))
                .append(Component.text("   "))
                .append(Messages.color("&c&l[RECHAZAR]")
                        .clickEvent(ClickEvent.runCommand("/dungeons party deny"))
                        .hoverEvent(HoverEvent.showText(Messages.color("&7Rechazar la invitación"))));
        target.sendMessage(buttons);
    }

    public void accept(Player player) {
        Invite invite = invites.remove(player.getUniqueId());
        if (invite == null || invite.expiresAt() < System.currentTimeMillis()) {
            tell(player, "&cNo tienes invitaciones pendientes.");
            return;
        }
        if (byPlayer.containsKey(player.getUniqueId())) {
            tell(player, "&cYa estás en un grupo. Usa &f/dungeons party leave &cprimero.");
            return;
        }
        Party party = byId.get(invite.partyId());
        if (party == null) {
            tell(player, "&cEse grupo ya no existe.");
            return;
        }
        if (party.members.size() >= maxSize()) {
            tell(player, "&cEl grupo está lleno.");
            return;
        }
        party.members.add(player.getUniqueId());
        byPlayer.put(player.getUniqueId(), party);
        broadcast(party, "&a" + player.getName() + " se ha unido al grupo.");
    }

    public void deny(Player player) {
        Invite invite = invites.remove(player.getUniqueId());
        if (invite == null) {
            tell(player, "&cNo tienes invitaciones pendientes.");
            return;
        }
        tell(player, "&7Invitación rechazada.");
        Player inviter = Bukkit.getPlayer(invite.inviter());
        if (inviter != null) tell(inviter, "&c" + player.getName() + " ha rechazado tu invitación.");
    }

    public void leave(Player player) {
        Party party = byPlayer.remove(player.getUniqueId());
        if (party == null) {
            tell(player, "&cNo estás en un grupo.");
            return;
        }
        party.members.remove(player.getUniqueId());
        tell(player, "&7Has abandonado el grupo.");

        if (party.members.isEmpty()) {
            byId.remove(party.id);
            return;
        }
        if (party.leader.equals(player.getUniqueId())) {
            party.leader = party.members.iterator().next();
            broadcast(party, "&e" + nameOf(party.leader) + " es ahora el líder del grupo.");
        }
        broadcast(party, "&c" + player.getName() + " ha abandonado el grupo.");
    }

    private Party leaderParty(Player player) {
        Party party = byPlayer.get(player.getUniqueId());
        if (party == null) {
            tell(player, "&cNo estás en un grupo.");
            return null;
        }
        if (!party.leader.equals(player.getUniqueId())) {
            tell(player, "&cSolo el líder del grupo puede hacer eso.");
            return null;
        }
        return party;
    }

    public void kick(Player leader, String targetName) {
        Party party = leaderParty(leader);
        if (party == null) return;
        UUID target = findMember(party, targetName);
        if (target == null) {
            tell(leader, "&cEse jugador no está en tu grupo.");
            return;
        }
        if (target.equals(leader.getUniqueId())) {
            tell(leader, "&cNo puedes expulsarte a ti mismo. Usa &f/dungeons party disband&c.");
            return;
        }
        party.members.remove(target);
        byPlayer.remove(target);
        Player online = Bukkit.getPlayer(target);
        if (online != null) tell(online, "&cHas sido expulsado del grupo.");
        broadcast(party, "&c" + nameOf(target) + " ha sido expulsado del grupo.");
    }

    public void promote(Player leader, String targetName) {
        Party party = leaderParty(leader);
        if (party == null) return;
        UUID target = findMember(party, targetName);
        if (target == null) {
            tell(leader, "&cEse jugador no está en tu grupo.");
            return;
        }
        party.leader = target;
        broadcast(party, "&e" + nameOf(target) + " es ahora el líder del grupo.");
    }

    public void disband(Player leader) {
        Party party = leaderParty(leader);
        if (party == null) return;
        broadcast(party, "&cEl grupo ha sido disuelto.");
        for (UUID id : party.members) {
            byPlayer.remove(id);
        }
        byId.remove(party.id);
    }

    public void info(Player player) {
        Party party = byPlayer.get(player.getUniqueId());
        if (party == null) {
            tell(player, "&7No estás en un grupo. Crea uno con &f/dungeons party create &7o invita a alguien.");
            return;
        }
        plugin.messages().raw(player, "&8&m--------------------------------");
        plugin.messages().raw(player, "&b&lGRUPO &7(" + party.members.size() + "/" + maxSize() + ")");
        for (UUID id : party.members) {
            boolean online = Bukkit.getPlayer(id) != null;
            plugin.messages().raw(player, (online ? "&a● " : "&7● ") + "&f" + nameOf(id)
                    + (id.equals(party.leader) ? " &6(líder)" : ""));
        }
        plugin.messages().raw(player, "&8&m--------------------------------");
    }

    /** Al desconectarse: se descartan sus invitaciones y, si era lider, pasa el liderazgo. */
    public void handleQuit(Player player) {
        invites.remove(player.getUniqueId());
        Party party = byPlayer.get(player.getUniqueId());
        if (party == null || !party.leader.equals(player.getUniqueId())) return;

        for (UUID id : party.members) {
            if (!id.equals(player.getUniqueId()) && Bukkit.getPlayer(id) != null) {
                party.leader = id;
                broadcast(party, "&e" + nameOf(id) + " es ahora el líder del grupo.");
                return;
            }
        }
    }
}
