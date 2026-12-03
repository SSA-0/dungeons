package club.akipvp.dungeons.room;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.room.RoomManager.Decision;
import club.akipvp.dungeons.room.RoomManager.RoomHit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Impide entrar a una sala de boss sin cumplir las condiciones (a pie o por teletransporte). */
public final class RoomListener implements Listener {

    private final DungeonsPlugin plugin;
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public RoomListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) return;
        Location from = event.getFrom();
        Location to = event.getTo();

        if (blocks(event.getPlayer(), from, to)) {
            Location back = from.clone();
            back.setYaw(to.getYaw());
            back.setPitch(to.getPitch());
            event.setTo(back);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (blocks(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastMessage.remove(event.getPlayer().getUniqueId());
    }

    /** true si hay que impedir el movimiento. Si entra un grupo nuevo, reserva la sala. */
    private boolean blocks(Player player, Location from, Location to) {
        Optional<RoomHit> hit = plugin.rooms().roomAt(to);
        if (hit.isEmpty()) return false;
        if (hit.get().room().contains(from)) return false; // ya estaba dentro

        Decision decision = plugin.rooms().check(player, hit.get().dungeon(), hit.get().room());
        switch (decision.access()) {
            case ALLOWED -> {
                return false;
            }
            case ALLOWED_CLAIM -> {
                plugin.rooms().enter(player, hit.get().dungeon(), hit.get().room());
                return false;
            }
            default -> {
                deny(player, decision);
                return true;
            }
        }
    }

    private void deny(Player player, Decision decision) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < 2000) return;
        lastMessage.put(player.getUniqueId(), now);

        String text = switch (decision.access()) {
            case MISSING_KEYS -> plugin.getConfig().getString("rooms.messages.missing-keys",
                    "&cNecesitas &f{need} llaves &cpara entrar. Tu grupo tiene &f{have}&c.");
            case OCCUPIED -> plugin.getConfig().getString("rooms.messages.occupied",
                    "&cLa sala está ocupada por otro grupo.");
            default -> plugin.getConfig().getString("rooms.messages.no-expedition",
                    "&cNecesitas una expedición activa en esta Dungeon para entrar.");
        };
        plugin.messages().send(player, text
                .replace("{have}", String.valueOf(decision.have()))
                .replace("{need}", String.valueOf(decision.need())));
    }
}
