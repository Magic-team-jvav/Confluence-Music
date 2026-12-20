package org.confluence.music.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.mesdag.portlib.client.gui.PortConfigurationScreen;
import org.mesdag.portlib.event.PortEventHandler;

public class ConfluenceMusicClient {
    public static void onInitialize(FMLJavaModLoadingContext context) {
        // 每次声音系统（重新）加载后，把按需生成的单声道音频直接注入声音注册表。
        PortEventHandler.addListener(MonoMusicInjector::onSoundEngineLoad);
        CMClientConfigs.register(context);
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new PortConfigurationScreen(context.getContainer(), parent)));
        PortEventHandler.addListener(MusicHandler::registerClientReloadListeners);
        PortEventHandler.addListener(MusicHandler::modConfig$Loading);
        PortEventHandler.addListener(MusicHandler::modConfig$Reloading);
    }
}
