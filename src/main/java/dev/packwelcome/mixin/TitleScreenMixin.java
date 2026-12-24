package dev.packwelcome.mixin;

import dev.packwelcome.PackWelcome;
import dev.packwelcome.PackWelcomeConfig;
import dev.packwelcome.WelcomeScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void packwelcome$open(CallbackInfo ci) {
        PackWelcome welcome = PackWelcome.get();
        if (welcome.due(PackWelcomeConfig.ShowOn.TITLE)) {
            welcome.opened();
            minecraft.gui.setScreen(new WelcomeScreen(this, welcome.config()));
        }
    }
}
