package io.github.abhinavkumarmauryax.wildheart.client.mixin;

import java.nio.file.Path;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.validation.DirectoryValidator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CreateWorldScreen.class)
public interface CreateWorldScreenAccessor {
    @Accessor("uiState")
    WorldCreationUiState wh$uiState();

    @Accessor("tempDataPackDir")
    Path wh$tempDataPackDir();

    @Accessor("tempDataPackRepository")
    PackRepository wh$tempDataPackRepository();

    @Accessor("tempDataPackRepository")
    void wh$setTempDataPackRepository(PackRepository repository);

    @Accessor("packValidator")
    DirectoryValidator wh$packValidator();

    @Invoker("getOrCreateTempDataPackDir")
    Path wh$getOrCreateTempDataPackDir();

    @Invoker("onCreate")
    void wh$onCreate();

    @Invoker("createDefaultLoadConfig")
    static WorldLoader.InitConfig wh$createDefaultLoadConfig(PackRepository repository, WorldDataConfiguration config) {
        throw new AssertionError();
    }
}
