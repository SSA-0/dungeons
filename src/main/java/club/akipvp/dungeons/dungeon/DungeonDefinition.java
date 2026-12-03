package club.akipvp.dungeons.dungeon;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.List;
import java.util.Map;

/**
 * Definicion inmutable de una Dungeon, cargada desde dungeons/<id>.yml.
 * El motor solo trabaja con estos conceptos genericos.
 */
public record DungeonDefinition(
        String id,
        int number,
        String displayName,
        String world,
        String entry,              // nombre de la location de entrada
        Map<String, Point> locations,
        Map<String, PuzzleDef> puzzles,
        Map<String, GateDef> gates,
        Map<String, QuestItemDef> questItems,
        Map<String, BossDef> bosses,
        NpcDef npc
) {

    public record Point(double x, double y, double z, float yaw, float pitch) {
        public Location toLocation(World world) {
            return new Location(world, x, y, z, yaw, pitch);
        }
    }

    /** rewardItem: objeto de mision (p. ej. una llave) que recibe quien completa el puzzle; puede ser null. */
    public record PuzzleDef(String id, String displayName, String rewardItem) {}

    /** Puerta cooperativa: los jugadores a menos de 'radius' bloques de 'location' deben sumar estos puzzles. */
    public record GateDef(String id, String location, double radius, List<String> groupRequiresPuzzles) {}

    public record QuestItemDef(String id, String displayName, String material, List<String> lore) {}

    public enum BossType { MINIBOSS, BOSS }

    public record BossDef(
            String id,
            BossType type,
            String mythicMob,
            String location,
            int cooldownSeconds,
            String opensWindowId,      // null si no abre ventana
            int opensWindowSeconds,
            String requiresWindow,     // null si no requiere ventana
            int minDamage,
            String rewardItem,         // null si no da objeto
            String displayName,
            List<String> deathMessages,
            List<String> rewardCommands
    ) {}

    /** NPC de progresion: condiciones para avanzar y mensajes configurables. */
    public record NpcDef(
            String id,
            String displayName,
            List<String> requiresItems,
            List<String> requiresBosses,
            List<String> requiresPuzzles,
            int unlocksDungeon,
            Map<String, List<String>> messages
    ) {}
}
