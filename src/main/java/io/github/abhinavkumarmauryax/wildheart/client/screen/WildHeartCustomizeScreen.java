package io.github.abhinavkumarmauryax.wildheart.client.screen;

import java.util.List;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DropdownStringControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.LongFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;

import io.github.abhinavkumarmauryax.wildheart.client.profile.ClientProfile;

/**
 * WildHeart customization screen (YACL), opened from the button next to the
 * world-type button on the Create World screen. B2 scope: Basic + Geology
 * categories; remaining categories arrive with their systems.
 */
public class WildHeartCustomizeScreen {

    public static Screen create(Screen parent, long seed) {
        ClientProfile profile = ClientProfile.load();

        OptionGroup basic = OptionGroup.createBuilder()
                .name(Component.translatable("gui.wildheart.category.basic"))
                .description(OptionDescription.of(Component.translatable("gui.wildheart.basic.desc",
                        Long.toUnsignedString(seed))))
                .option(Option.<String>createBuilder()
                        .name(Component.translatable("gui.wildheart.preset"))
                        .binding(profile.preset, () -> profile.preset, v -> profile.applyPreset(v))
                        .controller(opt -> DropdownStringControllerBuilder.create(opt)
                                .values(List.of("earthlike", "tropical", "arid", "cold", "tectonic", "extreme", "performance", "vanilla")))
                        .build())
                .option(Option.<Boolean>createBuilder()
                        .name(Component.translatable("gui.wildheart.finiteWorld"))
                        .description(OptionDescription.of(Component.translatable("gui.wildheart.finiteWorld.desc")))
                        .binding(true, () -> profile.finiteWorld, v -> profile.finiteWorld = v)
                        .controller(TickBoxControllerBuilder::create)
                        .build())
                .option(Option.<Integer>createBuilder()
                        .name(Component.translatable("gui.wildheart.worldBorderSize"))
                        .description(OptionDescription.of(Component.translatable("gui.wildheart.worldBorderSize.desc")))
                        .binding(8000, () -> profile.worldBorderSize, v -> profile.worldBorderSize = v)
                        .controller(opt -> IntegerFieldControllerBuilder.create(opt).min(4000).max(16000))
                        .build())
                .option(Option.<Integer>createBuilder()
                        .name(Component.translatable("gui.wildheart.lowestY"))
                        .description(OptionDescription.of(Component.translatable("gui.wildheart.yBounds.desc")))
                        .binding(-750, () -> profile.lowestY, v -> profile.lowestY = v)
                        .controller(opt -> IntegerFieldControllerBuilder.create(opt).min(-2000).max(0))
                        .build())
                .option(Option.<Integer>createBuilder()
                        .name(Component.translatable("gui.wildheart.highestY"))
                        .description(OptionDescription.of(Component.translatable("gui.wildheart.yBounds.desc")))
                        .binding(1500, () -> profile.highestY, v -> profile.highestY = v)
                        .controller(opt -> IntegerFieldControllerBuilder.create(opt).min(0).max(2000))
                        .build())
                .build();

        OptionGroup geology = OptionGroup.createBuilder()
                .name(Component.translatable("gui.wildheart.category.geology"))
                .option(Option.<Long>createBuilder()
                        .name(Component.translatable("gui.wildheart.geologicalYears"))
                        .description(OptionDescription.of(Component.translatable("gui.wildheart.geologicalYears.desc")))
                        .binding(1_000_000_000L, () -> profile.geologicalYears, v -> profile.geologicalYears = v)
                        .controller(opt -> LongFieldControllerBuilder.create(opt).min(0L).max(10_000_000_000L))
                        .build())
                .build();

        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("gui.wildheart.title"))
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("gui.wildheart.category.basic"))
                        .group(basic)
                        .build())
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("gui.wildheart.category.geology"))
                        .group(geology)
                        .build())
                .save(profile::save)
                .build()
                .generateScreen(parent);
    }
}
