package org.confluence.music.common.datagen;

import net.minecraft.Util;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.LanguageProvider;
import org.confluence.music.ConfluenceMusic;
import org.confluence.music.common.init.CMTracks;

public class CMLanguageProvider extends LanguageProvider {
    private final boolean isEn;

    public CMLanguageProvider(PackOutput output, boolean isEn) {
        super(output, ConfluenceMusic.MODID, isEn ? "en_us" : "zh_cn");
        this.isEn = isEn;
    }

    @Override
    protected void addTranslations() {
        add("confluence_music.configuration.title", "Confluence: Otherworld Music Configs", "汇流来世音乐配置");
        add("confluence_music.configuration.checkInterval", "check Interval", "检查间隔");
        add("confluence_music.configuration.checkInterval.tooltip", "The interval for checking which dungeon floor the player is on", "检查玩家所在地牢分层的间隔");
        add("confluence_music.configuration.musicType", "Music Type", "音乐类型");
        add("confluence_music.configuration.musicType.tooltip", "Used to determine the playlist", "用于决定歌单");
        add("confluence_music.configuration.lastSongFadeOutTime", "Last Song Fade-Out Time", "上一首淡出时间");
        add("confluence_music.configuration.lastSongFadeOutTime.tooltip", "Set it to 20, which means 1 second; set it to 0, which means stop immediately.", "设为20即1秒，设为0即立刻停止");
        add("confluence_music.configuration.nextSongDelay", "Next Song Delay", "下一首歌的间隔");
        add("confluence_music.configuration.nextSongDelay.tooltip", "Ticks to wait after a song ends before the next one starts.", "一首放完之后等待多少刻才开始下一首");
        add("confluence_music.configuration.keepCreativeModeMusic", "Keep Creative Mode Music", "保持创造模式音乐");
        add("confluence_music.configuration.keepCreativeModeMusic.tooltip", "When this option is enabled and the player is in Creative mode, only Creative mode music will play; otherwise, ambient music will play.", "打开此选项，且玩家处于创造模式时，将只会播放创造模式音乐；否则将播放环境音乐");
        add("confluence_music.configuration.denyVanillaMusic", "Deny Vanilla Music", "禁止原版音乐");
        add("confluence_music.configuration.denyVanillaMusic.tooltip", "When this option is enabled, the vanilla music will no longer be played.", "启用该选项时将不再播放原版音乐");
        add("confluence_music.configuration.displayMusicTitles", "Display Music Titles", "显示音乐标题");
        add("confluence_music.configuration.displayMusicTitles.tooltip", "Display the music titles about playing music in left top of screen.", "在屏幕左上角显示当前播放的音乐名");
        add("confluence_music.configuration.playMusic", "Play Music", "音乐总开关");
        add("confluence_music.configuration.playMusic.tooltip", "Play music when turn on.", "打开时播放音乐");

        for (CMTracks.Track track : CMTracks.ALL) {
            String title = track.title();
            add("item." + ConfluenceMusic.MODID + "." + track.id(), "Music Disc", "音乐唱片");
            add(Util.makeDescriptionId("jukebox_song", ConfluenceMusic.asResource(track.id())), title, title);
        }
    }

    public void add(String key, String en, String zh) {
        super.add(key, isEn ? en : zh);
    }

    public void add(Item key, String en, String zh) {
        super.add(key, isEn ? en : zh);
    }

    public void add(Block key, String en, String zh) {
        super.add(key, isEn ? en : zh);
    }
}
