package club.akipvp.dungeons.welcome;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.dungeon.DungeonDefinition.PuzzleDef;
import club.akipvp.dungeons.room.BossRoom;
import club.akipvp.dungeons.util.Ids;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Guia de bienvenida: un libro que explica la dungeon. Se genera solo a partir de la
 * configuracion de la dungeon; el admin puede sustituirlo por paginas propias.
 */
public final class WelcomeService {

    private final DungeonsPlugin plugin;

    public WelcomeService(DungeonsPlugin plugin) {
        this.plugin = plugin;
    }

    /** Paginas personalizadas guardadas en el YAML de la dungeon (welcome.pages). */
    public List<String> customPages(String dungeonId) {
        File file = plugin.registry().fileOf(dungeonId).orElse(null);
        if (file == null) return List.of();
        return YamlConfiguration.loadConfiguration(file).getStringList("welcome.pages");
    }

    public void open(Player player, DungeonDefinition dungeon) {
        List<String> source = customPages(dungeon.id());
        if (source.isEmpty()) source = autoPages(dungeon);

        List<Component> pages = new ArrayList<>();
        for (String page : source) {
            pages.add(Messages.color(page));
        }
        pages.add(Messages.color("&0Cuando estés listo:\n\n")
                .append(Messages.color("&2&l[COMENZAR EXPEDICIÓN]")
                        .clickEvent(ClickEvent.runCommand("/dungeons start"))
                        .hoverEvent(HoverEvent.showText(Messages.color("&7Ver las condiciones y empezar"))))
                .append(Messages.color("\n\n&0Abre el menú con &l/dungeons&0.")));

        player.openBook(Book.book(
                Messages.color(dungeon.displayName()),
                Messages.color("&7Guía"),
                pages));
    }

    private List<String> autoPages(DungeonDefinition d) {
        List<String> pages = new ArrayList<>();
        String name = Ids.stripColors(d.displayName());

        pages.add("&0&l" + name + "\n\n&0Dungeon &l" + d.number() + "&0.\n\n"
                + "Cada expedición es individual: tu progreso es solo tuyo, pero puedes cooperar con tu grupo.");

        StringBuilder rules = new StringBuilder("&0&lReglas\n\n&0• Morir termina la expedición.\n&0• Salir de Dungeons también.\n");
        if (plugin.vault().enabled()) {
            rules.append("&0• Tu inventario se guarda al empezar y se te devuelve al terminar.\n");
        }
        if (plugin.kits().count(d.id()) > 0) {
            rules.append("&0• Recibes un kit inicial.\n");
        }
        rules.append("&0• Los objetos de misión son solo tuyos.");
        pages.add(rules.toString());

        if (!d.puzzles().isEmpty()) {
            StringBuilder puzzles = new StringBuilder("&0&lPuzzles\n\n");
            boolean keys = false;
            for (PuzzleDef puzzle : d.puzzles().values()) {
                puzzles.append("&0• ").append(Ids.stripColors(puzzle.displayName())).append("\n");
                if (puzzle.rewardItem() != null) keys = true;
            }
            if (keys) puzzles.append("\n&0Al completarlos recibes llaves.");
            pages.add(puzzles.toString());
        }

        List<BossRoom> rooms = new ArrayList<>(plugin.rooms().roomsOf(d.id()));
        if (!rooms.isEmpty()) {
            BossRoom room = rooms.get(0);
            int need = Math.max(0, Math.min(room.required(), room.keys().size()));
            pages.add("&0&lSala del boss\n\n&0Necesitas &l" + need + " llaves&0 para entrar.\n\n"
                    + "&0Las llaves de todo tu grupo se suman.\n\n&0Solo un grupo puede estar dentro a la vez.");
        }

        if (!d.bosses().isEmpty()) {
            StringBuilder bosses = new StringBuilder("&0&lBosses\n\n");
            for (BossDef boss : d.bosses().values()) {
                bosses.append("&0• ").append(Ids.stripColors(boss.displayName())).append("\n");
            }
            bosses.append("\n&0Para recibir la recompensa debes hacerles daño.");
            pages.add(bosses.toString());
        }

        pages.add("&0&lGrupos\n\n&0/dungeons party invite <jugador>\n&0/dparty &8(atajo)\n\n"
                + "&0Invita a tus amigos: sus llaves cuentan juntas.");
        pages.add("&0&lComandos útiles\n\n&0/dungeons &8→ menú\n&0/dinfo &8→ tu expedición\n"
                + "&0/dungeons puzzles\n&0/dungeons items\n&0/dungeons bosses\n&0/dungeons claim");
        return pages;
    }
}
