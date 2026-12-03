package club.akipvp.dungeons.room;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.party.PartyService;
import club.akipvp.dungeons.zone.Selection;
import club.akipvp.dungeons.zone.ZoneManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Salas de boss con llaves: un grupo (party o jugador solo) entra si entre todos sus
 * miembros reunen las llaves necesarias; con 'exclusive' la sala queda reservada
 * para el primer grupo que entra y los demas no pueden pasar.
 */
public final class RoomManager {

    public enum CreateResult { CREATED, EXISTS, BAD_SELECTION, WRONG_WORLD }

    public enum Access { ALLOWED, ALLOWED_CLAIM, NO_EXPEDITION, MISSING_KEYS, OCCUPIED }

    public record Decision(Access access, int have, int need) {}

    public record RoomHit(DungeonDefinition dungeon, BossRoom room) {}

    private static final class Claim {
        final UUID group;
        long emptySince;

        Claim(UUID group) {
            this.group = group;
        }
    }

    private final DungeonsPlugin plugin;
    private final File file;
    /** dungeonId -> nombre -> sala */
    private final Map<String, Map<String, BossRoom>> rooms = new LinkedHashMap<>();
    /** "dungeonId/sala" -> reserva */
    private final Map<String, Claim> claims = new HashMap<>();
    private BukkitTask task;

    public RoomManager(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/rooms.yml");
    }

    private String key(String dungeonId, String name) {
        return dungeonId + "/" + name;
    }

    // ============================================================
    // PERSISTENCIA
    // ============================================================

    public void load() {
        rooms.clear();
        if (!file.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("rooms");
        if (root == null) return;

        for (String dungeonId : root.getKeys(false)) {
            ConfigurationSection dungeonSection = root.getConfigurationSection(dungeonId);
            if (dungeonSection == null) continue;
            Map<String, BossRoom> map = new LinkedHashMap<>();

            for (String name : dungeonSection.getKeys(false)) {
                ConfigurationSection s = dungeonSection.getConfigurationSection(name);
                if (s == null) continue;
                BossRoom room = new BossRoom(name, s.getString("world", ""));
                room.setBounds(room.world(),
                        s.getInt("min.x"), s.getInt("min.y"), s.getInt("min.z"),
                        s.getInt("max.x"), s.getInt("max.y"), s.getInt("max.z"));
                room.keys().addAll(s.getStringList("keys"));
                room.setRequired(s.getInt("required", 3));
                room.setExclusive(s.getBoolean("exclusive", true));
                room.setConsumeKeys(s.getBoolean("consume-keys", false));
                room.setReleaseSeconds(s.getInt("release-seconds", 60));
                room.setBoss(s.getString("boss"));
                map.put(name, room);
            }
            rooms.put(dungeonId, map);
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Map<String, BossRoom>> dungeon : rooms.entrySet()) {
            for (BossRoom r : dungeon.getValue().values()) {
                String base = "rooms." + dungeon.getKey() + "." + r.name() + ".";
                yaml.set(base + "world", r.world());
                yaml.set(base + "min.x", r.minX());
                yaml.set(base + "min.y", r.minY());
                yaml.set(base + "min.z", r.minZ());
                yaml.set(base + "max.x", r.maxX());
                yaml.set(base + "max.y", r.maxY());
                yaml.set(base + "max.z", r.maxZ());
                yaml.set(base + "keys", new ArrayList<>(r.keys()));
                yaml.set(base + "required", r.required());
                yaml.set(base + "exclusive", r.exclusive());
                yaml.set(base + "consume-keys", r.consumeKeys());
                yaml.set(base + "release-seconds", r.releaseSeconds());
                yaml.set(base + "boss", r.boss());
            }
        }
        try {
            File parent = file.getParentFile();
            if (!parent.exists() && !parent.mkdirs()) {
                throw new IOException("no se pudo crear " + parent);
            }
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar rooms.yml: " + ex.getMessage());
        }
    }

    // ============================================================
    // CONSULTAS / EDICION
    // ============================================================

    public Collection<BossRoom> roomsOf(String dungeonId) {
        Map<String, BossRoom> map = rooms.get(dungeonId);
        return map == null ? List.of() : map.values();
    }

    public Optional<BossRoom> get(String dungeonId, String name) {
        Map<String, BossRoom> map = rooms.get(dungeonId);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(name));
    }

    public CreateResult create(DungeonDefinition dungeon, String rawName, Selection selection) {
        if (selection == null || !selection.complete()) return CreateResult.BAD_SELECTION;
        if (!selection.world().equals(dungeon.world())) return CreateResult.WRONG_WORLD;

        String name = ZoneManager.sanitize(rawName);
        Map<String, BossRoom> map = rooms.computeIfAbsent(dungeon.id(), k -> new LinkedHashMap<>());
        if (map.containsKey(name)) return CreateResult.EXISTS;

        BossRoom room = new BossRoom(name, selection.world());
        room.setBounds(selection);
        // Por convencion, los objetos de mision cuyo id empieza por "key" son las llaves.
        for (String itemId : dungeon.questItems().keySet()) {
            if (itemId.startsWith("key")) room.keys().add(itemId);
        }
        room.setRequired(room.keys().isEmpty() ? 3 : room.keys().size());
        map.put(name, room);
        save();
        return CreateResult.CREATED;
    }

