package org.confluence.music.client;

import net.minecraft.resources.ResourceLocation;
import org.confluence.music.common.init.CMMusics.CachedLocationMusic;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/// 音乐种类 → 具体曲目的查询，以及同一音乐种类内的曲目轮换。
///
/// 数据来自数据包（`assets/<modid>/music_selection/*.json`），由 [MusicSelectionLoader] 载入：
/// 每种“音乐类型”（配置项 [CMClientConfigs#musicType]）各自维护一张
/// “音乐种类 → 曲目列表”的表。
///
/// 一个音乐种类有多首曲目时（例如夜晚是主题 + 两首备选、地下是主题 + 一首备选），
/// 按列表顺序依次轮换，而不是随机抽。列表的第一首（通常是主题曲）作为起点；
/// 只有真正开始播放某首曲子时才会把游标推进到下一首，所以临时切到别的处境再切回来
/// 不会凭空跳曲。
public final class MusicRepository {
    /// 每个音乐种类下一首该放的曲目下标。
    private static final Map<MusicSelection, Integer> NEXT_INDEX = new EnumMap<>(MusicSelection.class);

    private MusicRepository() {}

    /// {@return 这个音乐种类下一首该播放的曲目；列表为空或种类为 null 时返回 null}
    ///
    /// 只查看游标，不推进；真正的推进在 [MusicPlayer] 把曲目交出去时调用 [#advance]。
    /// 列表被数据包改短后游标会自动绕回，不会越界。
    public static @Nullable CachedLocationMusic peek(@Nullable MusicSelection selection) {
        if (selection == null) return null;
        @Nullable List<CachedLocationMusic> tracks = getTracks(CMClientConfigs.musicType, selection);
        if (tracks == null || tracks.isEmpty()) return null;
        int index = NEXT_INDEX.getOrDefault(selection, 0);
        return tracks.get(Math.floorMod(index, tracks.size()));
    }

    /// 某首曲目真正开始播放后，把该音乐种类的游标推进到下一首。
    ///
    /// 用曲目本身反查下标，而不是单纯把旧下标加一：这样资源重载换了曲目列表、
    /// 或配置切换了音乐类型时，游标也能落到合理的位置。
    public static void advance(@Nullable MusicSelection selection, @Nullable CachedLocationMusic played) {
        if (selection == null || played == null) return;
        @Nullable List<CachedLocationMusic> tracks = getTracks(CMClientConfigs.musicType, selection);
        if (tracks == null || tracks.isEmpty()) return;
        int index = tracks.indexOf(played);
        NEXT_INDEX.put(selection, index < 0 ? 0 : (index + 1) % tracks.size());
    }

    /// 离开世界时清空轮换进度，下次进入世界重新从每个列表的第一首开始。
    public static void resetRotation() {
        NEXT_INDEX.clear();
    }

    /// {@return 某种音乐类型下、某个音乐种类的全部曲目，缺配置时回退到 {@link MusicHandler#CONFLUENCE}，再缺则返回 null}
    public static @Nullable List<CachedLocationMusic> getTracks(ResourceLocation type, MusicSelection selection) {
        Map<ResourceLocation, Map<MusicSelection, List<CachedLocationMusic>>> all = MusicSelectionLoader.getInstance().getRegisteredMusicSelections();
        @Nullable List<CachedLocationMusic> tracks = lookup(all, type, selection);
        if (tracks == null && !MusicHandler.CONFLUENCE.equals(type)) {
            // 比如“原版来世”类型下没有配置城镇音乐，就退回用汇流来世的曲目
            tracks = lookup(all, MusicHandler.CONFLUENCE, selection);
        }
        return tracks;
    }

    private static @Nullable List<CachedLocationMusic> lookup(
            Map<ResourceLocation, Map<MusicSelection, List<CachedLocationMusic>>> all,
            ResourceLocation type,
            MusicSelection selection) {
        @Nullable Map<MusicSelection, List<CachedLocationMusic>> bySelection = all.get(type);
        return bySelection == null ? null : bySelection.get(selection);
    }
}
