package club.akipvp.dungeons.util;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class Locations {

    private Locations() {}

    /** Punto de entrada de una dungeon, o null si su mundo no esta cargado. */
    public static Location entry(DungeonDefinition dungeon) {
        World world = Bukkit.getWorld(dungeon.world());
        if (world == null) return null;
        return dungeon.locations().get(dungeon.entry()).toLocation(world);
    }

    public static void teleport(DungeonsPlugin plugin, Player player, Location location) {
        player.teleportAsync(location).thenAccept(ok -> {
            if (!ok) {
                plugin.messages().send(player, "&cNo se pudo teletransportarte a la Dungeon.");
            }
        });
    }
}