    public boolean remove(String dungeonId, String name) {
        Map<String, BossRoom> map = rooms.get(dungeonId);
        if (map == null || map.remove(name) == null) return false;
        claims.remove(key(dungeonId, name));
        save();
        return true;
    }

    public Optional<RoomHit> roomAt(Location location) {
        if (location.getWorld() == null) return Optional.empty();
        for (Map.Entry<String, Map<String, BossRoom>> entry : rooms.entrySet()) {
            for (BossRoom room : entry.getValue().values()) {
                if (room.contains(location)) {
                    Optional<DungeonDefinition> dungeon = plugin.registry().get(entry.getKey());
                    if (dungeon.isPresent()) return Optional.of(new RoomHit(dungeon.get(), room));
                }
            }
        }
        return Optional.empty();
    }

    // ============================================================
    // RESERVA
    // ============================================================

    public boolean isClaimed(String dungeonId, String name) {
        return claims.containsKey(key(dungeonId, name));
    }

    public void release(String dungeonId, String name) {
        claims.remove(key(dungeonId, name));
    }

    /** Al morir el boss de una sala, se libera su reserva. */
    public void releaseForBoss(String dungeonId, String bossId) {
        for (BossRoom room : roomsOf(dungeonId)) {
            if (bossId.equals(room.boss())) release(dungeonId, room.name());
        }
    }

    // ============================================================
    // ACCESO
    // ============================================================

    /** Miembros conectados del grupo con expedicion activa en esta dungeon (incluye al jugador). */
    private List<Player> team(Player player, DungeonDefinition dungeon) {
        Optional<PartyService.Party> party = plugin.parties().of(player.getUniqueId());
        List<Player> candidates = party.isPresent()
                ? plugin.parties().onlineMembers(party.get())
                : List.of(player);

        List<Player> result = new ArrayList<>();
        for (Player member : candidates) {
            Optional<Expedition> e = plugin.expeditions().get(member.getUniqueId());
            if (e.isPresent() && e.get().dungeonNumber() == dungeon.number()
                    && member.getWorld().getName().equals(dungeon.world())) {
                result.add(member);
            }
        }
        return result;
    }

    private int need(BossRoom room) {
        return Math.max(0, Math.min(room.required(), room.keys().size()));
    }

    public Decision check(Player player, DungeonDefinition dungeon, BossRoom room) {
        int need = need(room);
        if (player.hasPermission("dungeons.bypass")) return new Decision(Access.ALLOWED, need, need);

        Optional<Expedition> expedition = plugin.expeditions().get(player.getUniqueId());
        if (expedition.isEmpty() || expedition.get().dungeonNumber() != dungeon.number()) {
            return new Decision(Access.NO_EXPEDITION, 0, need);
        }

        UUID group = plugin.parties().groupId(player.getUniqueId());
        Claim claim = claims.get(key(dungeon.id(), room.name()));
        if (claim != null) {
            return claim.group.equals(group)
                    ? new Decision(Access.ALLOWED, need, need)
                    : new Decision(Access.OCCUPIED, 0, need);
        }

        // Las llaves cuentan entre TODOS los miembros del grupo (llaves distintas).
        Set<String> found = new HashSet<>();
        for (Player member : team(player, dungeon)) {
            for (String keyId : room.keys()) {
                if (plugin.items().has(member, keyId)) found.add(keyId);
            }
        }
        int have = found.size();
        return new Decision(have >= need ? Access.ALLOWED_CLAIM : Access.MISSING_KEYS, have, need);
    }

    /** El grupo entra: reserva la sala, gasta las llaves (si esta configurado) y avisa. */
    public void enter(Player player, DungeonDefinition dungeon, BossRoom room) {
        List<Player> team = team(player, dungeon);

        if (room.exclusive()) {
            claims.put(key(dungeon.id(), room.name()), new Claim(plugin.parties().groupId(player.getUniqueId())));
        }
        if (room.consumeKeys()) {
            for (String keyId : room.keys()) {
                for (Player member : team) {
                    if (plugin.items().consume(member, keyId)) break;
                }
            }
        }
        String text = plugin.getConfig()
                .getString("rooms.messages.opened", "&6Vuestro grupo ha abierto la sala &f{room}&6.")
                .replace("{room}", room.name());
        for (Player member : team) {
            plugin.messages().send(member, text);
        }
    }

    // ============================================================
    // TEMPORIZADOR: libera reservas abandonadas
    // ============================================================

    public void start() {
        if (task != null) task.cancel();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        claims.clear();
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Claim>> iterator = claims.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Claim> entry = iterator.next();
            String[] parts = entry.getKey().split("/", 2);
            Optional<BossRoom> room = get(parts[0], parts[1]);
            if (room.isEmpty()) {
                iterator.remove();
                continue;
            }
            World world = Bukkit.getWorld(room.get().world());
            boolean occupied = false;
            if (world != null) {
                for (Player p : world.getPlayers()) {
                    if (room.get().contains(p.getLocation())
                            && plugin.parties().groupId(p.getUniqueId()).equals(entry.getValue().group)) {
                        occupied = true;
                        break;
                    }
                }
            }
            Claim claim = entry.getValue();
            if (occupied) {
                claim.emptySince = 0;
            } else if (claim.emptySince == 0) {
                claim.emptySince = now;
            } else if (now - claim.emptySince >= room.get().releaseSeconds() * 1000L) {
                iterator.remove();
            }
        }
    }
}
