package org.confluence.music.common.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.confluence.lib.util.LibUtils;
import org.confluence.music.ConfluenceMusic;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// 唱片曲目的唯一数据源：曲目 id、展示名、时长和唱片音效 `record_<id>` 都在这里声明。
///
/// 之前这些数据分散在 `CMRecords#ALL`、`MusicTitles` 和 `CMSoundEvents#RECORD_EVENTS`：
/// 新增一首唱片曲目要同时改三处。现在唱片物品、`jukebox_song` 数据、语言文件和物品模型
/// 都从 [#ALL] 派生，唱片音效也由这里统一注册。
public final class CMTracks {
    /// 唱片用的单声道音效 `record_<id>`。声音文件仍由客户端按需生成；注册表单里先指向
    /// `sounds.json` 中的原立体声版本作为兜底。
    public static final DeferredRegister<SoundEvent> RECORD_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, ConfluenceMusic.MODID);

    public static final List<Track> ALL = List.of(
            track("alt_overworld_night", "Awakening Moonlight (月照无眠) - SquidSine", 188.250F),
            track("alt_overworld_night_2", "Hazy Hymn (宵寤芒芒) - SquidSine", 148.088F),
            track("alt_underground", "A Rock March (岩层远征) - SquidSine", 232.045F),
            track("blizzard", "Frozen Land (永冻之域) - SquidSine", 138.031F),
            track("boss_1", "Old disasters in new world (异界旧屿) - SquidSine", 149.366F),
            track("brain_of_cthulhu_phase_1", "The Brain Behind the Curtain (幕后首脑) - SquidSine, Als2336", 90.667F),
            track("brain_of_cthulhu_phase_2", "Destored Center (失真中枢) - SquidSine, Als2336", 73.035F),
            track("creative_mode", "Creare Facereve (开天辟地) - SquidSine", 456.428F),
            track("desert", "Smoggy Sand (大漠孤烟) - SquidSine", 150.667F),
            track("dungeon_floor_1", "Corrosive Souls, Creaking Skulls (魂怨颅鸣) - SquidSine", 137.326F),
            track("dungeon_floor_2", "Comprehensive Confluence (八方之汇) - SquidSine", 120.000F),
            track("eater_of_worlds", "Swallowing Down The World (吞世腐虬) - SquidSine", 96.000F),
            track("eerie", "Redmoon, Rumbling Star (月红星落) - SquidSine", 140.045F),
            track("jungle_day", "Sound Surround Silvae (林海音涧) - SquidSine", 121.625F),
            track("jungle_night", "Echos Through Deep Forest (密林诡言) - SquidSine", 119.500F),
            track("morning_rain", "Moisturize Mistily (润物无声) - SquidSine", 260.000F),
            track("mushrooms", "Glowing Drugs (荧光致幻剂) - SquidSine", 116.402F),
            track("ocean_day", "Sail's Greeting (帆叩汪洋) - SquidSine", 115.750F),
            track("overworld_day", "Return Journey (再临的旅途) - SquidSine", 231.497F),
            track("overworld_night", "Silent Night, Silent Knight (寂夜孤士) - SquidSine", 123.036F),
            track("sandstorm", "Blow a Billion (扬沙万里) - SquidSine", 134.400F),
            track("snow", "Tundra Tour (雪上空行) - SquidSine", 330.982F),
            track("space_day", "Reaching Starryboard (手可摘星) - SquidSine", 128.054F),
            track("space_night", "Constellating Cradle (天穹摇篮) - SquidSine", 124.397F),
            track("the_corruption", "Celestial Plague (天行疫疠) - SquidSine", 114.911F),
            track("the_crimson", "Bloodstained Landscape (血染沃土) - SquidSine", 167.062F),
            track("the_end", "Ender Eremus (终眇归墟) - SquidSine", 247.224F),
            track("the_hallow_day", "Glint Shard (煜爚琉璃) - SquidSine", 299.040F),
            track("the_hallow_night", "Flawless Rainbow (虹绚无瑕) - SquidSine", 126.407F),
            track("town_night", "Warm Light at Night (晚间暖光) - SquidSine", 108.045F),
            track("underground", "Discover in Depth (探渊寻源) - SquidSine", 141.036F),
            track("underground_corruption", "Eroded Chasms (虫蚀腐渊) - SquidSine", 120.000F),
            track("underground_crimson", "Inner of Blood (血肉深处) - SquidSine", 164.625F),
            track("underworld", "Vital Meltflow (流熔含生) - SquidSine", 280.603F),
            track("underworld_structure", "Demoniac Core Of Hell (魔界狱髓) - SquidSine", 139.325F),
            track("wall_of_flesh", "Wall Of Flesh(肉山) - SquidSine, Im_Little_Kitty", 129.839F),
            track("windy_day", "Time to fly kites (风筝日) - SquidSine", 206.230F)
    );

    private static final Map<String, Track> BY_ID = index();

    private CMTracks() {}

    private static Track track(String id, String title, float lengthInSeconds) {
        DeferredHolder<SoundEvent, SoundEvent> recordSound = RECORD_EVENTS.register(
                "record_" + id,
                () -> SoundEvent.createVariableRangeEvent(ConfluenceMusic.asResource("record_" + id)));
        return new Track(id, title, lengthInSeconds, recordSound);
    }

    private static Map<String, Track> index() {
        Map<String, Track> index = new LinkedHashMap<>();
        for (Track track : ALL) {
            index.put(track.id(), track);
        }
        return Map.copyOf(index);
    }

    public static @Nullable Track get(@Nullable String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static @Nullable Track get(@Nullable ResourceLocation location) {
        return location == null ? null : BY_ID.get(location.getPath());
    }

    /// {@return 曲目展示名；没有登记时退回音效 path 的首字母大写形式}
    public static @Nullable String title(@Nullable ResourceLocation location) {
        if (location == null) return null;
        Track track = BY_ID.get(location.getPath());
        return track == null ? LibUtils.toTitleCase(location.getPath()) : track.title();
    }

    /// @param id                曲目名，同时也是物品 id、`jukebox_song` id 和原音乐音效 path
    /// @param title             展示用曲名
    /// @param lengthInSeconds   曲目实际时长（秒）
    /// @param recordSound       唱片播放时使用的 `record_<id>` 音效
    public record Track(String id, String title, float lengthInSeconds,
                        DeferredHolder<SoundEvent, SoundEvent> recordSound) {}
}
