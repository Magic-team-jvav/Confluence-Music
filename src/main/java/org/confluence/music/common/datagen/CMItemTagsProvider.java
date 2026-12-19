package org.confluence.music.common.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;
import org.confluence.lib.common.item.CustomRarityItem;
import org.confluence.music.ConfluenceMusic;
import org.confluence.music.common.init.CMItems;

import java.util.concurrent.CompletableFuture;

public final class CMItemTagsProvider extends ItemTagsProvider {
    public CMItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, CompletableFuture.completedFuture(TagLookup.empty()), ConfluenceMusic.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        for (DeferredItem<CustomRarityItem> record : CMItems.RECORDS.values()) {
            tag(ItemTags.CREEPER_DROP_MUSIC_DISCS).add(record.get());
        }
    }
}
