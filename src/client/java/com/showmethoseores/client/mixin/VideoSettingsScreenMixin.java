package com.showmethoseores.client.mixin;

import com.showmethoseores.client.ui.ShowMeThoseOresConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsScreenMixin {
    @Inject(method = "addOptions", at = @At("TAIL"))
    private void showmethoseores$addSettingsEntry(CallbackInfo ci) {
        OptionsList list = ((OptionsSubScreenAccessor) (Object) this).showmethoseores$getList();
        if (list == null) {
            return;
        }

        Button button = Button.builder(
                Component.translatable("showmethoseores.options.open"),
                ignored -> Minecraft.getInstance().gui.setScreen(
                        new ShowMeThoseOresConfigScreen((Screen) (Object) this))
        ).build();
        list.addBig(button);
    }
}
