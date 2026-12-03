package club.akipvp.dungeons;

import club.akipvp.dungeons.boss.BossService;
import club.akipvp.dungeons.boss.MythicListener;
import club.akipvp.dungeons.command.DungeonsCommand;
import club.akipvp.dungeons.command.ShortcutCommands;
import club.akipvp.dungeons.inventory.InventoryVault;
import club.akipvp.dungeons.kit.KitService;
import club.akipvp.dungeons.welcome.WelcomeService;
import club.akipvp.dungeons.dungeon.DungeonRegistry;
import club.akipvp.dungeons.expedition.ExpeditionListener;
import club.akipvp.dungeons.expedition.ExpeditionManager;
import club.akipvp.dungeons.item.ItemListener;
import club.akipvp.dungeons.item.ItemService;
import club.akipvp.dungeons.puzzle.PuzzleService;
import club.akipvp.dungeons.boss.MythicMobSpawner;
import club.akipvp.dungeons.dungeon.DungeonEditor;
import club.akipvp.dungeons.menu.ChatPrompt;
import club.akipvp.dungeons.menu.MenuListener;
import club.akipvp.dungeons.npc.NpcService;
import club.akipvp.dungeons.party.PartyListener;
import club.akipvp.dungeons.party.PartyService;
import club.akipvp.dungeons.room.RoomListener;
import club.akipvp.dungeons.room.RoomManager;
import club.akipvp.dungeons.util.Messages;
import club.akipvp.dungeons.zone.WandListener;
import club.akipvp.dungeons.zone.WandService;
import club.akipvp.dungeons.zone.ZoneManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

public final class DungeonsPlugin extends JavaPlugin {

    private DungeonRegistry registry;
    private ExpeditionManager expeditions;
    private PuzzleService puzzles;
    private ItemService items;
    private BossService bosses;
    private NpcService npcs;
    private DungeonEditor editor;
    private WandService wands;
    private ZoneManager zones;
    private ChatPrompt prompts;
    private PartyService parties;
    private RoomManager rooms;
    private InventoryVault vault;
    private KitService kits;
    private WelcomeService welcome;
    private Messages messages;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveDefaultDungeonFiles();

        this.messages = new Messages(this);
        this.registry = new DungeonRegistry(this);
        this.registry.load();

        this.expeditions = new ExpeditionManager(this);
        this.expeditions.load();

        this.puzzles = new PuzzleService(this);
        this.items = new ItemService(this);

        this.bosses = new BossService(this);
        this.bosses.load();

        this.npcs = new NpcService(this);
        this.editor = new DungeonEditor(this);
        this.wands = new WandService(this);
        this.zones = new ZoneManager(this);
        this.zones.load();
        this.prompts = new ChatPrompt(this);
        this.parties = new PartyService(this);
        this.rooms = new RoomManager(this);
        this.rooms.load();
        this.vault = new InventoryVault(this);
        this.kits = new KitService(this);
        this.welcome = new WelcomeService(this);

        getServer().getPluginManager().registerEvents(new ExpeditionListener(this), this);
        getServer().getPluginManager().registerEvents(new ItemListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        getServer().getPluginManager().registerEvents(new WandListener(this), this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(new PartyListener(this), this);
        getServer().getPluginManager().registerEvents(new RoomListener(this), this);

        if (getServer().getPluginManager().isPluginEnabled("MythicMobs")) {
            getServer().getPluginManager().registerEvents(new MythicListener(this), this);
            zones.setSpawner(new MythicMobSpawner());
            getLogger().info("Integración con MythicMobs activa.");
        } else {
            getLogger().warning("MythicMobs no está activo: los bosses no registrarán daño ni muertes.");
        }

        zones.start();
        rooms.start();

        DungeonsCommand handler = new DungeonsCommand(this);
        PluginCommand command = getCommand("dungeons");
        if (command != null) {
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }
        ShortcutCommands shortcuts = new ShortcutCommands(this, handler);
        for (String name : List.of("dstart", "dinfo", "dguide", "dparty", "dkey", "dadmin", "dwand")) {
            PluginCommand shortcut = getCommand(name);
            if (shortcut != null) {
                shortcut.setExecutor(shortcuts);
                shortcut.setTabCompleter(shortcuts);
            }
        }

        getLogger().info("Dungeons cargado: " + registry.all().size() + " dungeon(s), "
                + "expediciones activas: " + countActive());
    }

    @Override
    public void onDisable() {
        if (expeditions != null) {
            expeditions.save();
        }
        if (bosses != null) {
            bosses.save();
        }
        if (zones != null) {
            zones.stop();
        }
        if (rooms != null) {
            rooms.stop();
        }
    }

    private int countActive() {
        return (int) getServer().getOnlinePlayers().stream()
                .filter(p -> expeditions.has(p.getUniqueId())).count();
    }

    /** Copia las dungeons incluidas la primera vez (no pisa tus cambios). */
    private void saveDefaultDungeonFiles() {
        File aetheria = new File(getDataFolder(), "dungeons/aetheria.yml");
        if (!aetheria.exists()) {
            saveResource("dungeons/aetheria.yml", false);
        }
    }

    public void reloadAll() {
        reloadConfig();
        messages.reload();
        registry.load();
        zones.load();
        zones.restartTask();
        rooms.load();
    }

    public DungeonRegistry registry() { return registry; }

    public ExpeditionManager expeditions() { return expeditions; }

    public PuzzleService puzzles() { return puzzles; }

    public ItemService items() { return items; }

    public BossService bosses() { return bosses; }

    public NpcService npcs() { return npcs; }

    public DungeonEditor editor() { return editor; }

    public WandService wands() { return wands; }

    public ZoneManager zones() { return zones; }

    public ChatPrompt prompts() { return prompts; }

    public PartyService parties() { return parties; }

    public RoomManager rooms() { return rooms; }

    public InventoryVault vault() { return vault; }

    public KitService kits() { return kits; }

    public WelcomeService welcome() { return welcome; }

    public Messages messages() { return messages; }
}
