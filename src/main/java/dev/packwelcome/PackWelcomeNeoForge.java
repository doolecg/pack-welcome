package dev.packwelcome;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** NeoForge needs an entry point. It adds the editor to the mods list; the mixins do the rest. */
@Mod(value = PackWelcome.MOD_ID, dist = Dist.CLIENT)
public final class PackWelcomeNeoForge {
    public PackWelcomeNeoForge(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new WelcomeEditorScreen(parent));
    }
}
