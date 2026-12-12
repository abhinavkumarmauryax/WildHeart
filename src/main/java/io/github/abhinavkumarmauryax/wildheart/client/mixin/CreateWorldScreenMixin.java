package io.github.abhinavkumarmauryax.wildheart.client.mixin;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.abhinavkumarmauryax.wildheart.client.WildHeartCreateHook;

/** First Create press: inject the per-world generated datapack + reload, then proceed. */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {

    @Inject(method = "onCreate", at = @At("HEAD"), cancellable = true)
    private void wh$injectGeneratedPack(CallbackInfo ci) {
        if (WildHeartCreateHook.prepare((CreateWorldScreen) (Object) this)) {
            ci.cancel();
        }
    }
}
