package club.akipvp.dungeons.boss;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.item.ItemService.GiveResult;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Motor generico de bosses: participacion por dano real, cooldowns, ventanas
 * de acceso y recompensa individual (una vez por expedicion).
 */
public final class BossService {

    /** Un boss concreto de una Dungeon concreta. */
    public record Match(DungeonDefinition dungeon, BossDef boss) {
        public String key() { return dungeon.id() + "__" + boss.id(); }

        public String windowKey(String windowId) { return dungeon.id() + "__" + windowId; }
    }

    public enum Scope { GLOBAL, EXPEDITION }

    private final DungeonsPlugin plugin;
    private final BossState state;

    public BossService(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.state = new BossState(plugin);
    }

    public void load() { state.load(); }

    public void save() { state.save(); }

    public BossState state() { return state; }

    // ============================================================
    // CONFIG
    // ============================================================

    public Scope cooldownScope() { return scope("bosses.cooldown-scope"); }

    public Scope windowScope() { return scope("bosses.window-scope"); }

    private Scope scope(String path) {
        try {
            return Scope.valueOf(plugin.getConfig().getString(path, "GLOBAL").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Scope.GLOBAL;
        }
    }

    // ============================================================
    // BUSQUEDA
    // ============================================================

    /** Todos los bosses que usan ese mob de MythicMobs. */
    public List<Match> findBosses(String mythicType) {
        List<Match> result = new ArrayList<>();
        for (DungeonDefinition dungeon : plugin.registry().all()) {
            for (BossDef boss : dungeon.bosses().values()) {
                if (boss.mythicMob().equalsIgnoreCase(mythicType)) {
                    result.add(new Match(dungeon, boss));
                }
            }
        }
        return result;
    }

    public Optional<Match> find(String dungeonId, String bossId) {
        return plugin.registry().get(dungeonId.toLowerCase(Locale.ROOT))
                .flatMap(d -> Optional.ofNullable(d.bosses().get(bossId.toLowerCase(Locale.ROOT)))
                        .map(b -> new Match(d, b)));
    }

    // ============================================================
    // BLOQUEO DE SPAWN (MythicMobSpawnEvent)
    // ============================================================

    /** true si ese mob no debe aparecer ahora (cooldown activo o ventana cerrada). */
    public boolean isSpawnBlocked(String mythicType) {
        for (Match match : findBosses(mythicType)) {
            BossDef boss = match.boss();

            if (cooldownScope() == Scope.GLOBAL
                    && plugin.getConfig().getBoolean("bosses.block-spawn-on-cooldown", true)
                    && state.isOnCooldown(match.key())) {
                return true;
            }

            if (boss.requiresWindow() != null
                    && windowScope() == Scope.GLOBAL
                    && plugin.getConfig().getBoolean("bosses.block-spawn-without-window", true)
                    && !state.isWindowOpen(match.windowKey(boss.requiresWindow()))) {
                return true;
            }
        }
        return false;
    }

    // ============================================================
    // PARTICIPACION
    // ============================================================

    /** Registra dano real de un jugador a un mob de MythicMobs (si es un boss de su Dungeon). */
    public void registerDamage(Player player, String mythicType, double amount) {
        if (amount <= 0) return;

        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return;
        Expedition expedition = found.get();

        for (Match match : findBosses(mythicType)) {
            if (match.dungeon().number() != expedition.dungeonNumber()) continue;
            if (!player.getWorld().getName().equals(match.dungeon().world())) continue;
            if (!canParticipate(expedition, match)) continue;

            String id = match.boss().id();
            boolean first = expedition.bossDamage(id) <= 0;
            expedition.addBossDamage(id, amount);
            // Se guarda la primera vez; el resto queda en memoria hasta la muerte del boss.
            if (first) plugin.expeditions().save();
        }
    }

    private boolean canParticipate(Expedition expedition, Match match) {
        long now = System.currentTimeMillis();
        BossDef boss = match.boss();

        if (cooldownScope() == Scope.EXPEDITION && expedition.bossCooldownUntil(boss.id()) > now) {
            return false;
        }
        if (boss.requiresWindow() != null && windowScope() == Scope.EXPEDITION
                && expedition.windowUntil(boss.requiresWindow()) <= now) {
            return false;
        }
        return true;
    }

    private boolean hasParticipated(Expedition expedition, BossDef boss) {
        double damage = expedition.bossDamage(boss.id());
        return damage > 0 && damage >= boss.minDamage();
    }

    // ============================================================
    // MUERTE DEL BOSS
    // ============================================================

    /** Llamado cuando muere un mob de MythicMobs. */
    public void handleDeath(String mythicType) {
        for (Match match : findBosses(mythicType)) {
            defeat(match);
        }
    }

    /** Procesa la derrota de un boss: cooldown, ventana, anuncio y recompensas. */
    public void defeat(Match match) {
        BossDef boss = match.boss();
        long now = System.currentTimeMillis();

        List<Player> participants = participants(match);

        for (Player player : participants) {
            Expedition expedition = plugin.expeditions().get(player.getUniqueId()).orElseThrow();
            expedition.markBossDefeated(boss.id());

            if (cooldownScope() == Scope.EXPEDITION && boss.cooldownSeconds() > 0) {
                expedition.setBossCooldown(boss.id(), now + boss.cooldownSeconds() * 1000L);
            }
            if (windowScope() == Scope.EXPEDITION && boss.opensWindowId() != null && boss.opensWindowSeconds() > 0) {
                expedition.setWindow(boss.opensWindowId(), now + boss.opensWindowSeconds() * 1000L);
            }
        }

        if (cooldownScope() == Scope.GLOBAL && boss.cooldownSeconds() > 0) {
            state.startCooldown(match.key(), boss.cooldownSeconds());
        }
        if (windowScope() == Scope.GLOBAL && boss.opensWindowId() != null && boss.opensWindowSeconds() > 0) {
            state.openWindow(match.windowKey(boss.opensWindowId()), boss.opensWindowSeconds());
        }
        state.save();
        plugin.expeditions().save();

        plugin.rooms().releaseForBoss(match.dungeon().id(), boss.id());

        announce(match, participants.size());

        for (Player player : participants) {
            grantReward(player, match);
        }
    }

    /** Jugadores conectados, en la Dungeon del boss, con dano suficiente. */
    private List<Player> participants(Match match) {
        World world = Bukkit.getWorld(match.dungeon().world());
        if (world == null) return List.of();

        List<Player> result = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
            if (found.isEmpty() || found.get().dungeonNumber() != match.dungeon().number()) continue;
            if (hasParticipated(found.get(), match.boss())) result.add(player);
        }
        return result;
    }

