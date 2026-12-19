package org.confluence.music.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.confluence.music.ConfluenceMusic;
import org.confluence.music.common.network.StructureFoundPacketS2C;
import org.jetbrains.annotations.Nullable;
import org.mesdag.portlib.event.client.PortSelectMusicEvent;

/// 音乐系统的客户端入口。
///
/// 这里只做接线：PortLib 每客户端刻在 `MusicManager.tick()` 里抛出一次 [PortSelectMusicEvent]，
/// 我们借它刷新 [MusicEnvironment] 并交给 [MusicPlayer] 推进播放状态。
///
///   - 看世界：[MusicEnvironment]
///   - 选音乐种类：[MusicResolver]
///   - 种类换曲目：[MusicRepository]
///   - 换曲过程：[MusicPlayer]
///
@Mod.EventBusSubscriber(modid = ConfluenceMusic.MODID, value = Dist.CLIENT)
public final class MusicHandler {
    public static final ResourceLocation CONFLUENCE = ConfluenceMusic.asResource("confluence");

    private static final MusicEnvironment ENVIRONMENT = new MusicEnvironment();
    private static final MusicPlayer PLAYER = new MusicPlayer();

    private MusicHandler() {}

    @SubscribeEvent
    public static void selectMusic(PortSelectMusicEvent event) {
        if (CMClientConfigs.playMusic) {
            Minecraft minecraft = Minecraft.getInstance();
            @Nullable LocalPlayer player = minecraft.player;
            if (player == null) {
                clear(minecraft);
                return;
            }
            ENVIRONMENT.update(player, minecraft);
            PLAYER.tick(ENVIRONMENT, event, minecraft);
        }
    }

    /// 地牢分层音乐的变更，由 {@link StructureFoundPacketS2C} 触发。
    public static void handleStructure(byte data) {
        ENVIRONMENT.setStructureFound(data);
    }

    /// 本刻末尾给刚换上的曲目补一次“压到 0”，免得它以满音量响出第一帧。
    ///
    /// 这个事件在 `Minecraft.tick()` 里排在 `MusicManager.tick()` 之后，
    /// 所以此刻原版已经为刚交出去的曲目建好了声道，见 [MusicPlayer#applyPendingFadeIn]。
    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            if (CMClientConfigs.playMusic) {
                PLAYER.applyPendingFadeIn(Minecraft.getInstance());
            }
        }
    }

    /// 某张唱片开始播放前触发它的单声道音频按需生成。
    @SubscribeEvent
    public static void playSound(PlaySoundEvent event) {
        if (CMClientConfigs.playMusic) {
            MonoMusicInjector.onPlaySound(event);
        }
    }

    /// 画“正在播放”提示条，见 [MusicToast]。
    ///
    /// 这个事件在主事件总线上，排在原版 HUD 之后，所以提示条压在 HUD 上面；
    /// 玩家按 F1 隐藏 HUD 时原版根本不会渲染 HUD，这里也就跟着不画。
    @SubscribeEvent
    public static void renderGui(RenderGuiEvent.Post event) {
        if (CMClientConfigs.playMusic) {
            MusicToast.render(event.getGuiGraphics());
        }
    }

    /// 离开世界时清空一切状态。
    public static void clear(Minecraft minecraft) {
        ENVIRONMENT.reset();
        PLAYER.reset(minecraft);
        MusicToast.clear();
    }

    public static void registerClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(MusicSelectionLoader.getInstance());
    }

    public static void modConfig$Loading(ModConfigEvent.Loading event) {
        if (event.getConfig().getType() == ModConfig.Type.CLIENT && ConfluenceMusic.MODID.equals(event.getConfig().getModId())) {
            CMClientConfigs.onLoad();
        }
    }

    public static void modConfig$Reloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getType() == ModConfig.Type.CLIENT && ConfluenceMusic.MODID.equals(event.getConfig().getModId())) {
            CMClientConfigs.onLoad();
        }
    }
}
