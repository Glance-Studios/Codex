package com.glance.codex.platform.paper.menu.config;

import com.glance.codex.platform.paper.config.engine.annotation.Config;
import com.glance.codex.platform.paper.config.engine.annotation.ConfigPath;
import com.glance.codex.platform.paper.config.model.ItemEntry;
import com.glance.codex.platform.paper.menu.config.codec.SlotSpec;
import com.google.auto.service.AutoService;
import com.google.inject.Singleton;
import lombok.Data;
import lombok.experimental.Accessors;
import org.bukkit.Material;

import java.util.List;

@Data
@Accessors(fluent = true)
// Without it the menu is injected a fresh default instance and the yml is silently ignored
@Singleton
@Config(path = "menus/collectables")
@AutoService(Config.Handler.class)
public class CollectableMenuConfig implements Config.Handler {

    @ConfigPath("title") private String title = "";
    @ConfigPath("rows") private int rows = 6;

    // Entry grid
    @ConfigPath("entry.slots") private SlotSpec entrySlots= SlotSpec.of("rows:1-4");
    @ConfigPath("entry.nav.prev") private SlotSpec entryPrev = SlotSpec.of("row:5 col:1");
    @ConfigPath("entry.nav.next") private SlotSpec entryNext = SlotSpec.of("row:5 col:9");

    // Repository strip/grid + its nav
    @ConfigPath("repo.slots") private SlotSpec repoSlots = SlotSpec.of("row:6 cols:2-8");
    @ConfigPath("repo.nav.prev") private SlotSpec repoPrev = SlotSpec.of("row:6 col:1");
    @ConfigPath("repo.nav.next") private SlotSpec repoNext = SlotSpec.of("row:6 col:9");

    /** Namespaces by tab, so art that draws a tab's icon keeps its repo even when one is missing. */
    @ConfigPath("repo.order") private List<String> repoOrder = List.of();

    // Filler
    @ConfigPath("items.filler") private ItemEntry filler = ItemEntry
            .of(Material.LIGHT_GRAY_STAINED_GLASS_PANE).name("<gray> ");

    // Buttons
    @ConfigPath("items.repo.next") private ItemEntry repoNextItem = ItemEntry
            .of(Material.ARROW).name("<green>Next");
    @ConfigPath("items.repo.prev") private ItemEntry repoPrevItem = ItemEntry
            .of(Material.ARROW).name("<green>Previous");
    @ConfigPath("items.entry.next") private ItemEntry entryNextItem = ItemEntry
            .of(Material.ARROW).name("<green>Next Page");
    @ConfigPath("items.entry.prev") private ItemEntry entryPrevItem = ItemEntry
            .of(Material.ARROW).name("<green>Previous Page");

}
