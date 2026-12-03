package club.akipvp.dungeons.zone;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.expedition.Expedition;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Zonas de spawn de mobs pequeños. Un temporizador hace aparecer los mobs solo
 * cuando hay jugadores con expedicion activa cerca de la zona.
 */
public final class ZoneManager {

    public enum CreateResult { CREATED, EXISTS, BAD_SELECTION, WRONG_WORLD, UNKNOWN_MOB }

    private static final class Runtime {
        final Set<UUID> alive = new HashSet<>();
        long lastSpawn;
    }

    private final DungeonsPlugin plugin;
    private final File file;
    /** dungeonId -> nombre -> zona */
    private final Map<String, Map<String, SpawnZone>> zones = new LinkedHashMap<>();
    private final Map<String, Runtime> runtime = new HashMap<>();
    private MobSpawner spawner;
    private BukkitTask task;
    private boolean warnedNoSpawner;

    public ZoneManager(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/zones.yml");
    }

    public void setSpawner(MobSpawner spawner) {
        this.spawner = spawner;
    }

    /** true si el mob existe (o si no hay MythicMobs para comprobarlo). */
    public boolean mobExists(String mobId) {
        return spawner == null || spawner.exists(mobId);
    }

    /** Mobs de MythicMobs disponibles (vacio si MythicMobs no esta activo). */
    public java.util.List<String> availableMobs() {
        return spawner == null ? java.util.List.of() : spawner.listMobs();
    }

