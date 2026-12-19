package org.confluence.music.common.init;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.RecordItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.confluence.music.ConfluenceMusic;

import java.util.LinkedHashMap;
import java.util.Map;

/// 音乐唱片物品。1.20.1 还没有数据驱动的 `jukebox_song`，所以每张唱片使用原版
/// [RecordItem]：声音事件、比较器输出和时长都直接从 [CMTracks] 换算。
/// 唱片通过数据生成加入 `minecraft:music_discs` 标签，供唱片机接受。
public final class CMItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ConfluenceMusic.MODID);
    /// 曲目名 → 唱片物品，供语言数据生成和创造模式标签页使用。
    public static final Map<String, RegistryObject<RecordItem>> RECORDS = new LinkedHashMap<>();

    static {
        for (CMTracks.Track track : CMTracks.ALL) {
            int lengthInTicks = Math.round(track.lengthInSeconds() * 20.0F);
            RegistryObject<RecordItem> item = ITEMS.register(track.id(), () -> {
                Item.Properties properties = new Item.Properties()
                        .stacksTo(1)
                        .fireResistant()
                        .rarity(Rarity.RARE);
                return new RecordItem(1, track.recordSound(), properties, lengthInTicks);
            });
            RECORDS.put(track.id(), item);
        }
    }

    private CMItems() {}
}
