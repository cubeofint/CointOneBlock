package com.mawlee.cointoneblock.test;

import com.mawlee.cointoneblock.CointOneBlock;
import com.mawlee.cointoneblock.ModContent;
import com.mawlee.cointoneblock.block.GeneratorBlockEntity;
import com.mawlee.cointoneblock.compat.GasStorage;
import com.mawlee.cointoneblock.core.ResourceReward;
import com.mawlee.cointoneblock.data.StageCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CointOneBlock.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GeneratorGameTests {
    private static final BlockPos CORE = new BlockPos(1, 1, 1);

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void initialAndMinedBlocks(GameTestHelper helper) {
        helper.setBlock(CORE, ModContent.GENERATOR.get());
        helper.assertTrue(StageCatalog.stages().size() == 4, "Default stage catalogue did not load");
        helper.assertTrue(StageCatalog.current(64).start() == 64, "Stage boundary is incorrect");
        helper.runAtTickTime(3, () -> {
            GeneratorBlockEntity generator = generator(helper);
            helper.assertTrue(!helper.getBlockState(CORE.above()).isAir(), "Initial block was not generated");
            helper.assertTrue(generator.mined() == 0, "Initial block increased the mined counter");
            helper.setBlock(CORE.above(), Blocks.AIR);
        });
        helper.runAtTickTime(6, () -> {
            GeneratorBlockEntity generator = generator(helper);
            helper.assertTrue(generator.mined() == 1, "One mined block must start exactly one cycle");
            helper.assertTrue(!helper.getBlockState(CORE.above()).isAir(), "Next output is missing");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fullStorageKeepsReward(GameTestHelper helper) {
        helper.setBlock(CORE, ModContent.GENERATOR.get());
        GeneratorBlockEntity generator = generator(helper);
        CompoundTag saved = state(12, false);
        CompoundTag pending = new CompoundTag();
        pending.putString("block", "minecraft:stone");
        pending.putString("kind", "FLUID");
        pending.putString("id", "minecraft:water");
        pending.putInt("amount", 1000);
        saved.put("Pending", pending);
        saved.put("FluidTanks", water(32_000));
        generator.load(saved);
        helper.setBlock(CORE.above(), Blocks.AIR);
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(helper.getBlockState(CORE.above()).isAir(), "Full tank did not block generation");
            helper.assertTrue(generator.mined() == 12, "A blocked cycle advanced again");
            helper.assertTrue(generator.saveWithoutMetadata().getCompound("Pending").equals(pending), "Pending reward was rerolled");
            helper.assertTrue(generator.fluids().getFluidInTank(0).getAmount() == 32_000, "Full tank changed");
            generator.fluids().drain(1000, IFluidHandler.FluidAction.EXECUTE);
        });
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(helper.getBlockState(CORE.above()).is(Blocks.STONE), "Saved block was not generated");
            helper.assertTrue(generator.fluids().getFluidInTank(0).getAmount() == 32_000, "Saved reward was lost or duplicated");
            helper.assertTrue(!generator.saveWithoutMetadata().contains("Pending"), "Committed reward was not cleared");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void persistenceAndOutputOnlyStorage(GameTestHelper helper) {
        helper.setBlock(CORE, ModContent.GENERATOR.get());
        GeneratorBlockEntity generator = generator(helper);
        CompoundTag saved = state(417, true);
        saved.put("FluidTanks", water(1000));
        generator.load(saved);
        helper.setBlock(CORE.above(), Blocks.AIR);
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(generator.paused() && generator.mined() == 417, "Pause or progress was lost");
            helper.assertTrue(helper.getBlockState(CORE.above()).isAir(), "Paused generator generated a block");
            var offered = generator.fluids().getFluidInTank(0);
            offered.setAmount(25_000);
            helper.assertTrue(generator.fluids().getFluidInTank(0).getAmount() == 1000, "Capability exposed mutable storage");
            helper.assertTrue(generator.fluids().fill(offered, IFluidHandler.FluidAction.EXECUTE) == 0, "External filling was accepted");
            var restored = new GeneratorBlockEntity(generator.getBlockPos(), generator.getBlockState());
            restored.load(generator.saveWithoutMetadata());
            helper.assertTrue(restored.paused() && restored.mined() == 417, "Saved state did not round-trip");
            helper.assertTrue(restored.fluids().drain(1000, IFluidHandler.FluidAction.EXECUTE).getAmount() == 1000, "Restored fluid cannot be extracted");
            helper.assertTrue(generator.fluids().getFluidInTank(0).getAmount() == 1000, "Restored storage shared original contents");
            restored.invalidateCaps();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void optionalGasStorage(GameTestHelper helper) {
        GasStorage gases = GasStorage.create(() -> {});
        if (gases.available()) {
            ResourceReward hydrogen = new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 1000);
            helper.assertTrue(gases.canInsert(hydrogen), "Mekanism hydrogen is unavailable");
            gases.insert(hydrogen);
            CompoundTag saved = new CompoundTag();
            gases.save(saved);
            GasStorage restored = GasStorage.create(() -> {});
            restored.load(saved);
            helper.assertTrue(restored.snapshot().getCompound(0).getLong("amount") == 1000, "Saved gas was lost");
            helper.assertTrue(!restored.canInsert(new ResourceReward(ResourceReward.Kind.GAS, "mekanism:hydrogen", 32_000)), "Tank capacity was exceeded");
            MekanismExtractionTest.verify(helper, restored);
            restored.invalidate();
        } else {
            CompoundTag saved = new CompoundTag();
            ListTag opaque = new ListTag();
            CompoundTag value = new CompoundTag();
            value.putString("gasName", "mekanism:hydrogen");
            value.putLong("amount", 1000);
            opaque.add(value);
            saved.put("GasTanks", opaque);
            gases.load(saved);
            CompoundTag preserved = new CompoundTag();
            gases.save(preserved);
            helper.assertTrue(saved.equals(preserved), "Absent Mekanism erased saved gas data");
        }
        gases.invalidate();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void invalidSavedRewardIsPreserved(GameTestHelper helper) {
        helper.setBlock(CORE, ModContent.GENERATOR.get());
        var generator = generator(helper);
        CompoundTag saved = state(417, false);
        CompoundTag pending = new CompoundTag();
        pending.putString("block", "minecraft:stone");
        pending.putString("kind", "UNKNOWN_KIND_FOR_TEST");
        saved.put("Pending", pending);
        generator.load(saved);
        helper.setBlock(CORE.above(), Blocks.AIR);
        helper.runAtTickTime(3, () -> {
            CompoundTag preserved = generator.saveWithoutMetadata();
            helper.assertTrue(preserved.getLong("Mined") == 417, "Invalid data overwrote saved progress");
            helper.assertTrue(preserved.getCompound("Pending").equals(pending), "Invalid reward was erased");
            helper.assertTrue(helper.getBlockState(CORE.above()).isAir(), "Invalid reward was rerolled");
            helper.succeed();
        });
    }

    private static GeneratorBlockEntity generator(GameTestHelper helper) {
        return (GeneratorBlockEntity) helper.getBlockEntity(CORE);
    }

    private static CompoundTag state(long mined, boolean paused) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Mined", mined);
        tag.putBoolean("Initialized", true);
        tag.putBoolean("Paused", paused);
        return tag;
    }

    private static ListTag water(int amount) {
        CompoundTag tank = new CompoundTag();
        tank.putString("FluidName", "minecraft:water");
        tank.putInt("Amount", amount);
        ListTag list = new ListTag();
        list.add(tank);
        return list;
    }
}
