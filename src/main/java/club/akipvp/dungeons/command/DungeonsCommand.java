package club.akipvp.dungeons.command;

import club.akipvp.dungeons.DungeonsPlugin;
import club.akipvp.dungeons.dungeon.DungeonDefinition;
import club.akipvp.dungeons.expedition.Expedition;
import club.akipvp.dungeons.expedition.ExpeditionManager;
import club.akipvp.dungeons.expedition.ExpeditionManager.EndReason;
import club.akipvp.dungeons.item.ItemService;
import club.akipvp.dungeons.menu.AdminMenu;
import club.akipvp.dungeons.npc.NpcService;
import club.akipvp.dungeons.puzzle.PuzzleService;
import club.akipvp.dungeons.menu.PlayerMenu;
import club.akipvp.dungeons.util.Ids;
import club.akipvp.dungeons.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DungeonsCommand implements CommandExecutor, TabCompleter {

    private static final String LINE = "&8&m--------------------------------";
    private static final List<String> PLAYER_SUBS = List.of("start", "accept", "cancel", "info", "continue", "puzzles", "items", "bosses", "claim", "party", "guide");
    private static final List<String> ADMIN_SUBS = List.of("list", "show", "reload", "levelup", "reset", "puzzle", "gate", "item", "boss", "npc", "wand", "admin", "zone", "room");

    private final DungeonsPlugin plugin;
    private final BossCommand bossCommand;
    private final ZoneCommand zoneCommand;
    private final PartyCommand partyCommand;
    private final RoomCommand roomCommand;

    public DungeonsCommand(DungeonsPlugin plugin) {
        this.plugin = plugin;
        this.bossCommand = new BossCommand(plugin);
        this.zoneCommand = new ZoneCommand(plugin);
        this.partyCommand = new PartyCommand(plugin);
        this.roomCommand = new RoomCommand(plugin);
    }

    private Messages msg() { return plugin.messages(); }

    private ExpeditionManager manager() { return plugin.expeditions(); }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0 && sender instanceof Player menuPlayer && menuPlayer.hasPermission("dungeons.play")) {
            new PlayerMenu(plugin).open(menuPlayer);
            return true;
        }
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);

        if (PLAYER_SUBS.contains(sub)) {
            if (!(sender instanceof Player player)) {
                msg().send(sender, "&cSolo un jugador puede usar este comando.");
                return true;
            }
            if (!player.hasPermission("dungeons.play")) {
                msg().send(sender, "&cNo tienes permiso.");
                return true;
            }
            switch (sub) {
                case "start" -> start(player);
                case "accept" -> accept(player);
                case "cancel" -> cancel(player);
                case "info" -> info(player);
                case "continue" -> continueExpedition(player);
                case "puzzles" -> puzzles(player);
                case "items" -> items(player);
                case "bosses" -> bosses(player);
                case "claim" -> claim(player);
                case "party" -> partyCommand.handle(player, label, args);
                case "guide" -> guide(player, args);
                default -> { }
            }
            return true;
        }

        if (ADMIN_SUBS.contains(sub)) {
            if (!sender.hasPermission("dungeons.admin")) {
                msg().send(sender, "&cNo tienes permiso.");
                return true;
            }
            switch (sub) {
                case "list" -> list(sender);
                case "show" -> show(sender, label, args);
                case "reload" -> {
                    plugin.reloadAll();
                    msg().send(sender, "&aConfiguración y dungeons recargadas (" + plugin.registry().all().size() + ").");
                }
                case "levelup" -> levelUp(sender);
                case "reset" -> reset(sender, args);
                case "puzzle" -> puzzle(sender, label, args);
                case "gate" -> gate(sender, label, args);
                case "item" -> item(sender, label, args);
                case "boss" -> bossCommand.handle(sender, label, args);
                case "zone" -> zoneCommand.handle(sender, label, args);
                case "npc" -> npc(sender, label, args);
                case "admin" -> openAdminMenu(sender);
                case "wand" -> giveWand(sender);
                case "room" -> roomCommand.handle(sender, label, args);
                default -> { }
            }
            return true;
        }

        help(sender, label);
        return true;
    }

    // ============================================================
    // JUGADOR
    // ============================================================

    private void start(Player player) {
        if (manager().has(player.getUniqueId())) {
            Expedition e = manager().get(player.getUniqueId()).orElseThrow();
            msg().raw(player, LINE);
            msg().raw(player, "&b&lDUNGEONS");
            msg().raw(player, "&eYa tienes una expedición en curso.");
            msg().raw(player, "&7Dungeon actual: &b" + e.dungeonNumber());
            msg().raw(player, "&7Puedes continuarla con &f/dungeons continue&7.");
            msg().raw(player, LINE);
            return;
        }

        manager().markPending(player.getUniqueId());

        msg().raw(player, LINE);
        msg().raw(player, "&b&lDUNGEONS &7- NUEVA EXPEDICIÓN");
        msg().raw(player, "");
        msg().raw(player, "&fAntes de comenzar debes aceptar las condiciones:");
        msg().raw(player, "");
        List<String> conditions = plugin.getConfig().getStringList("expedition.conditions");
        for (int i = 0; i < conditions.size(); i++) {
            msg().raw(player, "&b" + (i + 1) + ". &f" + conditions.get(i));
        }
        msg().raw(player, "");
        Component buttons = Messages.color("&a&l[ACEPTAR]")
                .clickEvent(ClickEvent.runCommand("/dungeons accept"))
                .hoverEvent(HoverEvent.showText(Messages.color("&7Aceptar las condiciones y comenzar")))
                .append(Component.text("   "))
                .append(Messages.color("&c&l[CANCELAR]")
                        .clickEvent(ClickEvent.runCommand("/dungeons cancel"))
                        .hoverEvent(HoverEvent.showText(Messages.color("&7Cancelar"))));
        player.sendMessage(buttons);
        msg().raw(player, LINE);
    }

    private void accept(Player player) {
        if (manager().has(player.getUniqueId())) {
            manager().clearPending(player.getUniqueId());
            msg().send(player, "&eYa tienes una expedición activa.");
            return;
        }
        if (!manager().isPending(player.getUniqueId())) {
            msg().send(player, "&cPrimero debes usar &f/dungeons start&c.");
            return;
        }

        Optional<DungeonDefinition> first = plugin.registry().byNumber(1);
        if (first.isEmpty()) {
            msg().send(player, "&cNo existe la Dungeon 1. Avisa a un administrador.");
            return;
        }
        Location entry = entryLocation(first.get());
        if (entry == null) {
            msg().send(player, "&cEl mundo de la Dungeon 1 no está cargado. Avisa a un administrador.");
            return;
        }

        if (plugin.vault().enabled() && !plugin.vault().store(player)) {
            msg().send(player, "&cNo se pudo guardar tu inventario. Avisa a un administrador.");
            return;
        }
        Expedition e = manager().create(player.getUniqueId());
        plugin.kits().give(player, first.get(), plugin.vault().enabled());

        msg().raw(player, LINE);
        msg().raw(player, "&b&lDUNGEONS");
        msg().raw(player, "&a¡Expedición aceptada!");
        msg().raw(player, "&fTu expedición ha comenzado.");
        msg().raw(player, "&7Dungeon actual: &b" + first.get().number() + " &8- " + first.get().displayName());
        msg().raw(player, "&7ID de expedición: &f" + e.id());
        msg().raw(player, LINE);

        teleport(player, entry);
    }

    private void cancel(Player player) {
        if (manager().isPending(player.getUniqueId())) {
            manager().clearPending(player.getUniqueId());
            msg().send(player, "&cHas cancelado el inicio de la expedición.");
        } else {
            msg().send(player, "&7No tienes una expedición pendiente.");
        }
    }

    private void info(Player player) {
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        Expedition e = found.get();
        String name = plugin.registry().byNumber(e.dungeonNumber())
                .map(DungeonDefinition::displayName).orElse("?");

        msg().raw(player, LINE);
        msg().raw(player, "&b&lDUNGEONS");
        msg().raw(player, "&7Expedición: &aACTIVA");
        msg().raw(player, "&7Dungeon: &b" + e.dungeonNumber() + " &8- " + name);
        msg().raw(player, "&7ID: &f" + e.id());
        msg().raw(player, LINE);
    }

    private void continueExpedition(Player player) {
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(found.get().dungeonNumber());
        if (dungeon.isEmpty()) {
            msg().send(player, "&cTu Dungeon actual no existe. Avisa a un administrador.");
            return;
        }
        Location entry = entryLocation(dungeon.get());
        if (entry == null) {
            msg().send(player, "&cEl mundo de tu Dungeon no está cargado. Avisa a un administrador.");
            return;
        }

        msg().raw(player, LINE);
        msg().raw(player, "&b&lDUNGEONS");
        msg().raw(player, "&aExpedición encontrada.");
        msg().raw(player, "&7Dungeon actual: &b" + dungeon.get().number() + " &8- " + dungeon.get().displayName());
        msg().raw(player, "&7Continuando la expedición...");
        msg().raw(player, LINE);

        teleport(player, entry);
    }

    private void puzzles(Player player) {
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(found.get().dungeonNumber());
        if (dungeon.isEmpty()) {
            msg().send(player, "&cTu Dungeon actual no existe. Avisa a un administrador.");
            return;
        }
        msg().raw(player, LINE);
        msg().raw(player, "&b&lPUZZLES &7- " + dungeon.get().displayName());
        dungeon.get().puzzles().values().forEach(p -> msg().raw(player,
                (found.get().hasCompleted(p.id()) ? "&a✓ &7" : "&c✗ &7") + p.displayName()));
        msg().raw(player, LINE);
    }

    private void items(Player player) {
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(found.get().dungeonNumber());
        if (dungeon.isEmpty()) {
            msg().send(player, "&cTu Dungeon actual no existe. Avisa a un administrador.");
            return;
        }
        msg().raw(player, LINE);
        msg().raw(player, "&b&lOBJETOS DE MISIÓN &7- " + dungeon.get().displayName());
        dungeon.get().questItems().values().forEach(i -> msg().raw(player,
                (plugin.items().has(player, i.id()) ? "&a✓ &7" : "&c✗ &7") + i.displayName()));
        msg().raw(player, LINE);
    }

    private void bosses(Player player) {
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        Expedition e = found.get();
        Optional<DungeonDefinition> dungeon = plugin.registry().byNumber(e.dungeonNumber());
        if (dungeon.isEmpty()) {
            msg().send(player, "&cTu Dungeon actual no existe. Avisa a un administrador.");
            return;
        }
        msg().raw(player, LINE);
        msg().raw(player, "&b&lBOSSES &7- " + dungeon.get().displayName());
        for (DungeonDefinition.BossDef b : dungeon.get().bosses().values()) {
            String status = e.isBossRewarded(b.id()) ? "&aRecompensa recibida"
                    : e.isBossDefeated(b.id()) ? "&eRecompensa pendiente &7(/dungeons claim)"
                    : "&7Sin derrotar";
            msg().raw(player, "&f" + b.displayName() + " &8- &7Daño: &f" + Math.round(e.bossDamage(b.id())) + " &8- " + status);
        }
        msg().raw(player, LINE);
    }

    private void claim(Player player) {
        if (!manager().has(player.getUniqueId())) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        if (plugin.bosses().claim(player) == 0) {
            msg().send(player, "&7No tienes recompensas pendientes.");
        }
    }

    // ============================================================
    // ADMIN
    // ============================================================

    private void list(CommandSender sender) {
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&lDUNGEONS CARGADAS");
        for (DungeonDefinition d : plugin.registry().all()) {
            msg().raw(sender, "&7" + d.number() + ". &f" + d.id() + " &8- " + d.displayName());
        }
        msg().raw(sender, LINE);
    }

    private void show(CommandSender sender, String label, String[] args) {
        if (args.length < 2) {
            msg().send(sender, "&cUso: /" + label + " show <dungeon>");
            return;
        }
        Optional<DungeonDefinition> found = plugin.registry().get(args[1].toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            msg().send(sender, "&cEsa dungeon no existe.");
            return;
        }
        DungeonDefinition d = found.get();
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&l" + d.id().toUpperCase(Locale.ROOT) + " &7- " + d.displayName());
        msg().raw(sender, "&7Número: &f" + d.number() + " &7Mundo: &f" + d.world());
        msg().raw(sender, "&7Puzzles: &f" + d.puzzles().size()
                + " &7Objetos: &f" + d.questItems().size()
                + " &7Bosses: &f" + d.bosses().size());
        msg().raw(sender, "&7NPC: &f" + (d.npc() == null ? "ninguno" : d.npc().id()));
        msg().raw(sender, LINE);
    }

    /** Pasa a la siguiente Dungeon (solo pruebas; el NPC lo hara de verdad mas adelante). */
    private void levelUp(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        Optional<Expedition> found = manager().get(player.getUniqueId());
        if (found.isEmpty()) {
            msg().send(player, "&cNo tienes una expedición activa.");
            return;
        }
        int next = found.get().dungeonNumber() + 1;
        Optional<DungeonDefinition> target = plugin.registry().byNumber(next);
        if (target.isEmpty()) {
            msg().send(player, "&cNo existe la Dungeon " + next + ".");
            return;
        }
        manager().advanceTo(player.getUniqueId(), next);

        msg().raw(player, LINE);
        msg().raw(player, "&b&lDUNGEONS");
        msg().raw(player, "&a¡Dungeon completada!");
        msg().raw(player, "&7Ahora estás en: &bDungeon " + next + " &8- " + target.get().displayName());
        msg().raw(player, LINE);
    }

    private void reset(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            Player online = Bukkit.getPlayerExact(args[1]);
            if (online != null) {
                boolean had = manager().endAndNotify(online, EndReason.ADMIN);
                msg().send(sender, had ? "&aExpedición de &f" + online.getName() + " &aeliminada."
                        : "&7" + online.getName() + " no tenía expedición.");
                return;
            }
            OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (offline == null) {
                msg().send(sender, "&cJugador no encontrado.");
                return;
            }
            boolean had = manager().end(offline.getUniqueId());
            msg().send(sender, had ? "&aExpedición de &f" + args[1] + " &aeliminada."
                    : "&7" + args[1] + " no tenía expedición.");
            return;
        }

        if (!(sender instanceof Player self)) {
            msg().send(sender, "&cUso: /dungeons reset <jugador>");
            return;
        }
        if (!manager().endAndNotify(self, EndReason.ADMIN)) {
            msg().send(self, "&7No tenías una expedición.");
        }
    }

    /** /dungeons puzzle complete <jugador> <puzzle>  (usable desde consola, Skript o MythicMobs) */
    private void puzzle(CommandSender sender, String label, String[] args) {
        if (args.length < 4 || !args[1].equalsIgnoreCase("complete")) {
            msg().send(sender, "&cUso: /" + label + " puzzle complete <jugador> <puzzle>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            msg().send(sender, "&cEse jugador no está conectado.");
            return;
        }
        PuzzleService.Result result = plugin.puzzles().complete(target, resolvePuzzle(target, args[3]));
        switch (result) {
            case COMPLETED -> {
                if (sender != target) msg().send(sender, "&aPuzzle completado para &f" + target.getName() + "&a.");
            }
            case ALREADY_COMPLETED -> msg().send(sender, "&e" + target.getName() + " ya había completado ese puzzle.");
            case NO_EXPEDITION -> msg().send(sender, "&c" + target.getName() + " no tiene expedición activa.");
            case OUTSIDE_DUNGEON -> msg().send(sender, "&c" + target.getName() + " no está dentro de su Dungeon.");
            case UNKNOWN_PUZZLE -> msg().send(sender, "&cEse puzzle no existe en la Dungeon actual de " + target.getName() + ".");
            case INVENTORY_FULL -> msg().send(sender, "&c" + target.getName() + " tiene el inventario lleno (el puzzle da una llave).");
        }
    }

    /** /dungeons gate <dungeon> <puerta>: comprueba la cooperacion del grupo presente. */
    private void gate(CommandSender sender, String label, String[] args) {
        if (args.length < 3) {
            msg().send(sender, "&cUso: /" + label + " gate <dungeon> <puerta>");
            return;
        }
        Optional<DungeonDefinition> dungeon = plugin.registry().get(args[1].toLowerCase(Locale.ROOT));
        if (dungeon.isEmpty()) {
            msg().send(sender, "&cEsa dungeon no existe.");
            return;
        }
        Optional<PuzzleService.GateCheck> check = plugin.puzzles().checkGate(dungeon.get(), args[2].toLowerCase(Locale.ROOT));
        if (check.isEmpty()) {
            msg().send(sender, "&cLa puerta no existe o el mundo de la dungeon no está cargado.");
            return;
        }
        PuzzleService.GateCheck c = check.get();
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&lPUERTA &7- " + args[2]);
        msg().raw(sender, "&7Jugadores presentes: &f" + c.playersPresent());
        if (c.open()) {
            msg().raw(sender, "&aEl grupo presente tiene todos los puzzles. Puerta ABIERTA.");
        } else {
            msg().raw(sender, "&cPuerta CERRADA. Faltan:");
            for (String id : c.missing()) {
                msg().raw(sender, "&c✗ &7" + dungeon.get().puzzles().get(id).displayName());
            }
        }
        msg().raw(sender, LINE);
    }

    /** /dungeons item give <jugador> <objeto>  (usable desde consola, Skript o MythicMobs) */
    private void item(CommandSender sender, String label, String[] args) {
        if (args.length < 4 || !args[1].equalsIgnoreCase("give")) {
            msg().send(sender, "&cUso: /" + label + " item give <jugador> <objeto>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            msg().send(sender, "&cEse jugador no está conectado.");
            return;
        }
        ItemService.GiveResult result = plugin.items().give(target, resolveItem(target, args[3]));
        switch (result) {
            case GIVEN -> {
                if (sender != target) msg().send(sender, "&aObjeto entregado a &f" + target.getName() + "&a.");
            }
            case NO_EXPEDITION -> msg().send(sender, "&c" + target.getName() + " no tiene expedición activa.");
            case OUTSIDE_DUNGEON -> msg().send(sender, "&c" + target.getName() + " no está dentro de su Dungeon.");
            case UNKNOWN_ITEM -> msg().send(sender, "&cEse objeto no existe en la Dungeon actual de " + target.getName() + ".");
            case ALREADY_HAS -> msg().send(sender, "&e" + target.getName() + " ya tiene ese objeto.");
            case INVENTORY_FULL -> msg().send(sender, "&c" + target.getName() + " tiene el inventario lleno.");
        }
    }

    /** /dungeons npc interact <jugador> <dungeon>: accion del clic en el NPC (consola, Citizens, FancyNpcs...). */
    private void npc(CommandSender sender, String label, String[] args) {
        if (args.length >= 4 && args[1].equalsIgnoreCase("welcome")) {
            Player viewer = Bukkit.getPlayerExact(args[2]);
            Optional<DungeonDefinition> guideDungeon = plugin.registry().get(args[3].toLowerCase(Locale.ROOT));
            if (viewer == null) {
                msg().send(sender, "&cEse jugador no está conectado.");
            } else if (guideDungeon.isEmpty()) {
                msg().send(sender, "&cEsa dungeon no existe.");
            } else {
                plugin.welcome().open(viewer, guideDungeon.get());
            }
            return;
        }
        if (args.length < 4 || !args[1].equalsIgnoreCase("interact")) {
            msg().send(sender, "&cUso: /" + label + " npc <interact|welcome> <jugador> <dungeon>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            msg().send(sender, "&cEse jugador no está conectado.");
            return;
        }
        NpcService.Result result = plugin.npcs().interact(target, args[3].toLowerCase(Locale.ROOT));
        if (result == NpcService.Result.UNKNOWN_DUNGEON) {
            msg().send(sender, "&cEsa dungeon no existe.");
        } else if (result == NpcService.Result.NO_NPC) {
            msg().send(sender, "&cEsa dungeon no tiene NPC de progresión.");
        }
    }

    private void openAdminMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        new AdminMenu(plugin).open(player);
    }

    private void giveWand(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg().send(sender, "&cSolo un jugador puede usar este comando.");
            return;
        }
        plugin.wands().give(player);
    }

    /** /dungeons guide [dungeon]: abre la guia en forma de libro. */
    private void guide(Player player, String[] args) {
        DungeonDefinition dungeon = null;
        if (args.length >= 2) {
            dungeon = plugin.registry().get(args[1].toLowerCase(Locale.ROOT)).orElse(null);
        }
        if (dungeon == null) {
            dungeon = manager().get(player.getUniqueId())
                    .flatMap(e -> plugin.registry().byNumber(e.dungeonNumber())).orElse(null);
        }
        if (dungeon == null) {
            dungeon = plugin.registry().byNumber(1).orElse(null);
        }
        if (dungeon == null) {
            msg().send(player, "&cTodavía no hay dungeons.");
            return;
        }
        plugin.welcome().open(player, dungeon);
    }

    /** Admite nombres cortos: "fire" -> "key_fire". */
    private String resolveItem(Player target, String input) {
        return manager().get(target.getUniqueId())
                .flatMap(e -> plugin.registry().byNumber(e.dungeonNumber()))
                .map(d -> Ids.resolve(d.questItems().keySet(), input))
                .orElse(input.toLowerCase(Locale.ROOT));
    }

    /** Admite nombres cortos: "fire" -> "fire_seal". */
    private String resolvePuzzle(Player target, String input) {
        return manager().get(target.getUniqueId())
                .flatMap(e -> plugin.registry().byNumber(e.dungeonNumber()))
                .map(d -> Ids.resolve(d.puzzles().keySet(), input))
                .orElse(input.toLowerCase(Locale.ROOT));
    }

    // ============================================================
    // AYUDA / UTILIDADES
    // ============================================================

    private void help(CommandSender sender, String label) {
        msg().raw(sender, LINE);
        msg().raw(sender, "&b&lDUNGEONS &7- EXPEDICIONES");
        msg().raw(sender, "&7Atajos: &f/dstart /dinfo /dguide /dparty &7· Admin: &f/dkey /dadmin /dwand");
        msg().raw(sender, "&f/" + label + " &7→ Menú · &f/" + label + " guide &7→ Guía de la dungeon");
        msg().raw(sender, "&f/" + label + " start &7→ Ver condiciones");
        msg().raw(sender, "&f/" + label + " accept &7→ Aceptar condiciones");
        msg().raw(sender, "&f/" + label + " cancel &7→ Cancelar condiciones");
        msg().raw(sender, "&f/" + label + " info &7→ Ver tu expedición");
        msg().raw(sender, "&f/" + label + " continue &7→ Volver a tu Dungeon");
        msg().raw(sender, "&f/" + label + " puzzles &7→ Ver tus puzzles");
        msg().raw(sender, "&f/" + label + " items &7→ Ver tus objetos de misión");
        msg().raw(sender, "&f/" + label + " bosses &7→ Ver tu progreso con los bosses");
        msg().raw(sender, "&f/" + label + " claim &7→ Reclamar recompensas pendientes");
        msg().raw(sender, "&f/" + label + " party &7→ Grupos: create, invite, accept, leave...");
        if (sender.hasPermission("dungeons.admin")) {
            msg().raw(sender, "&8Admin: &7list, show <dungeon>, reload, levelup, reset [jugador],");
            msg().raw(sender, "&8puzzle complete <jugador> <puzzle>, gate <dungeon> <puerta>,");
            msg().raw(sender, "&8item give <jugador> <objeto>, boss (ver /" + label + " boss)");
            msg().raw(sender, "&8admin (menú), wand, zone (ver /" + label + " zone), npc interact <jugador> <dungeon>");
            msg().raw(sender, "&8room (salas de boss, ver /" + label + " room)");
        }
        msg().raw(sender, LINE);
    }

    /** Location de entrada de una dungeon, o null si su mundo no esta cargado. */
    private Location entryLocation(DungeonDefinition dungeon) {
        World world = Bukkit.getWorld(dungeon.world());
        if (world == null) return null;
        return dungeon.locations().get(dungeon.entry()).toLocation(world);
    }

    private void teleport(Player player, Location location) {
        player.teleportAsync(location).thenAccept(ok -> {
            if (!ok) {
                msg().send(player, "&cNo se pudo teletransportarte a la Dungeon.");
            }
        });
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("boss") && sender.hasPermission("dungeons.admin")) {
            return bossCommand.complete(args);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("zone") && sender.hasPermission("dungeons.admin")) {
            return zoneCommand.complete(args);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("room") && sender.hasPermission("dungeons.admin")) {
            return roomCommand.complete(args);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("party") && sender instanceof Player partyPlayer) {
            return partyCommand.complete(partyPlayer, args);
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("npc") && sender.hasPermission("dungeons.admin")) {
            String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
            if (args.length == 2) {
                return List.of("interact").stream().filter(s -> s.startsWith(typed)).toList();
            }
            if (args.length == 3) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
            }
            if (args.length == 4) {
                return plugin.registry().all().stream().map(DungeonDefinition::id)
                        .filter(s -> s.startsWith(typed)).toList();
            }
            return List.of();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("guide")) {
            String typedGuide = args[1].toLowerCase(Locale.ROOT);
            return plugin.registry().all().stream().map(DungeonDefinition::id)
                    .filter(s -> s.startsWith(typedGuide)).toList();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>(PLAYER_SUBS);
            if (sender.hasPermission("dungeons.admin")) options.addAll(ADMIN_SUBS);
            String typed = args[0].toLowerCase(Locale.ROOT);
            return options.stream().filter(s -> s.startsWith(typed)).toList();
        }
        if (args.length == 2 && sender.hasPermission("dungeons.admin")) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            if (args[0].equalsIgnoreCase("show")) {
                return plugin.registry().all().stream().map(DungeonDefinition::id)
                        .filter(s -> s.startsWith(typed)).toList();
            }
            if (args[0].equalsIgnoreCase("gate")) {
                return plugin.registry().all().stream().map(DungeonDefinition::id)
                        .filter(s -> s.startsWith(typed)).toList();
            }
            if (args[0].equalsIgnoreCase("item")) {
                return List.of("give").stream().filter(s -> s.startsWith(typed)).toList();
            }
            if (args[0].equalsIgnoreCase("puzzle")) {
                return List.of("complete").stream().filter(s -> s.startsWith(typed)).toList();
            }
            if (args[0].equalsIgnoreCase("reset")) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
            }
        }
        if (args.length == 3 && sender.hasPermission("dungeons.admin")
                && (args[0].equalsIgnoreCase("puzzle") || args[0].equalsIgnoreCase("item"))) {
            String typed = args[2].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
        }
        if (args.length == 4 && sender.hasPermission("dungeons.admin")) {
            String typed = args[3].toLowerCase(Locale.ROOT);
            if (args[0].equalsIgnoreCase("puzzle")) {
                return plugin.registry().all().stream().flatMap(d -> d.puzzles().keySet().stream())
                        .filter(s -> s.startsWith(typed)).toList();
            }
            if (args[0].equalsIgnoreCase("item")) {
                return plugin.registry().all().stream().flatMap(d -> d.questItems().keySet().stream())
                        .filter(s -> s.startsWith(typed)).toList();
            }
        }
        return List.of();
    }
}
