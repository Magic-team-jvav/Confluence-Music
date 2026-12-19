package org.confluence.music.common.init;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.JukeboxSong;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.confluence.lib.common.component.ModRarity;
import org.confluence.lib.common.item.CustomRarityItem;
import org.confluence.music.ConfluenceMusic;

import java.util.LinkedHashMap;
import java.util.Map;

/// 音乐唱片物品。注册方式沿用旧唱片提交：每张唱片都带有 `jukeboxPlayable` 组件，
/// 指向同名的 [CMJukeboxSongs] 数据；物品 id 就是曲目名。
public final class CMItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ConfluenceMusic.MODID);
    /// 曲目名 → 唱片物品，供语言数据生成和创造模式标签页使用。
    public static final Map<String, DeferredItem<CustomRarityItem>> RECORDS = new LinkedHashMap<>();

    static {
        for (CMTracks.Track track : CMTracks.ALL) {
            ResourceKey<JukeboxSong> song = CMJukeboxSongs.key(track.id());
            DeferredItem<CustomRarityItem> item = ITEMS.register(track.id(), () -> new CustomRarityItem(
                    new Item.Properties()
                            .stacksTo(1)
                            .fireResistant()
                            .jukeboxPlayable(song),
                    ModRarity.RARE));
            RECORDS.put(track.id(), item);
        }
    }

    private CMItems() {}
}
