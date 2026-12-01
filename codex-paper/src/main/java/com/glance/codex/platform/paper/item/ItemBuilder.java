package com.glance.codex.platform.paper.item;

import com.glance.codex.api.collectable.config.model.ItemConfig;
import com.glance.codex.api.collectable.config.model.LineWrapConfig;
import com.glance.codex.api.text.PlaceholderService;
import com.glance.codex.platform.paper.config.model.ItemEntry;
import com.glance.codex.utils.item.LoreMergeMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A flexible builder for {@link ItemStack}s that integrates with
 * {@link ItemEntry} model definitions and version-safe text system
 *
 * @author Cammy
 */
public class ItemBuilder {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final ItemStack item;

    private ItemBuilder(@NotNull ItemStack item) {
        this.item = item;
    }

    /**
     * Creates a new builder with a blank item of the given material
     *
     * @param material the material type
     * @return the builder instance
     */
    public static ItemBuilder of(@NotNull Material material) {
        return new ItemBuilder(new ItemStack(material));
    }

    /**
     * Builds an {@link ItemBuilder} from a model entry
     *
     * @param entry  the model defined item entry
     * @param player the player context for formatting (can be null)
     * @return the configured item builder
     */
    public static ItemBuilder fromConfig(
            @Nullable ItemConfig entry,
            @Nullable OfflinePlayer player,
            @Nullable PlaceholderService resolver
    ) {
        // Guard against an unconfigured item entry (missing/null config section) so a
        // single misconfigured slot degrades to a placeholder instead of failing the render
        if (entry == null) {
            return of(Material.BARRIER);
        }

        LineWrapConfig wrapOptions = (entry.lineWrap() != null)
                ? entry.lineWrap()
                : new LineWrapConfig(){};

        ItemBuilder builder = of(entry.material());

        builder.item.editMeta(meta -> {
            String nameRaw = entry.rawDisplayName();
            List<String> loreRaw = (entry.lore() == null) ? List.of() : entry.lore();

            if (resolver != null) {
                nameRaw = resolver.apply(nameRaw, player);
                loreRaw = resolver.apply(loreRaw, player);
            }

            Component nameComponent = upright(nameRaw);
            List<String> wrappedLoreLines = wrapLoreLines(loreRaw, wrapOptions);
            List<Component> loreComponents = wrappedLoreLines.stream()
                    .map(ItemBuilder::upright)
                    .toList();

            meta.displayName(nameComponent);
            applyLore(meta, loreComponents, entry.loreMergeMode());

            if (entry.flags() != null) entry.flags().forEach(meta::addItemFlags);

            // todo check version for this
            if (entry.customModelData() != null && getModelDataMode(meta) == ModelDataMode.INTEGER) {
                meta.setCustomModelData(entry.customModelData());
            }

            if (entry.glint()) {
                @NotNull Enchantment fake = (builder.item.getType() == Material.BOW)
                        ? Enchantment.AQUA_AFFINITY
                        : Enchantment.INFINITY;

                meta.addEnchant(fake, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }

            if (entry instanceof ItemEntry item) {
                NamespacedKey model = item.itemModel() == null ? null : NamespacedKey.fromString(item.itemModel());
                if (model != null) meta.setItemModel(model);
                if (item.hideTooltip()) meta.setHideTooltip(true);
            }

            // todo skull & 1.20.5+ component system (will need updated api version so new util)
        });

        return builder;
    }

    // The client italicises item names and lore unless told otherwise, so italic is opt-in through <italic>
    private static @NotNull Component upright(@NotNull String raw) {
        return mm.deserialize(raw).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static void applyLore(
            @NotNull ItemMeta meta,
            @NotNull List<Component> newLore,
            @Nullable LoreMergeMode mode
    ) {
        List<Component> existing = meta.lore() != null ? meta.lore() : List.of();
        if (existing == null) existing = List.of();

        List<Component> merged = switch (mode) {
            case null -> newLore;
            case LoreMergeMode.REPLACE -> newLore;
            case LoreMergeMode.APPEND -> Stream.concat(existing.stream(), newLore.stream()).toList();
            case LoreMergeMode.PREPEND -> Stream.concat(newLore.stream(), existing.stream()).toList();
            case LoreMergeMode.IGNORE_IF_PRESENT -> existing.isEmpty() ? newLore : existing;
        };

        meta.lore(merged);
    }

    private static List<String> wrapLoreLines(@NotNull List<String> rawLore, @NotNull LineWrapConfig opts) {
        List<String> result = new ArrayList<>();

        for (String line : rawLore) {
            if (opts.maxLineLength() == Integer.MAX_VALUE || opts.maxLineLength() < 0) {
                result.add(line);
                continue;
            }

            String[] words = line.split(" ");
            StringBuilder current = new StringBuilder();

            for (String word : words) {
                if (current.length() + word.length() + 1 > opts.maxLineLength()) {
                    if (!current.isEmpty()) {
                        result.add(current.toString());
                        current.setLength(0);
                    }

                    if (opts.breakWords() && word.length() > opts.maxLineLength()) {
                        for (int i = 0; i < word.length(); i += opts.maxLineLength()) {
                            int end = Math.min(word.length(), i + opts.maxLineLength());
                            result.add(word.substring(i, end));
                        }
                    } else {
                        current.append(word);
                    }
                } else {
                    if (!current.isEmpty()) current.append(" ");
                    current.append(word);
                }
            }

            if (!current.isEmpty()) result.add(current.toString());
        }

        return result;
    }

    /**
     * Determines which model data format is supported on the current server version
     *
     * @param meta the item meta to test
     * @return the supported model data mode
     */
    public static @NotNull ModelDataMode getModelDataMode(@NotNull ItemMeta meta) {
        return ModelDataMode.INTEGER;
    }

    /**
     * Enum indicating which model data format should be used when applying custom visuals
     */
    public enum ModelDataMode {
        INTEGER,
        COMPONENT
    }

    public ItemStack build() {
        return item;
    }

}
