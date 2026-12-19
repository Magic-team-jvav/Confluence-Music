package org.confluence.music.common.init;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.JukeboxSong;
import org.confluence.music.ConfluenceMusic;

/// 每张唱片的 `jukebox_song` 数据。声音事件使用单声道唱片音效 `record_<曲目>`，
/// 这样唱片第一次播放时会触发单声道生成，生成完成后由客户端替换当前播放中的立体声版本。
public final class CMJukeboxSongs {
    private CMJukeboxSongs() {}

    public static ResourceKey<JukeboxSong> key(String id) {
        return ResourceKey.create(Registries.JUKEBOX_SONG, ConfluenceMusic.asResource(id));
    }

    public static void bootstrap(BootstrapContext<JukeboxSong> context) {
        for (CMTracks.Track track : CMTracks.ALL) {
            Holder<SoundEvent> sound = track.recordSound();
            ResourceKey<JukeboxSong> key = key(track.id());
            context.register(key, new JukeboxSong(
                    sound,
                    Component.translatable(Util.makeDescriptionId("jukebox_song", key.location())),
                    track.lengthInSeconds(),
                    1));
        }
    }
}
