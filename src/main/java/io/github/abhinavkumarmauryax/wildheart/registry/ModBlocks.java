package io.github.abhinavkumarmauryax.wildheart.registry;

import java.util.function.Function;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import io.github.abhinavkumarmauryax.wildheart.WildHeart;

/**
 * Earth-material block families. First tier: limestone (sedimentary) and
 * marble (metamorphic). Assets (textures/models/lang/tags/loot/recipes) are
 * generated data files under src/main/resources (see gen script note in
 * docs/PLAN.md B1) — format-verified against vanilla 26.3 assets.
 */
public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(WildHeart.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(WildHeart.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WildHeart.MODID);

    public record RockFamily(
            DeferredBlock<Block> base,
            DeferredBlock<StairBlock> baseStairs,
            DeferredBlock<SlabBlock> baseSlab,
            DeferredBlock<Block> polished,
            DeferredBlock<StairBlock> polishedStairs,
            DeferredBlock<SlabBlock> polishedSlab,
            DeferredBlock<Block> chiseled,
            DeferredBlock<Block> bricks,
            DeferredBlock<StairBlock> brickStairs,
            DeferredBlock<SlabBlock> brickSlab) {
    }

    public static final RockFamily LIMESTONE = registerFamily("limestone", MapColor.STONE, 1.5F, 6.0F);
    public static final RockFamily MARBLE = registerFamily("marble", MapColor.QUARTZ, 2.0F, 6.0F);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB =
            CREATIVE_MODE_TABS.register("wildheart", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.wildheart"))
                    .withTabsBefore(CreativeModeTabs.BUILDING_BLOCKS)
                    .icon(() -> LIMESTONE.base.get().asItem().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        for (DeferredHolder<Item, ? extends Item> item : ITEMS.getEntries()) {
                            output.accept(item.get());
                        }
                    }).build());

    private static BlockBehaviour.Properties rockProps(MapColor color, float hardness, float resistance) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(hardness, resistance)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE);
    }

    private static <B extends Block> DeferredBlock<B> reg(String name,
                                                          Function<BlockBehaviour.Properties, ? extends B> func,
                                                          MapColor color, float hardness, float resistance) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, func, () -> rockProps(color, hardness, resistance));
        ITEMS.registerSimpleBlockItem(name, block);
        return block;
    }

    private static DeferredBlock<Block> cube(String name, MapColor c, float h, float r) {
        return reg(name, Block::new, c, h, r);
    }

    private static DeferredBlock<StairBlock> stairs(String name, DeferredBlock<Block> base,
                                                    MapColor c, float h, float r) {
        return reg(name, props -> new StairBlock(base.get().defaultBlockState(), props), c, h, r);
    }

    private static DeferredBlock<SlabBlock> slab(String name, MapColor c, float h, float r) {
        return reg(name, SlabBlock::new, c, h, r);
    }

    private static RockFamily registerFamily(String name, MapColor color, float hardness, float resistance) {
        DeferredBlock<Block> base = cube(name, color, hardness, resistance);
        DeferredBlock<StairBlock> baseStairs = stairs(name + "_stairs", base, color, hardness, resistance);
        DeferredBlock<SlabBlock> baseSlab = slab(name + "_slab", color, hardness, resistance);

        DeferredBlock<Block> polished = cube("polished_" + name, color, hardness, resistance);
        DeferredBlock<StairBlock> polishedStairs = stairs("polished_" + name + "_stairs", polished, color, hardness, resistance);
        DeferredBlock<SlabBlock> polishedSlab = slab("polished_" + name + "_slab", color, hardness, resistance);

        DeferredBlock<Block> chiseled = cube("chiseled_" + name, color, hardness, resistance);

        String brickName = name + "_bricks";
        DeferredBlock<Block> bricks = cube(brickName, color, hardness, resistance);
        DeferredBlock<StairBlock> brickStairs = stairs(brickName + "_stairs", bricks, color, hardness, resistance);
        DeferredBlock<SlabBlock> brickSlab = slab(brickName + "_slab", color, hardness, resistance);

        return new RockFamily(base, baseStairs, baseSlab, polished, polishedStairs, polishedSlab,
                chiseled, bricks, brickStairs, brickSlab);
    }
}
