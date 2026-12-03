package club.akipvp.dungeons.npc;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.NpcDef;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.util.Locations;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * NPC de progresion: comprueba las condiciones de avance de la Dungeon, consume los
 * objetos, pasa la expedicion a la siguiente Dungeon y lleva al jugador a su entrada.
 */
public final class NpcService {

    public enum Result {
        ADVANCED, UNKNOWN_DUNGEON, NO_NPC, NOT_IN_DUNGEON,
        MISSING_ITEMS, MISSING_BOSSES, MISSING_PUZZLES, NO_NEXT_DUNGEON, WORLD_UNAVAILABLE
    }

    private final DungeonsPlugin plugin;

    public NpcService(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    public Result interact(Player player, String dungeonId) {
        Optional<DungeonDefinition> found = plugin.registry().get(dungeonId);
        if (found.isEmpty()) return Result.UNKNOWN_DUNGEON;
        DungeonDefinition dungeon = found.get();
        NpcDef npc = dungeon.npc();
        if (npc == null) return Result.NO_NPC;

        Optional<Expedition> expeditionOpt = plugin.expeditions().get(player.getUniqueId());
        if (expeditionOpt.isEmpty()
                || expeditionOpt.get().dungeonNumber() != dungeon.number()
                || !player.getWorld().getName().equals(dungeon.world())) {
            say(player, npc, "not-in-dungeon", List.of("&cNo tienes una expedición activa en esta Dungeon."), Map.of());
            return Result.NOT_IN_DUNGEON;
        }
        Expedition expedition = expeditionOpt.get();

        // ---- condiciones de avance ----
        List<String> missingItems = npc.requiresItems().stream()
                .filter(id -> !plugin.items().has(player, id))
                .map(id -> dungeon.questItems().get(id).displayName()).toList();
        if (!missingItems.isEmpty()) {
            say(player, npc, "missing-items", List.of("&cTe falta: &f{items}"),
                    Map.of("{items}", String.join("&7, &f", missingItems)));
            return Result.MISSING_ITEMS;
        }

        List<String> missingBosses = npc.requiresBosses().stream()
                .filter(id -> !expedition.isBossDefeated(id))
                .map(id -> dungeon.bosses().get(id).displayName()).toList();
        if (!missingBosses.isEmpty()) {
            say(player, npc, "missing-bosses", List.of("&cAún debes derrotar a: &f{bosses}"),
                    Map.of("{bosses}", String.join("&7, &f", missingBosses)));
            return Result.MISSING_BOSSES;
        }

        List<String> missingPuzzles = npc.requiresPuzzles().stream()
                .filter(id -> !expedition.hasCompleted(id))
                .map(id -> dungeon.puzzles().get(id).displayName()).toList();
        if (!missingPuzzles.isEmpty()) {
            say(player, npc, "missing-puzzles", List.of("&cAún debes completar: &f{puzzles}"),
                    Map.of("{puzzles}", String.join("&7, &f", missingPuzzles)));
            return Result.MISSING_PUZZLES;
        }

        // ---- siguiente dungeon ----
        Optional<DungeonDefinition> next = plugin.registry().byNumber(npc.unlocksDungeon());
        if (next.isEmpty()) {
            say(player, npc, "no-next-dungeon", List.of("&7Todavía no hay más Dungeons por descubrir."), Map.of());
            return Result.NO_NEXT_DUNGEON;
        }
        Location entry = Locations.entry(next.get());
        if (entry == null) {
            plugin.messages().send(player, "&cEl mundo de la siguiente Dungeon no está cargado. Avisa a un administrador.");
            return Result.WORLD_UNAVAILABLE;
        }

        // ---- avanzar ----
        for (String itemId : npc.requiresItems()) {
            plugin.items().consume(player, itemId);
        }
        plugin.expeditions().advanceTo(player.getUniqueId(), next.get().number());

        say(player, npc, "success", List.of(
                "&a¡Dungeon completada!",
                "&7Ahora estás en: &bDungeon {dungeon} &8- {dungeon-name}"),
                Map.of("{dungeon}", String.valueOf(next.get().number()),
                        "{dungeon-name}", next.get().displayName()));

        Locations.teleport(plugin, player, entry);
        return Result.ADVANCED;
    }

    /** Envia los mensajes del NPC (configurables en el YAML) con sus placeholders. */
    private void say(Player player, NpcDef npc, String key, List<String> defaults, Map<String, String> placeholders) {
        List<String> lines = npc.messages().getOrDefault(key, defaults);
        Function<String, String> replace = line -> {
            String result = line.replace("{npc}", npc.displayName());
            for (Map.Entry<String, String> e : placeholders.entrySet()) {
                result = result.replace(e.getKey(), e.getValue());
            }
            return result;
        };
        for (String line : lines) {
            plugin.messages().send(player, replace.apply(line));
        }
    }
}
