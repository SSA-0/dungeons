package club.akipvp.dungeons.room;

import club.akipvp.dungeons.zone.Selection;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/** Sala de boss: cuboide al que solo entra un grupo con las llaves necesarias. */
public final class BossRoom {

    private final String name;
    private String world;
    private int minX, minY, minZ, maxX, maxY, maxZ;
    private final List<String> keys = new ArrayList<>();
    private int required = 3;
    private boolean exclusive = true;
    private boolean consumeKeys = false;
    private int releaseSeconds = 60;
    private String boss;

    public BossRoom(String name, String world) {
        this.name = name;
        this.world = world;
    }

    public String name() { return name; }

    public String world() { return world; }

    public int minX() { return minX; }

    public int minY() { return minY; }

    public int minZ() { return minZ; }

    public int maxX() { return maxX; }

    public int maxY() { return maxY; }

    public int maxZ() { return maxZ; }

    /** IDs de los objetos de mision que cuentan como llaves. */
    public List<String> keys() { return keys; }

    /** Cuantas llaves distintas debe reunir el grupo (maximo: las que haya en la lista). */
    public int required() { return required; }

    /** Si true, la sala queda reservada para el primer grupo que entra. */
    public boolean exclusive() { return exclusive; }

    public boolean consumeKeys() { return consumeKeys; }

    /** Segundos sin nadie del grupo dentro para liberar la reserva. */
    public int releaseSeconds() { return releaseSeconds; }

    /** ID del boss de la sala (al morir, la reserva se libera). Puede ser null. */
    public String boss() { return boss; }

    public void setRequired(int required) { this.required = required; }

    public void setExclusive(boolean exclusive) { this.exclusive = exclusive; }

    public void setConsumeKeys(boolean consumeKeys) { this.consumeKeys = consumeKeys; }

    public void setReleaseSeconds(int releaseSeconds) { this.releaseSeconds = releaseSeconds; }

    public void setBoss(String boss) { this.boss = boss; }

    public void setBounds(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.world = world;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public void setBounds(Selection s) {
        setBounds(s.world(), s.minX(), s.minY(), s.minZ(), s.maxX(), s.maxY(), s.maxZ());
    }

    public boolean contains(Location loc) {
        if (loc.getWorld() == null || !loc.getWorld().getName().equals(world)) return false;
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public Location center(World w) {
        return new Location(w, (minX + maxX + 1) / 2.0, maxY + 1, (minZ + maxZ + 1) / 2.0);
    }

    public String size() {
        return (maxX - minX + 1) + "x" + (maxY - minY + 1) + "x" + (maxZ - minZ + 1);
    }
}
