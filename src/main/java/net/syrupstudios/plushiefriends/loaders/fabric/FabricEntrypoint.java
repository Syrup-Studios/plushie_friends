package net.syrupstudios.plushiefriends.loaders.fabric;

//? if fabric {
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.PackType;
import net.syrupstudios.plushiefriends.PlushieFriends;
import net.syrupstudios.plushiefriends.data.PlushieDataManager;
import net.syrupstudios.plushiefriends.client.PlushieFriendsClient;
import net.syrupstudios.plushiefriends.util.PlushieProfileManager;
import net.syrupstudios.syruplibrary.profile.SyrupProfiles;

/**
 * Fabric's entry point for both the common and client initialization phases.
 */
public final class FabricEntrypoint implements ModInitializer, ClientModInitializer {
    @Override
    public void onInitialize() {
        PlushieFriends.createContent();
        Registry.register(BuiltInRegistries.BLOCK, PlushieFriends.id("plushie"), PlushieFriends.PLUSHIE_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, PlushieFriends.id("plushie"), PlushieFriends.PLUSHIE_ITEM);
        Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                PlushieFriends.id("plushie_be"),
                PlushieFriends.PLUSHIE_BLOCK_ENTITY
        );

        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new PlushieDataManager());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            //? if >=26.2 {
            /*SyrupProfiles.setProfileResolver(server);*///?}
            PlushieDataManager.setServerRunning(true);
            PlushieDataManager.preloadProfiles();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PlushieDataManager.setServerRunning(false);
            //? if >=26.2 {
            /*SyrupProfiles.setProfileResolver(null);*///?}
            SyrupProfiles.clearCache();
            PlushieProfileManager.clearCache();
        });
        PlushieFriends.initialized("Fabric");
    }

    @Override
    public void onInitializeClient() {
        new PlushieFriendsClient().onInitializeClient();
    }
}
//?}
