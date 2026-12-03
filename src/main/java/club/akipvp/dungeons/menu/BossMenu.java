package club.akipvp.dungeons.menu;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition.BossDef;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;

import java.util.Optional;

/** Edita valores de un boss directamente en el YAML de su Dungeon. */
public final class BossMenu extends Menu {

    private final String dungeonId;
    private final String bossId;

    public BossMenu(DungeonsPlugin plugin, String dungeonId, String bossId) {
        super(plugin);
        this.dungeonId = dungeonId;
        this.bossId = bossId;
    }

    @Override
    protected Component title() {
        return Messages.color("&8Boss &7- " + bossId);
    }

    @Override
    protected int size() { return 36; }

    private Optional<BossDef> boss() {
        return plugin.registry().get(dungeonId).map(d -> d.bosses().get(bossId));
    }

    @Override
    protected void build(Inventory inv) {
        BossDef b = boss().orElse(null);
        if (b == null) return;

        inv.setItem(10, MenuItems.item(Material.NAME_TAG, "&bMob de MythicMobs",
                "&7Actual: &f" + b.mythicMob(), "", "&eClic: &7elegir de la lista de MythicMobs", "&eShift + clic: &7escribir un ID a mano"));
        inv.setItem(11, MenuItems.item(Material.CLOCK, "&bCooldown",
                "&7Actual: &f" + b.cooldownSeconds() + " s", "", "&7Cambio: 30 s", MenuItems.ADJUST_HINT));
        if (b.opensWindowId() != null) {
            inv.setItem(12, MenuItems.item(Material.COMPASS, "&bVentana de acceso",
                    "&7Ventana: &f" + b.opensWindowId(),
                    "&7Duración: &f" + b.opensWindowSeconds() + " s", "", "&7Cambio: 30 s", MenuItems.ADJUST_HINT));
        }
        inv.setItem(13, MenuItems.item(Material.IRON_SWORD, "&bDaño mínimo",
                "&7Actual: &f" + b.minDamage(),
                "&7Daño real necesario para recibir", "&7la recompensa.", "", "&7Cambio: 1", MenuItems.ADJUST_HINT));
        inv.setItem(14, MenuItems.item(
                b.type() == club.akipvp.dungeons.dungeon.DungeonDefinition.BossType.BOSS
                        ? Material.WITHER_SKELETON_SKULL : Material.ZOMBIE_HEAD,
                "&bTipo: &f" + b.type(), "&7MINIBOSS o BOSS.", "", "&eClic para cambiar"));
        inv.setItem(15, MenuItems.item(Material.CHEST, "&6Recompensa",
                "&7Objeto: &f" + (b.rewardItem() == null ? "ninguno" : b.rewardItem()),
                "&7Comandos: &f" + b.rewardCommands().size(), "", "&8Se edita en el archivo YAML."));
        inv.setItem(25, MenuItems.item(Material.BARRIER, "&cEliminar boss", "&7Shift + clic para confirmar."));
        inv.setItem(31, MenuItems.item(Material.ARROW, "&7Volver"));
    }

    @Override
    protected void onClick(Player player, int slot, ClickType click) {
        BossDef b = boss().orElse(null);
        if (b == null) {
            player.closeInventory();
            return;
        }
        switch (slot) {
            case 10 -> changeMob(player, b, click);
            case 11 -> edit("bosses." + bossId + ".cooldown-seconds", b.cooldownSeconds(), MenuItems.delta(click, 30));
            case 12 -> {
                if (b.opensWindowId() != null) {
                    edit("bosses." + bossId + ".opens-window.seconds", b.opensWindowSeconds(), MenuItems.delta(click, 30));
                }
            }
            case 13 -> edit("bosses." + bossId + ".min-damage", b.minDamage(), MenuItems.delta(click, 1));
            case 14 -> {
                String next = b.type() == club.akipvp.dungeons.dungeon.DungeonDefinition.BossType.BOSS ? "MINIBOSS" : "BOSS";
                if (plugin.editor().set(dungeonId, "bosses." + bossId + ".type", next)) redraw();
            }
            case 25 -> {
                if (click.isShiftClick()) {
                    if (plugin.editor().removeBoss(dungeonId, bossId)) {
                        plugin.messages().send(player, "&cBoss eliminado.");
                    }
                    new DungeonMenu(plugin, dungeonId).open(player);
                } else {
                    plugin.messages().send(player, "&7Usa &fShift + clic &7para eliminar el boss.");
                }
            }
            case 31 -> new DungeonMenu(plugin, dungeonId).open(player);
            default -> { }
        }
    }

    private void changeMob(Player player, BossDef b, ClickType click) {
        if (click == ClickType.SHIFT_LEFT || plugin.zones().availableMobs().isEmpty()) {
            plugin.prompts().ask(player, "&eEscribe el ID del mob de MythicMobs para &f" + b.id() + "&e:",
                    text -> applyMob(player, text));
            return;
        }
        new MobPickerMenu(plugin, "Mob de " + b.id(),
                mob -> applyMob(player, mob),
                mob -> mob.equals(boss().map(BossDef::mythicMob).orElse("")),
                false,
                p -> new BossMenu(plugin, dungeonId, bossId).open(p)).open(player);
    }

    private void applyMob(Player player, String mob) {
        if (!plugin.zones().mobExists(mob)) {
            plugin.messages().send(player, "&cEse mob no existe en MythicMobs.");
        } else if (plugin.editor().set(dungeonId, "bosses." + bossId + ".mythic-mob", mob)) {
            plugin.messages().send(player, "&aMob actualizado a &f" + mob + "&a.");
        }
        new BossMenu(plugin, dungeonId, bossId).open(player);
    }

    private void edit(String path, int current, int delta) {
        if (delta == 0) return;
        if (plugin.editor().set(dungeonId, path, Math.max(0, current + delta))) {
            redraw();
        }
    }
}
