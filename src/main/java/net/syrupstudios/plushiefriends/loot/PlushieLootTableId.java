package net.syrupstudios.plushiefriends.loot;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Exposes the registry ID attached to a loaded loot table. */
public interface PlushieLootTableId {
    @Nullable
    ResourceLocation plushieFriends$getLootTableId();

    void plushieFriends$setLootTableId(@Nullable ResourceLocation id);
}
