package club.akipvp.dungeons.dungeon;

import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossType;
import club.akipvp.dungeons.dungeon.DungeonDefinition.GateDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.NpcDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.Point;
import club.akipvp.dungeons.dungeon.DungeonDefinition.PuzzleDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.QuestItemDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Convierte un YAML en una DungeonDefinition validando lo esencial. */
final class DungeonParser {

    private DungeonParser() {}

    static DungeonDefinition parse(ConfigurationSection cfg) {
        String id = required(cfg, "id");
        int number = cfg.getInt("number", -1);
        if (number < 1) {
            throw new IllegalArgumentException("'number' debe ser >= 1");
        }
        String displayName = cfg.getString("display-name", id);
        String world = required(cfg, "world");

        Map<String, Point> locations = new LinkedHashMap<>();
        ConfigurationSection locSec = cfg.getConfigurationSection("locations");
        if (locSec != null) {
            for (String key : locSec.getKeys(false)) {
                ConfigurationSection l = locSec.getConfigurationSection(key);
                if (l == null) continue;
                locations.put(key, new Point(l.getDouble("x"), l.getDouble("y"), l.getDouble("z"),
                        (float) l.getDouble("yaw", 0), (float) l.getDouble("pitch", 0)));
            }
        }

        String entry = required(cfg, "entry");
        if (!locations.containsKey(entry)) {
            throw new IllegalArgumentException("'entry' apunta a una location inexistente: " + entry);
        }

        Map<String, PuzzleDef> puzzles = new LinkedHashMap<>();
        ConfigurationSection pSec = cfg.getConfigurationSection("puzzles");
        if (pSec != null) {
            for (String key : pSec.getKeys(false)) {
                puzzles.put(key, new PuzzleDef(key, pSec.getString(key + ".display-name", key), pSec.getString(key + ".reward-item")));
            }
        }

        Map<String, GateDef> gates = new LinkedHashMap<>();
        ConfigurationSection gSec = cfg.getConfigurationSection("gates");
        if (gSec != null) {
            for (String key : gSec.getKeys(false)) {
                List<String> req = gSec.getStringList(key + ".group-requires-puzzles");
                for (String puzzleId : req) {
                    if (!puzzles.containsKey(puzzleId)) {
                        throw new IllegalArgumentException("gate '" + key + "' usa un puzzle inexistente: " + puzzleId);
                    }
                }
                String gateLocation = gSec.getString(key + ".location");
                if (gateLocation == null || !locations.containsKey(gateLocation)) {
                    throw new IllegalArgumentException("gate '" + key + "' usa una location inexistente: " + gateLocation);
                }
                gates.put(key, new GateDef(key, gateLocation, gSec.getDouble(key + ".radius", 20.0), List.copyOf(req)));
            }
        }

        Map<String, QuestItemDef> items = new LinkedHashMap<>();
        ConfigurationSection iSec = cfg.getConfigurationSection("quest-items");
        if (iSec != null) {
            for (String key : iSec.getKeys(false)) {
                String material = iSec.getString(key + ".material", "PAPER");
                if (Material.matchMaterial(material) == null) {
                    throw new IllegalArgumentException("objeto '" + key + "': material invalido: " + material);
                }
                items.put(key, new QuestItemDef(
                        key,
                        iSec.getString(key + ".display-name", key),
                        material,
                        List.copyOf(iSec.getStringList(key + ".lore"))));
            }
        }

        for (PuzzleDef puzzle : puzzles.values()) {
            if (puzzle.rewardItem() != null && !items.containsKey(puzzle.rewardItem())) {
                throw new IllegalArgumentException("puzzle '" + puzzle.id() + "' da un objeto inexistente: " + puzzle.rewardItem());
            }
        }

        Map<String, BossDef> bosses = new LinkedHashMap<>();
        ConfigurationSection bSec = cfg.getConfigurationSection("bosses");
        if (bSec != null) {
            for (String key : bSec.getKeys(false)) {
                ConfigurationSection b = bSec.getConfigurationSection(key);
                if (b == null) continue;
                BossType type;
                try {
                    type = BossType.valueOf(b.getString("type", "BOSS").toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("boss '" + key + "': type debe ser MINIBOSS o BOSS");
                }
                String rewardItem = b.getString("reward-item");
                if (rewardItem != null && !items.containsKey(rewardItem)) {
                    throw new IllegalArgumentException("boss '" + key + "' da un objeto inexistente: " + rewardItem);
                }
                bosses.put(key, new BossDef(
                        key,
                        type,
                        b.getString("mythic-mob", key),
                        b.getString("location"),
                        b.getInt("cooldown-seconds", 0),
                        b.getString("opens-window.id"),
                        b.getInt("opens-window.seconds", 0),
                        b.getString("requires-window"),
                        b.getInt("min-damage", 1),
                        rewardItem,
                        b.getString("display-name", key),
                        List.copyOf(b.getStringList("death-messages")),
                        List.copyOf(b.getStringList("reward-commands"))));
            }
        }

        NpcDef npc = null;
        ConfigurationSection nSec = cfg.getConfigurationSection("npc");
        if (nSec != null) {
            List<String> reqItems = new ArrayList<>(nSec.getStringList("requires.items"));
            String legacyItem = nSec.getString("requires-item");
            if (legacyItem != null && !reqItems.contains(legacyItem)) reqItems.add(legacyItem);
            for (String itemId : reqItems) {
                if (!items.containsKey(itemId)) {
                    throw new IllegalArgumentException("npc requiere un objeto inexistente: " + itemId);
                }
            }
            List<String> reqBosses = nSec.getStringList("requires.bosses-defeated");
            for (String bossId : reqBosses) {
                if (!bosses.containsKey(bossId)) {
                    throw new IllegalArgumentException("npc requiere un boss inexistente: " + bossId);
                }
            }
            List<String> reqPuzzles = nSec.getStringList("requires.puzzles");
            for (String puzzleId : reqPuzzles) {
                if (!puzzles.containsKey(puzzleId)) {
                    throw new IllegalArgumentException("npc requiere un puzzle inexistente: " + puzzleId);
                }
            }
            Map<String, List<String>> npcMessages = new LinkedHashMap<>();
            ConfigurationSection mSec = nSec.getConfigurationSection("messages");
            if (mSec != null) {
                for (String messageKey : mSec.getKeys(false)) {
                    npcMessages.put(messageKey, List.copyOf(mSec.getStringList(messageKey)));
                }
            }
            npc = new NpcDef(
                    nSec.getString("id", "npc"),
                    nSec.getString("display-name", "NPC"),
                    List.copyOf(reqItems),
                    List.copyOf(reqBosses),
                    List.copyOf(reqPuzzles),
                    nSec.getInt("unlocks-dungeon", number + 1),
                    Map.copyOf(npcMessages));
        }

        return new DungeonDefinition(id, number, displayName, world, entry,
                Map.copyOf(locations), Map.copyOf(puzzles), Map.copyOf(gates),
                Map.copyOf(items), Map.copyOf(bosses), npc);
    }

    private static String required(ConfigurationSection cfg, String key) {
        String value = cfg.getString(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("falta la clave '" + key + "'");
        }
        return value;
    }
}
