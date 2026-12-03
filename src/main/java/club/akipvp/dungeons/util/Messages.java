package club.akipvp.dungeons.util;

import club.akipvp.dungeons.DungeonsPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

public final class Messages {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final DungeonsPlugin plugin;
    private String prefix;

    public Messages(DungeonsPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        this.prefix = plugin.getConfig().getString("prefix", "&8[&bDungeons&8] ");
    }

    public static Component color(String text) {
        return LEGACY.deserialize(text);
    }

    /** Envia un mensaje con prefijo. */
    public void send(CommandSender to, String text) {
        to.sendMessage(color(prefix + text));
    }

    /** Envia un mensaje sin prefijo. */
    public void raw(CommandSender to, String text) {
        to.sendMessage(color(text));
    }
}
