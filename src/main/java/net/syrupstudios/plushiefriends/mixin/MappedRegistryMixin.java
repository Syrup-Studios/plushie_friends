package net.syrupstudios.plushiefriends.mixin;

import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21 {
import net.minecraft.core.Holder;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootTable;
import net.syrupstudios.plushiefriends.loot.PlushieLootTableId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Map;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MappedRegistry.class)
public class MappedRegistryMixin<T> {
    private static ResourceLocation remapId(ResourceLocation id) {
        if (id != null && "plushie-friends".equals(id.getNamespace())) {
            return net.syrupstudios.plushiefriends.PlushieFriends.id(id.getPath());
        }
        return id;
    }

    //? if >=26 {
    /*@Unique
    private static ResourceLocation keyLocation(ResourceKey<?> key) {
        return key.identifier();
    }

    private static ResourceKey<?> remapKey(ResourceKey<?> key) {
        if (key != null && "plushie-friends".equals(key.identifier().getNamespace())) {
            return ResourceKey.create(ResourceKey.createRegistryKey(key.registry()),
                    net.syrupstudios.plushiefriends.PlushieFriends.id(key.identifier().getPath()));
        }
        return key;
    }

    @ModifyVariable(method = "getValue(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation remapGetValueId(ResourceLocation id) { return remapId(id); }

    @ModifyVariable(method = "getValue(Lnet/minecraft/resources/ResourceKey;)Ljava/lang/Object;", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<?> remapGetValueKey(ResourceKey<?> key) { return remapKey(key); }

    @ModifyVariable(method = "get(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation remapGetId(ResourceLocation id) { return remapId(id); }

    @ModifyVariable(method = "get(Lnet/minecraft/resources/ResourceKey;)Ljava/util/Optional;", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<?> remapGetKey(ResourceKey<?> key) { return remapKey(key); }

    *///?} else {
    //? if >=1.21 {
    @Unique
    private static ResourceLocation keyLocation(ResourceKey<?> key) {
        return key.location();
    }

    //?}
    private static ResourceKey<?> remapKey(ResourceKey<?> key) {
        if (key != null && "plushie-friends".equals(key.location().getNamespace())) {
            return ResourceKey.create(ResourceKey.createRegistryKey(key.registry()),
                    net.syrupstudios.plushiefriends.PlushieFriends.id(key.location().getPath()));
        }
        return key;
    }

    @ModifyVariable(method = "get(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation remapGetId(ResourceLocation id) { return remapId(id); }

    @ModifyVariable(method = "get(Lnet/minecraft/resources/ResourceKey;)Ljava/lang/Object;", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<?> remapGetKey(ResourceKey<?> key) { return remapKey(key); }

    @ModifyVariable(method = "getHolder(Lnet/minecraft/resources/ResourceKey;)Ljava/util/Optional;", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<?> remapGetHolderKey(ResourceKey<?> key) { return remapKey(key); }

    //?}

    //? if >=1.21 {
    @Shadow
    @Final
    private ResourceKey<? extends Registry<T>> key;

    @Shadow
    @Final
    private Map<ResourceKey<T>, Holder.Reference<T>> byKey;

    @Inject(method = "register(Lnet/minecraft/resources/ResourceKey;Ljava/lang/Object;Lnet/minecraft/core/RegistrationInfo;)Lnet/minecraft/core/Holder$Reference;", at = @At("HEAD"))
    private void trackLootTableOnRegister(ResourceKey<T> entryKey, T value, RegistrationInfo info, CallbackInfoReturnable<Holder.Reference<T>> cir) {
        if (value instanceof LootTable table && table != LootTable.EMPTY) {
            ((PlushieLootTableId) table).plushieFriends$setLootTableId(keyLocation(entryKey));
        }
    }

    @Inject(method = "freeze()Lnet/minecraft/core/Registry;", at = @At("HEAD"))
    private void trackLootTablesOnFreeze(CallbackInfoReturnable<Registry<T>> cir) {
        if (Registries.LOOT_TABLE.equals(this.key)) {
            this.byKey.forEach((entryKey, holder) -> {
                if (holder.isBound() && holder.value() instanceof LootTable table && table != LootTable.EMPTY) {
                    ((PlushieLootTableId) table).plushieFriends$setLootTableId(keyLocation(entryKey));
                }
            });
        }
    }

    //?}

    @ModifyVariable(method = "containsKey(Lnet/minecraft/resources/ResourceLocation;)Z", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation remapContainsKeyId(ResourceLocation id) { return remapId(id); }

    @ModifyVariable(method = "containsKey(Lnet/minecraft/resources/ResourceKey;)Z", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<?> remapContainsKeyKey(ResourceKey<?> key) { return remapKey(key); }
}
