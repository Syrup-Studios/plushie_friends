package net.syrupstudios.plushiefriends.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
//? if fabric
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.syrupstudios.plushiefriends.PlushieFriends;
import net.syrupstudios.plushiefriends.item.PlushieItemData;
import net.syrupstudios.plushiefriends.util.PlushieNbtHelper;
import net.syrupstudios.plushiefriends.util.PlushieProfileManager;
import net.syrupstudios.syruplibrary.profile.SyrupProfiles;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Loads plushie loot injection rules from data packs and applies them to loot generation. */
public class PlushieDataManager extends SimplePreparableReloadListener<PlushieDataManager.LoadedData>
        //? if fabric
        implements IdentifiableResourceReloadListener
{
    private static final FileToIdConverter LOOT_CONVERTER = FileToIdConverter.json("plushie_friends/loot");

    private static volatile LoadedData current = LoadedData.EMPTY;
    private static volatile boolean serverRunning = false;

    @Override
    protected LoadedData prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        List<PlushieLootRule> rules = loadLootRules(resourceManager);
        rules.sort(Comparator.comparing(rule -> rule.id().toString()));

        Set<String> ownerNames = new LinkedHashSet<>();
        for (PlushieLootRule rule : rules) {
            for (PlushieLootRule.Entry entry : rule.entries()) {
                if (!entry.ownerName().isEmpty()) {
                    ownerNames.add(entry.ownerName());
                }
            }
        }

        return new LoadedData(List.copyOf(rules), Set.copyOf(ownerNames));
    }

    @Override
    protected void apply(LoadedData prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        current = prepared;
        SyrupProfiles.clearCache();
        PlushieProfileManager.clearCache();
        PlushieFriends.LOGGER.info("Loaded {} plushie loot rules.", prepared.rules().size());
        if (serverRunning) {
            preloadProfiles();
        }
    }

    //? if fabric {
    @Override
    public ResourceLocation getFabricId() {
        return PlushieFriends.id("loot");
    }
    //?}

    public static void setServerRunning(boolean running) {
        serverRunning = running;
    }

    public static void preloadProfiles() {
        current.ownerNames().forEach(SyrupProfiles::preload);
    }

    @Nullable
    public static GameProfile getResolvedProfile(String ownerName, MinecraftServer server) {
        return SyrupProfiles.getOrResolveServerProfile(ownerName, server);
    }

    public static void injectLoot(ResourceLocation lootTableId, LootContext context, Consumer<ItemStack> output) {
        LoadedData data = current;
        if (data.rules().isEmpty()) {
            return;
        }
        List<PlushieLootRule> matching = data.matchingRules(lootTableId);
        if (matching.isEmpty()) {
            return;
        }

        RandomSource random = context.getRandom();
        ServerLevel level = context.getLevel();
        MinecraftServer server = level != null ? level.getServer() : null;

        for (PlushieLootRule rule : matching) {
            for (int i = 0; i < rule.rolls(); i++) {
                if (rule.chance() >= 1.0 || random.nextDouble() < rule.chance()) {
                    PlushieLootRule.Entry picked = rule.pick(random);
                    output.accept(createPlushieStack(picked.ownerName(), picked.lore(), server));
                }
            }
        }
    }

    private static ItemStack createPlushieStack(String ownerName, List<String> lore, @Nullable MinecraftServer server) {
        ItemStack stack = new ItemStack(PlushieFriends.PLUSHIE_ITEM);
        PlushieItemData.update(stack, itemTag -> {
            if (!ownerName.isEmpty()) {
                GameProfile profile = server != null ? getResolvedProfile(ownerName, server) : null;
                if (profile != null) {
                    PlushieNbtHelper.writeOwnerToBlockEntityTag(itemTag, profile);
                } else {
                    PlushieNbtHelper.writeOwnerStringToBlockEntityTag(itemTag, ownerName);
                }
            }
            if (!lore.isEmpty()) {
                PlushieNbtHelper.writeLoreToBlockEntityTag(itemTag, lore);
            }
        });
        return stack;
    }

    private static List<PlushieLootRule> loadLootRules(ResourceManager resourceManager) {
        List<PlushieLootRule> rules = new ArrayList<>();
        Map<ResourceLocation, Resource> resources = LOOT_CONVERTER.listMatchingResources(resourceManager);

        for (Map.Entry<ResourceLocation, Resource> resourceEntry : resources.entrySet()) {
            ResourceLocation ruleId = LOOT_CONVERTER.fileToId(resourceEntry.getKey());
            try (BufferedReader reader = resourceEntry.getValue().openAsReader()) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root == null || !root.isJsonObject()) {
                    PlushieFriends.LOGGER.error("Plushie loot {}: expected a JSON object", ruleId);
                    continue;
                }
                PlushieLootRule rule = parseLootRule(ruleId, root.getAsJsonObject());
                if (rule != null) {
                    rules.add(rule);
                }
            } catch (Exception e) {
                PlushieFriends.LOGGER.error("Plushie loot {}: failed to load: {}", ruleId, e.getMessage());
            }
        }
        return rules;
    }

    @Nullable
    private static PlushieLootRule parseLootRule(ResourceLocation ruleId, JsonObject obj) {
        double chance = 1.0;
        if (obj.has("chance")) {
            Double parsed = readFiniteDouble(obj.get("chance"));
            if (parsed == null || parsed < 0.0 || parsed > 1.0) {
                PlushieFriends.LOGGER.error("Plushie loot {}: 'chance' must be a number between 0 and 1", ruleId);
                return null;
            }
            chance = parsed;
        }

        int rolls = 1;
        if (obj.has("rolls")) {
            Integer parsed = readInteger(obj.get("rolls"), 0);
            if (parsed == null) {
                PlushieFriends.LOGGER.error("Plushie loot {}: 'rolls' must be an integer >= 0", ruleId);
                return null;
            }
            rolls = parsed;
        }

        // Allow higher-priority packs to disable a rule cleanly via chance: 0 or rolls: 0.
        if (chance <= 0.0 || rolls == 0) {
            return null;
        }

        List<String> fileDefaultLore = List.of();
        if (obj.has("lore")) {
            List<String> parsedLore = parseLoreList(obj.get("lore"));
            if (parsedLore == null) {
                PlushieFriends.LOGGER.error("Plushie loot {}: 'lore' must be an array of strings", ruleId);
                return null;
            }
            fileDefaultLore = parsedLore;
        }

        List<ResourcePattern> includeTables = parseLootTablePatterns(obj.get("loot_tables"), true, ruleId, "loot_tables");
        if (includeTables == null) {
            return null;
        }

        List<ResourcePattern> excludeTables = List.of();
        if (obj.has("exclude_loot_tables")) {
            excludeTables = parseLootTablePatterns(obj.get("exclude_loot_tables"), false, ruleId, "exclude_loot_tables");
            if (excludeTables == null) {
                return null;
            }
        }

        JsonElement plushiesElement = obj.get("plushies");
        if (plushiesElement == null || !plushiesElement.isJsonArray()) {
            PlushieFriends.LOGGER.error("Plushie loot {}: missing or invalid 'plushies' array", ruleId);
            return null;
        }
        JsonArray plushiesArray = plushiesElement.getAsJsonArray();
        if (plushiesArray.isEmpty()) {
            PlushieFriends.LOGGER.error("Plushie loot {}: 'plushies' must not be empty", ruleId);
            return null;
        }

        List<PlushieLootRule.Entry> entries = new ArrayList<>();
        for (int i = 0; i < plushiesArray.size(); i++) {
            parsePlushieEntry(ruleId, i, plushiesArray.get(i), fileDefaultLore, entries);
        }

        if (entries.isEmpty()) {
            PlushieFriends.LOGGER.error("Plushie loot {}: no valid plushie entries found", ruleId);
            return null;
        }

        long totalWeightSum = 0;
        for (PlushieLootRule.Entry entry : entries) {
            totalWeightSum += entry.weight();
        }
        if (totalWeightSum <= 0 || totalWeightSum > Integer.MAX_VALUE) {
            PlushieFriends.LOGGER.error("Plushie loot {}: total entry weight is out of range", ruleId);
            return null;
        }

        return new PlushieLootRule(
                ruleId,
                List.copyOf(entries),
                (int) totalWeightSum,
                chance,
                rolls,
                List.copyOf(includeTables),
                List.copyOf(excludeTables)
        );
    }

    private static void parsePlushieEntry(
            ResourceLocation ruleId,
            int index,
            JsonElement element,
            List<String> fileDefaultLore,
            List<PlushieLootRule.Entry> out
    ) {
        String stringOwner = readNonEmptyString(element);
        if (stringOwner != null) {
            out.add(new PlushieLootRule.Entry(stringOwner, fileDefaultLore, 1));
            return;
        }

        if (!element.isJsonObject()) {
            PlushieFriends.LOGGER.warn("Plushie loot {}: invalid entry at plushies[{}]", ruleId, index);
            return;
        }

        JsonObject entryObj = element.getAsJsonObject();
        String ownerName = readNonEmptyString(entryObj.get("owner_name"));
        if (ownerName == null) {
            PlushieFriends.LOGGER.warn("Plushie loot {}: missing or empty 'owner_name' at plushies[{}]",
                    ruleId, index);
            return;
        }

        int weight = 1;
        if (entryObj.has("weight")) {
            Integer parsedWeight = readInteger(entryObj.get("weight"), 1);
            if (parsedWeight == null) {
                PlushieFriends.LOGGER.warn("Plushie loot {}: invalid 'weight' at plushies[{}]", ruleId, index);
                return;
            }
            weight = parsedWeight;
        }

        List<String> effectiveLore = fileDefaultLore;
        if (entryObj.has("lore")) {
            List<String> explicitLore = parseLoreList(entryObj.get("lore"));
            if (explicitLore == null) {
                PlushieFriends.LOGGER.warn("Plushie loot {}: 'lore' must be an array of strings at plushies[{}]",
                        ruleId, index);
                return;
            }
            effectiveLore = explicitLore;
        }

        out.add(new PlushieLootRule.Entry(ownerName, effectiveLore, weight));
    }

    @Nullable
    private static List<ResourcePattern> parseLootTablePatterns(
            @Nullable JsonElement element,
            boolean requireNonEmpty,
            ResourceLocation ruleId,
            String fieldName
    ) {
        if (element == null || !element.isJsonArray()) {
            PlushieFriends.LOGGER.error("Plushie loot {}: '{}' must be an array of strings", ruleId, fieldName);
            return null;
        }
        JsonArray array = element.getAsJsonArray();
        if (requireNonEmpty && array.isEmpty()) {
            PlushieFriends.LOGGER.error("Plushie loot {}: '{}' must not be empty", ruleId, fieldName);
            return null;
        }
        List<ResourcePattern> patterns = new ArrayList<>(array.size());
        for (JsonElement item : array) {
            String raw = readString(item);
            ResourcePattern pattern = raw != null ? ResourcePattern.parseLootTable(raw) : null;
            if (pattern == null) {
                PlushieFriends.LOGGER.error("Plushie loot {}: invalid pattern in '{}'", ruleId, fieldName);
                return null;
            }
            patterns.add(pattern);
        }
        return patterns;
    }

    @Nullable
    private static List<String> parseLoreList(@Nullable JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return null;
        }
        JsonArray array = element.getAsJsonArray();
        List<String> lines = new ArrayList<>(array.size());
        for (JsonElement item : array) {
            String line = readString(item);
            if (line == null) {
                return null;
            }
            lines.add(line);
        }
        return List.copyOf(lines);
    }

    @Nullable
    private static String readString(@Nullable JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isString() ? primitive.getAsString() : null;
    }

    @Nullable
    private static String readNonEmptyString(@Nullable JsonElement element) {
        String raw = readString(element);
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Nullable
    private static Double readFiniteDouble(@Nullable JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isNumber()) {
            return null;
        }
        try {
            double val = primitive.getAsDouble();
            return Double.isFinite(val) ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    private static Integer readInteger(@Nullable JsonElement element, int min) {
        Double val = readFiniteDouble(element);
        if (val == null || val != Math.floor(val) || val < min || val > Integer.MAX_VALUE) {
            return null;
        }
        return (int) val.doubleValue();
    }

    public static final class LoadedData {
        public static final LoadedData EMPTY = new LoadedData(List.of(), Set.of());

        private final List<PlushieLootRule> rules;
        private final Set<String> ownerNames;
        private final ConcurrentHashMap<ResourceLocation, List<PlushieLootRule>> rulesByLootTable = new ConcurrentHashMap<>();

        public LoadedData(List<PlushieLootRule> rules, Set<String> ownerNames) {
            this.rules = rules;
            this.ownerNames = ownerNames;
        }

        public List<PlushieLootRule> rules() {
            return rules;
        }

        public Set<String> ownerNames() {
            return ownerNames;
        }

        public List<PlushieLootRule> matchingRules(ResourceLocation lootTableId) {
            return rulesByLootTable.computeIfAbsent(lootTableId, this::computeMatchingRules);
        }

        private List<PlushieLootRule> computeMatchingRules(ResourceLocation lootTableId) {
            List<PlushieLootRule> matches = null;
            for (PlushieLootRule rule : rules) {
                if (rule.matches(lootTableId)) {
                    if (matches == null) {
                        matches = new ArrayList<>();
                    }
                    matches.add(rule);
                }
            }
            return matches == null ? List.of() : List.copyOf(matches);
        }
    }
}
