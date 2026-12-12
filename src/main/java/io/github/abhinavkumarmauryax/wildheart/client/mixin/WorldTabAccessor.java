package io.github.abhinavkumarmauryax.wildheart.client.mixin;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
public interface WorldTabAccessor {
    @Accessor("this$0")
    CreateWorldScreen wh$outer();
}
