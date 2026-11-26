package net.syrupstudios.plushiefriends.mixin;

//? if <1.21 {
/*import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.syrupstudios.plushiefriends.loot.PlushieLootTableId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(LootDataManager.class)
public class LootDataManagerMixin {
    @Shadow
    private Map<LootDataId<?>, ?> elements;

    @Inject(method = "apply(Ljava/util/Map;)V", at = @At("TAIL"))
    private void trackLoadedLootTables(Map<LootDataType<?>, Map<?, ?>> collected, CallbackInfo ci) {
        this.elements.forEach((dataId, value) -> {
            if (dataId.type() == LootDataType.TABLE && value instanceof LootTable table && table != LootTable.EMPTY) {
                ((PlushieLootTableId) table).plushieFriends$setLootTableId(dataId.location());
            }
        });
    }

    @Inject(
            method = "getElement(Lnet/minecraft/world/level/storage/loot/LootDataId;)Ljava/lang/Object;",
            at = @At("RETURN")
    )
    private <T> void trackLootTableOnLookup(LootDataId<T> id, CallbackInfoReturnable<T> cir) {
        if (id != null && id.type() == LootDataType.TABLE) {
            T value = cir.getReturnValue();
            if (value instanceof LootTable table && table != LootTable.EMPTY) {
                PlushieLootTableId tagged = (PlushieLootTableId) table;
                if (tagged.plushieFriends$getLootTableId() == null) {
                    tagged.plushieFriends$setLootTableId(id.location());
                }
            }
        }
    }
}
*///?}
