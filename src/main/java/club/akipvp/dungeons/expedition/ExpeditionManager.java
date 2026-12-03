package club.akipvp.dungeons.expedition;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Ciclo de vida de las expediciones: crear, avanzar y terminar. */
public final class ExpeditionManager {

    public enum EndReason { DEATH, LEFT_DUNGEON, OFFLINE_OUTSIDE, ADMIN }

    private final DungeonsPlugin plugin;
    private final ExpeditionStorage storage;
    private final Map<UUID, Expedition> active = new HashMap<>();
    /** Jugadores que vieron las condiciones y aun no aceptan (solo en memoria). */
    private final Set<UUID> pending = new HashSet<>();

    public ExpeditionManager(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.storage = new ExpeditionStorage(plugin);
    }

    public void load() {
        active.clear();
        active.putAll(storage.load());
    }

    public void save() {
        storage.save(active.values());
    }

    public Optional<Expedition> get(UUID playerId) {
        return Optional.ofNullable(active.get(playerId));
    }

    public boolean has(UUID playerId) {
        return active.containsKey(playerId);
    }

    // ---------------- pendiente de aceptar ----------------

    public void markPending(UUID playerId) { pending.add(playerId); }

    public boolean isPending(UUID playerId) { return pending.contains(playerId); }

    public void clearPending(UUID playerId) { pending.remove(playerId); }

    // ---------------- crear / avanzar / terminar ----------------

    /** Crea una expedicion nueva en la Dungeon 1. */
    public Expedition create(UUID playerId) {
        pending.remove(playerId);
        Expedition expedition = new Expedition(playerId, newId(), 1, System.currentTimeMillis());
        active.put(playerId, expedition);
        save();
        return expedition;
    }

    /** Pasa a la Dungeon indicada y guarda. (El progreso por dungeon se limpia en pasos siguientes.) */
    public void advanceTo(UUID playerId, int dungeonNumber) {
        Expedition expedition = active.get(playerId);
        if (expedition == null) return;
        expedition.setDungeonNumber(dungeonNumber);
        expedition.clearProgress();
        save();

        // Los objetos de la Dungeon anterior dejan de valer.
        Player online = Bukkit.getPlayer(playerId);
        if (online != null) plugin.items().purgeInvalid(online);
    }

    /** Marca un puzzle como completado. Devuelve false si no hay expedicion o ya estaba. */
    public boolean completePuzzle(UUID playerId, String puzzleId) {
        Expedition expedition = active.get(playerId);
        if (expedition == null || !expedition.markPuzzleCompleted(puzzleId)) return false;
        save();
        return true;
    }

    /** Elimina la expedicion y todo su estado. Devuelve false si no habia. */
    public boolean end(UUID playerId) {
        pending.remove(playerId);
        if (active.remove(playerId) == null) return false;
        save();

        Player online = Bukkit.getPlayer(playerId);
        if (online != null) {
            plugin.items().removeAll(online);
            plugin.vault().restoreIfNeeded(online);
        }
        return true;
    }

    /** Igual que end(), y avisa al jugador segun el motivo. */
    public boolean endAndNotify(Player player, EndReason reason) {
        if (!end(player.getUniqueId())) return false;

        Messages m = plugin.messages();
        switch (reason) {
            case DEATH -> {
                m.send(player, "&cHas muerto durante tu expedición.");
                m.send(player, "&7Tu progreso ha sido completamente reiniciado.");
            }
            case LEFT_DUNGEON -> {
                m.send(player, "&cHas abandonado tu expedición.");
                m.send(player, "&7Tu progreso ha sido reiniciado.");
            }
            case OFFLINE_OUTSIDE -> {
                m.send(player, "&cTu expedición había quedado fuera de Dungeons.");
                m.send(player, "&7La expedición ha sido reiniciada.");
            }
            case ADMIN -> m.send(player, "&cExpedición eliminada.");
        }
        return true;
    }

    private int newId() {
        int id;
        do {
            id = ThreadLocalRandom.current().nextInt(100000, 1000000);
        } while (idInUse(id));
        return id;
    }

    private boolean idInUse(int id) {
        return active.values().stream().anyMatch(e -> e.id() == id);
    }
}
