package org.confluence.music.common.init;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.RecordItem;
import org.confluence.music.ConfluenceMusic;
import org.mesdag.portlib.registries.PortDeferredItem;
import org.mesdag.portlib.registries.PortItemRegistration;
import org.mesdag.portlib.registries.PortRegisterHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/// 音乐唱片物品。1.20.1 还没有数据驱动的 `jukebox_song`，所以每张唱片使用原版
/// [RecordItem]：声音事件、比较器输出和时长都直接从 [CMTracks] 换算。
/// 唱片通过数据生成加入 `minecraft:music_discs` 标签，供唱片机接受。
public final class CMItems {
    public static void init() {}

    public static final PortItemRegistration ITEMS = PortRegisterHandler.item(ConfluenceMusic.MODID);
    /// 曲目名 → 唱片物品，供语言数据生成和创造模式标签页使用。
    public static final Map<String, PortDeferredItem<RecordItem>> RECORDS = new LinkedHashMap<>();

    static {
        for (CMTracks.Track track : CMTracks.ALL) {
            int lengthInTicks = Math.round(track.lengthInSeconds() * 20.0F);
            PortDeferredItem<RecordItem> item = ITEMS.register(track.id(), () -> {
                Item.Properties properties = new Item.Properties()
                        .stacksTo(1)
                        .fireResistant()
                        .rarity(Rarity.RARE);
                return new RecordItem(1, track.recordSound(), properties, lengthInTicks);
            });
            RECORDS.put(track.id(), item);
        }
    }
}
