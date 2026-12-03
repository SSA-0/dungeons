package club.akipvp.dungeons.zone;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/** Zona cuboide donde aparecen mobs pequeños de una Dungeon. */
public final class SpawnZone {

    private final String name;
    private String world;
    private int minX, minY, minZ, maxX, maxY, maxZ;
    private final List<String> mobs = new ArrayList<>();
    private boolean enabled = true;
    private int maxAlive = 6;
    private int spawnAmount = 2;
    private int intervalSeconds = 15;
    private double activationRadius = 40.0;

    public SpawnZone(String name, String world) {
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

    public List<String> mobs() { return mobs; }

    public boolean enabled() { return enabled; }

    public int maxAlive() { return maxAlive; }

    public int spawnAmount() { return spawnAmount; }

    public int intervalSeconds() { return intervalSeconds; }

    public double activationRadius() { return activationRadius; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public void setMaxAlive(int maxAlive) { this.maxAlive = maxAlive; }

    public void setSpawnAmount(int spawnAmount) { this.spawnAmount = spawnAmount; }

    public void setIntervalSeconds(int intervalSeconds) { this.intervalSeconds = intervalSeconds; }

    public void setActivationRadius(double activationRadius) { this.activationRadius = activationRadius; }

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

    /** true si la ubicacion esta dentro de la zona ampliada 'extra' bloques en cada direccion. */
    public boolean isNear(Location loc, double extra) {
        if (loc.getWorld() == null || !loc.getWorld().getName().equals(world)) return false;
        return loc.getX() >= minX - extra && loc.getX() <= maxX + 1 + extra
                && loc.getY() >= minY - extra && loc.getY() <= maxY + 1 + extra
                && loc.getZ() >= minZ - extra && loc.getZ() <= maxZ + 1 + extra;
    }

    public Location center(World w) {
        return new Location(w, (minX + maxX + 1) / 2.0, maxY + 1, (minZ + maxZ + 1) / 2.0);
    }

    public String size() {
        return (maxX - minX + 1) + "x" + (maxY - minY + 1) + "x" + (maxZ - minZ + 1);
    }
}