    public static String sanitize(String name) {
        String clean = name.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9_-]", "_");
        return clean.isEmpty() ? "zona" : clean;
    }

    // ============================================================
    // PERSISTENCIA
    // ============================================================

    public void load() {
        zones.clear();
        if (!file.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("zones");
        if (root == null) return;

        for (String dungeonId : root.getKeys(false)) {
            ConfigurationSection dungeonSection = root.getConfigurationSection(dungeonId);
            if (dungeonSection == null) continue;
            Map<String, SpawnZone> map = new LinkedHashMap<>();

            for (String name : dungeonSection.getKeys(false)) {
                ConfigurationSection s = dungeonSection.getConfigurationSection(name);
                if (s == null) continue;
                try {
                    SpawnZone zone = new SpawnZone(name, s.getString("world", ""));
                    zone.setBounds(zone.world(),
                            s.getInt("min.x"), s.getInt("min.y"), s.getInt("min.z"),
                            s.getInt("max.x"), s.getInt("max.y"), s.getInt("max.z"));
                    zone.mobs().addAll(s.getStringList("mobs"));
                    zone.setEnabled(s.getBoolean("enabled", true));
                    zone.setMaxAlive(s.getInt("max-alive", defaultInt("default-max-alive", 6)));
                    zone.setSpawnAmount(s.getInt("spawn-amount", defaultInt("default-spawn-amount", 2)));
                    zone.setIntervalSeconds(s.getInt("interval-seconds", defaultInt("default-interval-seconds", 15)));
                    zone.setActivationRadius(s.getDouble("activation-radius", defaultRadius()));
                    map.put(name, zone);
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("zones.yml: zona invalida '" + dungeonId + "/" + name + "': " + ex.getMessage());
                }
            }
            zones.put(dungeonId, map);
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Map<String, SpawnZone>> dungeon : zones.entrySet()) {
            for (SpawnZone z : dungeon.getValue().values()) {
                String base = "zones." + dungeon.getKey() + "." + z.name() + ".";
                yaml.set(base + "world", z.world());
                yaml.set(base + "min.x", z.minX());
                yaml.set(base + "min.y", z.minY());
                yaml.set(base + "min.z", z.minZ());
                yaml.set(base + "max.x", z.maxX());
                yaml.set(base + "max.y", z.maxY());
                yaml.set(base + "max.z", z.maxZ());
                yaml.set(base + "mobs", new ArrayList<>(z.mobs()));
                yaml.set(base + "enabled", z.enabled());
                yaml.set(base + "max-alive", z.maxAlive());
                yaml.set(base + "spawn-amount", z.spawnAmount());
                yaml.set(base + "interval-seconds", z.intervalSeconds());
                yaml.set(base + "activation-radius", z.activationRadius());
            }
        }
        try {
            File parent = file.getParentFile();
            if (!parent.exists() && !parent.mkdirs()) {
                throw new IOException("no se pudo crear " + parent);
            }
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("No se pudo guardar zones.yml: " + ex.getMessage());
        }
    }

    private int defaultInt(String key, int fallback) {
        return plugin.getConfig().getInt("zones." + key, fallback);
    }

    private double defaultRadius() {
        return plugin.getConfig().getDouble("zones.default-activation-radius", 40.0);
    }

    // ============================================================
    // CONSULTAS / EDICION
    // ============================================================

    public Collection<SpawnZone> zonesOf(String dungeonId) {
        Map<String, SpawnZone> map = zones.get(dungeonId);
        return map == null ? java.util.List.of() : map.values();
    }

    public Optional<SpawnZone> get(String dungeonId, String name) {
        Map<String, SpawnZone> map = zones.get(dungeonId);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(name));
    }

    public CreateResult create(DungeonDefinition dungeon, String rawName, Selection selection, String mob) {
        if (selection == null || !selection.complete()) return CreateResult.BAD_SELECTION;
        if (!selection.world().equals(dungeon.world())) return CreateResult.WRONG_WORLD;
        if (!mobExists(mob)) return CreateResult.UNKNOWN_MOB;

        String name = sanitize(rawName);
        Map<String, SpawnZone> map = zones.computeIfAbsent(dungeon.id(), k -> new LinkedHashMap<>());
        if (map.containsKey(name)) return CreateResult.EXISTS;

        SpawnZone zone = new SpawnZone(name, selection.world());
        zone.setBounds(selection);
        zone.mobs().add(mob);
        zone.setMaxAlive(defaultInt("default-max-alive", 6));
        zone.setSpawnAmount(defaultInt("default-spawn-amount", 2));
        zone.setIntervalSeconds(defaultInt("default-interval-seconds", 15));
        zone.setActivationRadius(defaultRadius());
        map.put(name, zone);
        save();
        return CreateResult.CREATED;
    }

    public boolean remove(String dungeonId, String name) {
        Map<String, SpawnZone> map = zones.get(dungeonId);
        if (map == null || map.remove(name) == null) return false;

        Runtime rt = runtime.remove(key(dungeonId, name));
        if (rt != null) removeEntities(rt);
        save();
        return true;
    }

    // ============================================================
    // TEMPORIZADOR DE SPAWN
    // ============================================================

    public void start() {
        restartTask();
    }

    public void restartTask() {
        if (task != null) task.cancel();
        int seconds = Math.max(1, plugin.getConfig().getInt("zones.tick-seconds", 5));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 100L, seconds * 20L);
    }

    /** Detiene el temporizador y retira los mobs que esta zona hizo aparecer. */
    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        runtime.values().forEach(this::removeEntities);
        runtime.clear();
    }

    private void removeEntities(Runtime rt) {
        for (UUID id : rt.alive) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) entity.remove();
        }
        rt.alive.clear();
    }

    private String key(String dungeonId, String zoneName) {
        return dungeonId + "/" + zoneName;
    }

    private void tick() {
        if (spawner == null) {
            if (!warnedNoSpawner && !zones.isEmpty()) {
                plugin.getLogger().warning("Hay zonas de mobs pero MythicMobs no está activo: no aparecerán mobs.");
                warnedNoSpawner = true;
            }
            return;
        }

        long now = System.currentTimeMillis();
        for (Map.Entry<String, Map<String, SpawnZone>> entry : zones.entrySet()) {
            Optional<DungeonDefinition> dungeon = plugin.registry().get(entry.getKey());
            if (dungeon.isEmpty()) continue;

            for (SpawnZone zone : entry.getValue().values()) {
                if (!zone.enabled() || zone.mobs().isEmpty()) continue;
                World world = Bukkit.getWorld(zone.world());
                if (world == null || !hasActivePlayer(world, dungeon.get(), zone)) continue;

                Runtime rt = runtime.computeIfAbsent(key(entry.getKey(), zone.name()), k -> new Runtime());
                rt.alive.removeIf(id -> {
                    Entity e = Bukkit.getEntity(id);
                    return e == null || !e.isValid();
                });

                int room = zone.maxAlive() - rt.alive.size();
                if (room <= 0 || now - rt.lastSpawn < zone.intervalSeconds() * 1000L) continue;

                int toSpawn = Math.min(zone.spawnAmount(), room);
                for (int i = 0; i < toSpawn; i++) {
                    Location spot = randomSpot(zone, world);
                    if (spot == null) continue;
                    String mob = zone.mobs().get(ThreadLocalRandom.current().nextInt(zone.mobs().size()));
                    UUID id = spawner.spawn(mob, spot);
                    if (id != null) rt.alive.add(id);
                }
                rt.lastSpawn = now;
            }
        }
    }

    /** Hay algun jugador con expedicion activa en ESTA dungeon cerca de la zona. */
    private boolean hasActivePlayer(World world, DungeonDefinition dungeon, SpawnZone zone) {
        for (Player player : world.getPlayers()) {
            Optional<Expedition> e = plugin.expeditions().get(player.getUniqueId());
            if (e.isPresent() && e.get().dungeonNumber() == dungeon.number()
                    && zone.isNear(player.getLocation(), zone.activationRadius())) {
                return true;
            }
        }
        return false;
    }

    /** Busca un punto aleatorio con suelo solido y dos bloques libres encima. */
    private Location randomSpot(SpawnZone zone, World world) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = random.nextInt(zone.minX(), zone.maxX() + 1);
            int z = random.nextInt(zone.minZ(), zone.maxZ() + 1);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

            for (int y = zone.maxY(); y >= zone.minY(); y--) {
                Block feet = world.getBlockAt(x, y, z);
                Block below = feet.getRelative(BlockFace.DOWN);
                Block head = feet.getRelative(BlockFace.UP);
                if (below.getType().isSolid() && feet.isPassable() && !feet.isLiquid()
                        && head.isPassable() && !head.isLiquid()) {
                    return new Location(world, x + 0.5, y, z + 0.5);
                }
            }
        }
        return null;
    }
}
