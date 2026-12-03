package club.akipvp.dungeons.puzzle;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.GateDef;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.item.ItemService.GiveResult;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Puzzles individuales y puertas cooperativas.
 * Cualquier mecanica (region, bloque, mob, Skript...) solo debe llamar a complete().
 */
public final class PuzzleService {

    public enum Result { COMPLETED, ALREADY_COMPLETED, NO_EXPEDITION, OUTSIDE_DUNGEON, UNKNOWN_PUZZLE, INVENTORY_FULL }

    /** Estado de una puerta: jugadores presentes y puzzles que aun faltan al grupo. */
    public record GateCheck(boolean open, int playersPresent, List<String> missing) {}

    private final DungeonsPlugin plugin;

    public PuzzleService(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    /** Completa un puzzle de la Dungeon actual del jugador (progreso individual). */
    public Result complete(Player player, String puzzleId) {
        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return Result.NO_EXPEDITION;

        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(found.get().dungeonNumber());
        if (dungeon.isEmpty() || !player.getWorld().getName().equals(dungeon.get().world())) {
            return Result.OUTSIDE_DUNGEON;
        }
        DungeonDefinition.PuzzleDef puzzle = dungeon.get().puzzles().get(puzzleId);
        if (puzzle == null) return Result.UNKNOWN_PUZZLE;

        if (found.get().hasCompleted(puzzleId)) return Result.ALREADY_COMPLETED;

        // Si el puzzle da una llave, se entrega ANTES de marcarlo: sin espacio, no se completa.
        if (puzzle.rewardItem() != null) {
            GiveResult reward = plugin.items().give(player, puzzle.rewardItem());
            if (reward == GiveResult.INVENTORY_FULL) {
                plugin.messages().send(player, "&cTu inventario está lleno. Libera espacio y repite la acción para recibir la llave.");
                return Result.INVENTORY_FULL;
            }
        }
        if (!plugin.expeditions().completePuzzle(player.getUniqueId(), puzzleId)) {
            return Result.ALREADY_COMPLETED;
        }

        int done = found.get().completedPuzzles().size();
        int total = dungeon.get().puzzles().size();
        plugin.messages().send(player, "&aHas completado: &f" + puzzle.displayName()
                + " &8(&f" + done + "&7/&f" + total + "&8)");
        return Result.COMPLETED;
    }

    /**
     * Cooperacion: entre los jugadores presentes cerca de la puerta (misma Dungeon,
     * expedicion activa) deben sumar todos los puzzles requeridos.
     * Empty si la puerta o su mundo no existen.
     */
    public Optional<GateCheck> checkGate(DungeonDefinition dungeon, String gateId) {
        GateDef gate = dungeon.gates().get(gateId);
        World world = Bukkit.getWorld(dungeon.world());
        if (gate == null || world == null) return Optional.empty();

        Location center = dungeon.locations().get(gate.location()).toLocation(world);
        double radiusSquared = gate.radius() * gate.radius();

        Set<String> groupPuzzles = new HashSet<>();
        int present = 0;
        for (Player player : world.getPlayers()) {
            Optional<Expedition> e = plugin.expeditions().get(player.getUniqueId());
            if (e.isEmpty() || e.get().dungeonNumber() != dungeon.number()) continue;
            if (player.getLocation().distanceSquared(center) > radiusSquared) continue;

            present++;
            groupPuzzles.addAll(e.get().completedPuzzles());
        }

        List<String> missing = gate.groupRequiresPuzzles().stream()
                .filter(id -> !groupPuzzles.contains(id)).toList();
        return Optional.of(new GateCheck(missing.isEmpty(), present, missing));
    }
}
