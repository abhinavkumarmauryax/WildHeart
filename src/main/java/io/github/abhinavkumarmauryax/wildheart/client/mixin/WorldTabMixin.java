package io.github.abhinavkumarmauryax.wildheart.client.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.abhinavkumarmauryax.wildheart.client.screen.WildHeartCustomizeScreen;

/**
 * Adds the WildHeart Customize button into the World tab's grid layout,
 * next to the world-type (preset) button row.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
public abstract class WorldTabMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void wh$addCustomizeButton(CallbackInfo ci) {
        GridLayout layout = ((GridLayoutTabAccessor) (Object) this).wh$layout();
        List<AbstractWidget> widgets = new ArrayList<>();
        layout.visitWidgets(widgets::add);
        int row = (widgets.size() + 1) / 2; // 2-column RowHelper; next free row, first column

        Button button = Button.builder(Component.translatable("gui.wildheart.customize"), b -> {
            CreateWorldScreen outer = ((WorldTabAccessor) (Object) this).wh$outer();
            long seed = 0L;
            try {
                seed = ((CreateWorldScreenAccessor) outer).wh$uiState().getSettings().options().seed();
            } catch (Exception ignored) {
                // seed is display-only in the screen; failures fall back to 0
            }
            Minecraft.getInstance().setScreenAndShow(WildHeartCustomizeScreen.create(outer, seed));
        }).build();

        layout.addChild(button, row, 0);
    }
}