    private void announce(Match match, int participants) {
        BossDef boss = match.boss();
        String mode = plugin.getConfig().getString("bosses.announce", "WORLD").toUpperCase(Locale.ROOT);
        if (mode.equals("NONE") || boss.deathMessages().isEmpty()) return;

        List<? extends Player> audience;
        if (mode.equals("SERVER")) {
            audience = new ArrayList<>(Bukkit.getOnlinePlayers());
        } else {
            World world = Bukkit.getWorld(match.dungeon().world());
            audience = world == null ? List.of() : world.getPlayers();
        }

        for (String line : boss.deathMessages()) {
            String text = line
                    .replace("{boss}", boss.displayName())
                    .replace("{seconds}", String.valueOf(boss.opensWindowSeconds()))
                    .replace("{minutes}", String.valueOf(boss.opensWindowSeconds() / 60))
                    .replace("{players}", String.valueOf(participants));
            for (Player player : audience) {
                plugin.messages().send(player, text);
            }
        }
    }

    // ============================================================
    // RECOMPENSA
    // ============================================================

    /**
     * Entrega la recompensa si el jugador participo, el boss fue derrotado y aun no
     * la ha recibido en esta expedicion. Devuelve true si se entrego.
     */
    public boolean grantReward(Player player, Match match) {
        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return false;
        Expedition expedition = found.get();
        BossDef boss = match.boss();

        if (!expedition.isBossDefeated(boss.id())
                || expedition.isBossRewarded(boss.id())
                || !hasParticipated(expedition, boss)) {
            return false;
        }

        if (boss.rewardItem() != null) {
            GiveResult result = plugin.items().give(player, boss.rewardItem());
            if (result == GiveResult.INVENTORY_FULL) {
                plugin.messages().send(player, "&cTu inventario está lleno. Libera espacio y usa &f/dungeons claim&c.");
                return false;
            }
            if (result != GiveResult.GIVEN && result != GiveResult.ALREADY_HAS) {
                return false;
            }
        }

        for (String command : boss.rewardCommands()) {
            String parsed = command
                    .replace("{player}", player.getName())
                    .replace("{expedition}", String.valueOf(expedition.id()))
                    .replace("{dungeon}", String.valueOf(match.dungeon().number()));
            if (parsed.startsWith("/")) parsed = parsed.substring(1);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }

        expedition.markBossRewarded(boss.id());
        plugin.expeditions().save();
        plugin.messages().send(player, "&6Recompensa de &f" + boss.displayName() + " &6recibida.");
        return true;
    }

    /** Reclama las recompensas pendientes de la Dungeon actual. Devuelve cuantas se entregaron. */
    public int claim(Player player) {
        Optional<Expedition> found = plugin.expeditions().get(player.getUniqueId());
        if (found.isEmpty()) return 0;
        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(found.get().dungeonNumber());
        if (dungeon.isEmpty()) return 0;

        int granted = 0;
        for (BossDef boss : dungeon.get().bosses().values()) {
            if (grantReward(player, new Match(dungeon.get(), boss))) granted++;
        }
        return granted;
    }
}
