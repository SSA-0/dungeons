package club.akipvp.dungeons.zone;

/** Seleccion de dos esquinas hecha con la varita (en memoria, por jugador). */
public final class Selection {

    public record Pos(String world, int x, int y, int z) {}

    private Pos pos1;
    private Pos pos2;

    public Pos pos1() { return pos1; }

    public Pos pos2() { return pos2; }

    public void setPos1(Pos pos1) { this.pos1 = pos1; }

    public void setPos2(Pos pos2) { this.pos2 = pos2; }

    /** Las dos esquinas existen y estan en el mismo mundo. */
    public boolean complete() {
        return pos1 != null && pos2 != null && pos1.world().equals(pos2.world());
    }

    public String world() { return pos1.world(); }

    public int minX() { return Math.min(pos1.x(), pos2.x()); }

    public int minY() { return Math.min(pos1.y(), pos2.y()); }

    public int minZ() { return Math.min(pos1.z(), pos2.z()); }

    public int maxX() { return Math.max(pos1.x(), pos2.x()); }

    public int maxY() { return Math.max(pos1.y(), pos2.y()); }

    public int maxZ() { return Math.max(pos1.z(), pos2.z()); }

    public long volume() {
        return (long) (maxX() - minX() + 1) * (maxY() - minY() + 1) * (maxZ() - minZ() + 1);
    }
}
