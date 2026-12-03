package club.akipvp.dungeons.zone;

import org.bukkit.Location;

import java.util.List;
import java.util.UUID;

/** Como se hace aparecer un mob. La implementacion usa MythicMobs. */
public interface MobSpawner {

    boolean exists(String mobId);

    /** Nombres de todos los mobs disponibles, ordenados. */
    List<String> listMobs();

    /** Hace aparecer el mob; devuelve el UUID de la entidad o null si fallo. */
    UUID spawn(String mobId, Location location);
}
