package club.akipvp.dungeons.party;

import club.akipvp.dungeons.DungeonsPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PartyListener implements Listener {

    private final DungeonsPlugin plugin;

    public PartyListener(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.parties().handleQuit(event.getPlayer());
    }
}
