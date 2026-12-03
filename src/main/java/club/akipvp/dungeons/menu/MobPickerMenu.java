package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Lista paginada con todos los mobs de MythicMobs, con buscador. */
public final class MobPickerMenu extends Menu {

    private static final int PAGE_SIZE = 45;

    private final String titleText;
    private final Consumer<String> onPick;
    private final Predicate<String> marked;
    private final boolean keepOpen;
    private final Consumer<Player> onBack;

    private int page = 0;
    private String filter = "";

    /**
     * @param onPick   que hacer al elegir un mob
     * @param marked   mobs que se muestran como "seleccionados"
     * @param keepOpen true: el menu sigue abierto tras elegir (seleccion multiple)
     * @param onBack   a donde volver con el boton "Volver"
     */
    public MobPickerMenu(DungeonsPlugin plugin, String titleText, Consumer<String> onPick,
                         Predicate<String> marked, boolean keepOpen, Consumer<Player> onBack) {
        super(plugin);
        this.titleText = titleText;
        this.onPick = onPick;
        this.marked = marked;
        this.keepOpen = keepOpen;
        this.onBack = onBack;
    }

    @Override
    protected Component title() {
        return Messages.color("&8" + titleText);
    }

    @Override
    protected int size() { return 54; }

    private List<String> mobs() {
        String f = filter.toLowerCase(Locale.ROOT);
        return plugin.zones().availableMobs().stream()
                .filter(mob -> f.isEmpty() || mob.toLowerCase(Locale.ROOT).contains(f))
                .toList();
    }

    private int pages(int total) {
        return Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void build(Inventory inv) {
        List<String> list = mobs();
        int pages = pages(list.size());
        page = Math.max(0, Math.min(page, pages - 1));

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = page * PAGE_SIZE + i;
            if (index >= list.size()) break;

            String mob = list.get(index);
            boolean selected = marked.test(mob);
            ItemStack item = MenuItems.item(Material.ZOMBIE_SPAWN_EGG, "&f" + mob,
                    selected ? "&aSeleccionado" : "&7Mob de MythicMobs", "",
                    selected ? "&eClic para quitar" : "&eClic para elegir");
            if (selected) item.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            inv.setItem(i, item);
        }

        if (list.isEmpty()) {
            inv.setItem(22, MenuItems.item(Material.BARRIER, "&cNo hay mobs que mostrar",
                    "&7MythicMobs no tiene mobs cargados", "&7o ninguno coincide con la búsqueda."));
        }

        inv.setItem(45, MenuItems.item(Material.ARROW, "&7Volver"));
        if (page > 0) {
            inv.setItem(48, MenuItems.item(Material.ARROW, "&ePágina anterior"));
        }
        inv.setItem(49, MenuItems.item(Material.OAK_SIGN, "&bBuscar",
                "&7Filtro: &f" + (filter.isEmpty() ? "ninguno" : filter),
                "&7Mobs: &f" + list.size() + " &7· Página &f" + (page + 1) + "&7/&f" + pages, "",
                "&eClic izq: &7escribir una búsqueda", "&eClic der: &7quitar el filtro"));
        if (page < pages - 1) {
            inv.setItem(50, MenuItems.item(Material.ARROW, "&ePágina siguiente"));
        }
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        switch (slot) {
            case 45 -> onBack.accept(player);
            case 48 -> {
                if (page > 0) {
                    page--;
                    redraw();
                }
            }
            case 50 -> {
                page++;
                redraw();
            }
            case 49 -> {
                if (click == ClickType.RIGHT) {
                    filter = "";
                    page = 0;
                    redraw();
                } else {
                    plugin.prompts().ask(player, "&eEscribe el texto a buscar entre los mobs:", text -> {
                        filter = text;
                        page = 0;
                        open(player);
                    });
                }
            }
            default -> {
                if (slot < 0 || slot >= PAGE_SIZE) return;
                List<String> list = mobs();
                int index = page * PAGE_SIZE + slot;
                if (index >= list.size()) return;

                onPick.accept(list.get(index));
                if (keepOpen) redraw();
            }
        }
    }
}
