package org.confluence.music.common.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.confluence.music.ConfluenceMusic;
import org.confluence.music.common.init.CMItems;
import org.mesdag.portlib.registries.PortDeferredItem;

import java.util.concurrent.CompletableFuture;

public final class CMItemTagsProvider extends ItemTagsProvider {
    public CMItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, CompletableFuture.completedFuture(TagsProvider.TagLookup.<Block>empty()), ConfluenceMusic.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        for (PortDeferredItem<RecordItem> record : CMItems.RECORDS.values()) {
            tag(ItemTags.MUSIC_DISCS).add(record.get());
            tag(ItemTags.CREEPER_DROP_MUSIC_DISCS).add(record.get());
        }
    }
}
