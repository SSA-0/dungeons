package club.akipvp.dungeons.boss;

import club.akipvp.dungeons.zone.MobSpawner;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.MythicBukkit;
import org.bukkit.Location;

import java.util.List;
import java.util.UUID;

/** Spawner de mobs con la API de MythicMobs. Solo se instancia si MythicMobs esta activo. */
public final class MythicMobSpawner implements MobSpawner {

    @Override
    public boolean exists(String mobId) {
        return MythicBukkit.inst().getMobManager().getMythicMob(mobId).isPresent();
    }

    @Override
    public List<String> listMobs() {
        return MythicBukkit.inst().getMobManager().getMobTypes().stream()
                .map(mob -> mob.getInternalName())
                .sorted()
                .toList();
    }

    @Override
    public UUID spawn(String mobId, Location location) {
        var mob = MythicBukkit.inst().getMobManager().getMythicMob(mobId).orElse(null);
        if (mob == null) return null;

        var active = mob.spawn(BukkitAdapter.adapt(location), 1);
        if (active == null) return null;
        return active.getEntity().getBukkitEntity().getUniqueId();
    }
}
