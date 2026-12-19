package org.confluence.music.common.datagen;

import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.confluence.music.ConfluenceMusic;
import org.confluence.music.common.init.CMTracks;

/// 给唱片生成物品模型。贴图直接按物品 id 查 `confluence_music:item/<id>`；
/// 没有对应贴图的曲目先不生成模型，等贴图补齐后重新跑数据生成即可。
public class CMItemModelProvider extends ItemModelProvider {
    public CMItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ConfluenceMusic.MODID, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        for (CMTracks.Track track : CMTracks.ALL) {
            ResourceLocation texture = ConfluenceMusic.asResource("item/" + track.id());
            if (existingFileHelper.exists(texture, PackType.CLIENT_RESOURCES, ".png", "textures")) {
                withExistingParent(track.id(), "item/generated").texture("layer0", texture);
            }
        }
    }
}
