package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Pide un texto por chat (nombres, IDs de mobs...) y se lo entrega a quien lo pidio. */
public final class ChatPrompt implements Listener {

    private final DungeonsPlugin plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public ChatPrompt(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    public void ask(Player player, String question, Consumer<String> onInput) {
        player.closeInventory();
        pending.put(player.getUniqueId(), onInput);
        plugin.messages().raw(player, "&8&m--------------------------------");
        plugin.messages().raw(player, question);
        plugin.messages().raw(player, "&7Escribe &ccancelar &7para anular.");
        plugin.messages().raw(player, "&8&m--------------------------------");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Consumer<String> consumer = pending.remove(event.getPlayer().getUniqueId());
        if (consumer == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (text.equalsIgnoreCase("cancelar") || text.equalsIgnoreCase("cancel") || text.isEmpty()) {
                plugin.messages().send(player, "&7Cancelado.");
                return;
            }
            consumer.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
