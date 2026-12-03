package club.akipvp.dungeons.expedition;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Expedicion individual de un jugador. En pasos siguientes se le añade el
 * progreso (puzzles, objetos, bosses); todo se borra junto con la expedicion.
 */
public final class Expedition {

    private final UUID playerId;
    private final int id;
    private final long startedAt;
    private int dungeonNumber;
    private final Set<String> completedPuzzles = new LinkedHashSet<>();

    // Progreso de bosses (clave = id del boss / de la ventana)
    private final Map<String, Double> bossDamage = new LinkedHashMap<>();
    private final Set<String> defeatedBosses = new LinkedHashSet<>();
    private final Set<String> rewardedBosses = new LinkedHashSet<>();
    private final Map<String, Long> bossCooldowns = new LinkedHashMap<>();
    private final Map<String, Long> windows = new LinkedHashMap<>();

    public Expedition(UUID playerId, int id, int dungeonNumber, long startedAt) {
        this.playerId = playerId;
        this.id = id;
        this.dungeonNumber = dungeonNumber;
        this.startedAt = startedAt;
    }

    public UUID playerId() { return playerId; }

    public int id() { return id; }

    public int dungeonNumber() { return dungeonNumber; }

    public long startedAt() { return startedAt; }

    /** Puzzles completados en la Dungeon actual (progreso individual). */
    public Set<String> completedPuzzles() { return Collections.unmodifiableSet(completedPuzzles); }

    public boolean hasCompleted(String puzzleId) { return completedPuzzles.contains(puzzleId); }

    boolean markPuzzleCompleted(String puzzleId) { return completedPuzzles.add(puzzleId); }

    void setDungeonNumber(int dungeonNumber) { this.dungeonNumber = dungeonNumber; }

    /** Se llama al cambiar de Dungeon: el progreso es por Dungeon. */
    void clearProgress() {
        completedPuzzles.clear();
        bossDamage.clear();
        defeatedBosses.clear();
        rewardedBosses.clear();
        bossCooldowns.clear();
        windows.clear();
    }

    // ---------------- bosses ----------------

    public double bossDamage(String bossId) { return bossDamage.getOrDefault(bossId, 0.0); }

    public void addBossDamage(String bossId, double amount) { bossDamage.merge(bossId, amount, Double::sum); }

    public Map<String, Double> bossDamages() { return Collections.unmodifiableMap(bossDamage); }

    public boolean isBossDefeated(String bossId) { return defeatedBosses.contains(bossId); }

    public void markBossDefeated(String bossId) { defeatedBosses.add(bossId); }

    public Set<String> defeatedBosses() { return Collections.unmodifiableSet(defeatedBosses); }

    public boolean isBossRewarded(String bossId) { return rewardedBosses.contains(bossId); }

    public void markBossRewarded(String bossId) { rewardedBosses.add(bossId); }

    public Set<String> rewardedBosses() { return Collections.unmodifiableSet(rewardedBosses); }

    /** Marca de tiempo (ms) hasta la que el boss esta en cooldown para esta expedicion; 0 si no. */
    public long bossCooldownUntil(String bossId) { return bossCooldowns.getOrDefault(bossId, 0L); }

    public void setBossCooldown(String bossId, long untilMillis) { bossCooldowns.put(bossId, untilMillis); }

    public Map<String, Long> bossCooldowns() { return Collections.unmodifiableMap(bossCooldowns); }

    /** Marca de tiempo (ms) hasta la que esta abierta la ventana para esta expedicion; 0 si no. */
    public long windowUntil(String windowId) { return windows.getOrDefault(windowId, 0L); }

    public void setWindow(String windowId, long untilMillis) { windows.put(windowId, untilMillis); }

    public Map<String, Long> windows() { return Collections.unmodifiableMap(windows); }
}
