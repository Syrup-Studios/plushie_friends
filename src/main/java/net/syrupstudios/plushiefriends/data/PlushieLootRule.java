package net.syrupstudios.plushiefriends.data;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Parsed data-pack loot rule that rolls plushies on matching loot tables. */
public record PlushieLootRule(
        ResourceLocation id,
        List<Entry> entries,
        int totalWeight,
        double chance,
        int rolls,
        List<ResourcePattern> includeTables,
        List<ResourcePattern> excludeTables
) {
    public record Entry(String ownerName, List<String> lore, int weight) {
    }

    public boolean matches(ResourceLocation lootTableId) {
        if (lootTableId == null) {
            return false;
        }
        boolean included = false;
        for (ResourcePattern pattern : includeTables) {
            if (pattern.matches(lootTableId)) {
                included = true;
                break;
            }
        }
        if (!included) {
            return false;
        }
        for (ResourcePattern pattern : excludeTables) {
            if (pattern.matches(lootTableId)) {
                return false;
            }
        }
        return true;
    }

    public Entry pick(RandomSource random) {
        if (entries.size() == 1) {
            return entries.get(0);
        }
        int target = random.nextInt(totalWeight);
        for (Entry entry : entries) {
            if (target < entry.weight()) {
                return entry;
            }
            target -= entry.weight();
        }
        return entries.get(entries.size() - 1);
    }
}
