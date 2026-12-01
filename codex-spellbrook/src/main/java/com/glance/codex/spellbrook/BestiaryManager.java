package com.glance.codex.spellbrook;

import com.glance.codex.api.collectable.CollectableManager;
import com.glance.codex.api.collectable.CollectableRepository;
import com.glance.codex.utils.lifecycle.Manager;
import com.google.auto.service.AutoService;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import io.lumine.mythic.bukkit.events.MythicMobDeathEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * Fills the Bestiary in from MythicMobs kills: the first kill unlocks the mob's entry and every kill adds to its count.
 *
 * <p>An entry counts the mob whose internal name is its id, plus any listed under its {@code mobs} key.
 */
@Singleton
@AutoService(Manager.class)
public class BestiaryManager implements Manager, Listener {

    public static final String NAMESPACE = "bestiary";

    private static final String PROBE = "io.lumine.mythic.bukkit.events.MythicMobDeathEvent";
    private static final String ONLY = "so the Bestiary only fills in from 'collectables unlock'";

    private final Plugin plugin;
    private final CollectableManager collectables;

    private Map<String, String> entryByMob = Map.of();

    // Codex builds a new repository on every reload, so a different instance means the mob lists may have changed
    private @Nullable CollectableRepository mappedFrom;

    @Inject
    public BestiaryManager(@NotNull Plugin plugin, @NotNull CollectableManager collectables) {
        this.plugin = plugin;
        this.collectables = collectables;
    }

    @Override
    public void onEnable() {
        if (!eventPresent()) {
            plugin.getLogger().info(loaded()
                    ? "The loaded MythicMobs does not publish MythicMobDeathEvent, " + ONLY
                    : "MythicMobs is not loaded, " + ONLY);
            return;
        }
        Kills.listen(plugin, this);
        plugin.getLogger().info("Recording MythicMobs kills in the Bestiary");
    }

    private boolean loaded() {
        return plugin.getServer().getPluginManager().getPlugin("MythicMobs") != null;
    }

    private boolean eventPresent() {
        try {
            Class.forName(PROBE, false, getClass().getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    void record(@NotNull Player killer, @NotNull String mobId) {
        String entry = entryFor(mobId);
        if (entry == null) return;

        NamespacedKey key = NamespacedKey.fromString(NAMESPACE + ":" + entry);
        if (key == null) {
            plugin.getLogger().warning("Bestiary entry '" + entry + "' cannot be a collectable key");
            return;
        }

        collectables.unlock(killer, key).exceptionally(error -> {
            plugin.getLogger().log(Level.WARNING, "Could not unlock " + key + " for " + killer.getName(), error);
            return false;
        });
        collectables.addCount(killer, key, 1).exceptionally(error -> {
            plugin.getLogger().log(Level.WARNING, "Could not count a kill of " + mobId + " for " + killer.getName(), error);
            return 0L;
        });
    }

    // Lazy, because managers enable before Codex has loaded any repository
    private @Nullable String entryFor(@NotNull String mobId) {
        CollectableRepository repo = collectables.getRepo(NAMESPACE);
        if (repo == null) return null;
        if (repo != mappedFrom) {
            entryByMob = mobsOf(repo);
            mappedFrom = repo;
        }
        return entryByMob.get(mobId.toLowerCase(Locale.ROOT));
    }

    private @NotNull Map<String, String> mobsOf(@NotNull CollectableRepository repo) {
        Map<String, String> byMob = new HashMap<>();
        for (String id : repo.entries().keySet()) byMob.put(id.toLowerCase(Locale.ROOT), id);

        ConfigurationSection entries = entriesSection();
        if (entries == null) return byMob;
        for (String id : entries.getKeys(false)) {
            if (!repo.entries().containsKey(id)) continue;
            for (String mob : entries.getStringList(id + ".mobs")) {
                String previous = byMob.put(mob.toLowerCase(Locale.ROOT), id);
                if (previous != null && !previous.equals(id)) {
                    plugin.getLogger().warning("Mob '" + mob + "' is claimed by both '" + previous + "' and '"
                            + id + "' in the Bestiary, so it counts towards '" + id + "'");
                }
            }
        }
        return byMob;
    }

    // Codex ignores the mobs key, so it is read from whichever repository file declares the namespace
    private @Nullable ConfigurationSection entriesSection() {
        File[] files = new File(plugin.getDataFolder(), "collectables").listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return null;
        for (File file : files) {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
            if (NAMESPACE.equals(yml.getString("namespace"))) return yml.getConfigurationSection("entries");
        }
        return null;
    }

    // Apart from the manager because Guice reads its method signatures, and one naming the event throws without MythicMobs
    private static final class Kills {

        static void listen(@NotNull Plugin plugin, @NotNull BestiaryManager bestiary) {
            plugin.getServer().getPluginManager().registerEvent(
                    MythicMobDeathEvent.class,
                    bestiary,
                    EventPriority.MONITOR,
                    (listener, event) -> {
                        MythicMobDeathEvent death = (MythicMobDeathEvent) event;
                        if (death.getKiller() instanceof Player killer) {
                            bestiary.record(killer, death.getMobType().getInternalName());
                        }
                    },
                    plugin,
                    true
            );
        }
    }
}
