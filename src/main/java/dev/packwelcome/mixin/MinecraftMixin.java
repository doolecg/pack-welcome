package dev.packwelcome.mixin;

import dev.packwelcome.PackWelcome;
import dev.packwelcome.PackWelcomeConfig;
import dev.packwelcome.WelcomeScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void packwelcome$openInWorld(CallbackInfo ci) {
        Minecraft self = (Minecraft) (Object) this;
        if (self.level == null || self.player == null || self.gui.screen() != null || self.gui.overlay() != null) {
            return;
        }
        PackWelcome welcome = PackWelcome.get();
        if (welcome.due(PackWelcomeConfig.ShowOn.WORLD)) {
            welcome.opened();
            self.gui.setScreen(new WelcomeScreen(null, welcome.config()));
        }
    }
}
