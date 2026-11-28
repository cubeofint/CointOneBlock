package com.crazer.cointoneblock;

import com.crazer.cointoneblock.block.GeneratorBlock;
import com.crazer.cointoneblock.block.GeneratorBlockEntity;
import com.crazer.cointoneblock.block.GasCloudBlock;
import com.crazer.cointoneblock.block.GasCloudBlockEntity;
import com.crazer.cointoneblock.core.GeneratorKind;
import com.crazer.cointoneblock.menu.GeneratorMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModContent {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CointOneBlock.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CointOneBlock.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CointOneBlock.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, CointOneBlock.MOD_ID);

    public static final RegistryObject<GeneratorBlock> GENERATOR = BLOCKS.register("generator", () -> new GeneratorBlock(
            generatorProperties(), GeneratorKind.BLOCK));
    public static final RegistryObject<GeneratorBlock> FLUID_GENERATOR = BLOCKS.register("fluid_generator", () -> new GeneratorBlock(
            generatorProperties(), GeneratorKind.FLUID));
    public static final RegistryObject<GeneratorBlock> GAS_GENERATOR = BLOCKS.register("gas_generator", () -> new GeneratorBlock(
            generatorProperties(), GeneratorKind.GAS));
    public static final RegistryObject<Item> GENERATOR_ITEM = ITEMS.register("generator", () -> new BlockItem(
            GENERATOR.get(), new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> FLUID_GENERATOR_ITEM = ITEMS.register("fluid_generator", () -> new BlockItem(
            FLUID_GENERATOR.get(), new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> GAS_GENERATOR_ITEM = ITEMS.register("gas_generator", () -> new BlockItem(
            GAS_GENERATOR.get(), new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final RegistryObject<GasCloudBlock> GAS_CLOUD = BLOCKS.register("gas_cloud", () -> new GasCloudBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0).noCollission().noOcclusion().noLootTable().sound(SoundType.WOOL)));
    public static final RegistryObject<BlockEntityType<GeneratorBlockEntity>> GENERATOR_ENTITY = BLOCK_ENTITIES.register("generator",
            () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATOR.get(), FLUID_GENERATOR.get(), GAS_GENERATOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<GasCloudBlockEntity>> GAS_CLOUD_ENTITY = BLOCK_ENTITIES.register("gas_cloud",
            () -> BlockEntityType.Builder.of(GasCloudBlockEntity::new, GAS_CLOUD.get()).build(null));
    public static final RegistryObject<MenuType<GeneratorMenu>> GENERATOR_MENU = MENUS.register("generator",
            () -> IForgeMenuType.create(GeneratorMenu::new));

    private static BlockBehaviour.Properties generatorProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3_600_000.0F).sound(SoundType.METAL);
    }
    private ModContent() {}
}
