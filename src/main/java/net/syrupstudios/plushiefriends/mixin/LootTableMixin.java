package net.syrupstudios.plushiefriends.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.syrupstudios.plushiefriends.data.PlushieDataManager;
import net.syrupstudios.plushiefriends.loot.PlushieLootTableId;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(LootTable.class)
public class LootTableMixin implements PlushieLootTableId {
    @Unique
    @Nullable
    private ResourceLocation plushieFriends$lootTableId;

    @Override
    @Nullable
    public ResourceLocation plushieFriends$getLootTableId() {
        return this.plushieFriends$lootTableId;
    }

    @Override
    public void plushieFriends$setLootTableId(@Nullable ResourceLocation id) {
        this.plushieFriends$lootTableId = id;
    }

    @Inject(
            method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/LootContext;popVisitedElement(Lnet/minecraft/world/level/storage/loot/LootContext$VisitedEntry;)V"
            )
    )
    private void injectPlushieLoot(LootContext context, Consumer<ItemStack> output, CallbackInfo ci) {
        if ((Object) this == LootTable.EMPTY) {
            return;
        }
        ResourceLocation tableId = this.plushieFriends$lootTableId;
        //? if neoforge {
        /*if (tableId == null) {
            tableId = ((LootTable) (Object) this).getLootTableId();
        }
        *///?}
        if (tableId != null) {
            PlushieDataManager.injectLoot(tableId, context, output);
        }
    }
}
