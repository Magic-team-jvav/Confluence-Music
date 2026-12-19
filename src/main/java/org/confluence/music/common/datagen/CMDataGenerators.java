package org.confluence.music.common.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.confluence.music.ConfluenceMusic;

import java.util.concurrent.CompletableFuture;

@Mod.EventBusSubscriber(modid = ConfluenceMusic.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CMDataGenerators {
    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper helper = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();

        boolean client = event.includeClient();
        generator.addProvider(client, new CMLanguageProvider(output, true));
        generator.addProvider(client, new CMLanguageProvider(output, false));
        generator.addProvider(client, new CMItemModelProvider(output, helper));
        generator.addProvider(client, new CMMusicSelectionProvider(output));

        boolean server = event.includeServer();
        generator.addProvider(server, new CMItemTagsProvider(output, lookup, helper));
    }
}
