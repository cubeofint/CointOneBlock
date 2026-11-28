package com.crazer.cointoneblock.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.crazer.cointoneblock.CointOneBlock;
import com.crazer.cointoneblock.compat.GasStorage;
import com.crazer.cointoneblock.core.GenerationPlan;
import com.crazer.cointoneblock.core.ResourceReward;
import com.crazer.cointoneblock.core.WeightedTable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class StageCatalog extends SimpleJsonResourceReloadListener {
    public record Stage(ResourceLocation id, Component title, long start,
                        WeightedTable<String> blocks, WeightedTable<ResourceReward> resources) {
        public GenerationPlan select(RandomSource random, boolean initial) {
            return new GenerationPlan(blocks.roll(random::nextInt),
                    initial ? ResourceReward.NONE : resources.roll(random::nextInt));
        }
    }

    private static volatile List<Stage> stages = List.of(new Stage(
            CointOneBlock.id("start"), Component.translatable("stage.cointoneblock.start"), 0,
            new WeightedTable<>(List.of(new WeightedTable.Entry<>("minecraft:dirt", 3),
                    new WeightedTable.Entry<>("minecraft:oak_log", 1))),
            new WeightedTable<>(List.of(new WeightedTable.Entry<>(ResourceReward.NONE, 1)))));

    public StageCatalog() { super(new com.google.gson.Gson(), "oneblock/stages"); }

    public static List<Stage> stages() { return stages; }

    public static Stage current(long mined) {
        List<Stage> current = stages;
        for (int i = current.size() - 1; i >= 0; i--) if (mined >= current.get(i).start()) return current.get(i);
        return current.get(0);
    }

    public static long nextStart(long mined) {
        for (Stage stage : stages) if (stage.start() > mined) return stage.start();
        return -1;
    }

    public static boolean safeBlock(Block block) {
        if (block == null || block == Blocks.AIR || block instanceof FallingBlock) return false;
        var state = block.defaultBlockState();
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0
                && Block.isShapeFullBlock(state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        GasStorage gases = GasStorage.create(() -> {});
        try {
            if (files.isEmpty()) throw new IllegalArgumentException("No OneBlock stages found");
            List<Stage> loaded = new ArrayList<>();
            for (var file : files.entrySet()) loaded.add(parse(file.getKey(), file.getValue().getAsJsonObject(), gases));
            loaded.sort(Comparator.comparingLong(Stage::start));
            if (loaded.get(0).start() != 0) throw new IllegalArgumentException("First stage must start at zero");
            for (int i = 1; i < loaded.size(); i++) {
                if (loaded.get(i).start() == loaded.get(i - 1).start()) {
                    throw new IllegalArgumentException("Duplicate stage start: " + loaded.get(i).start());
                }
            }
            stages = List.copyOf(loaded);
            CointOneBlock.LOGGER.info("Loaded {} CointOneBlock stages", loaded.size());
        } catch (RuntimeException error) {
            CointOneBlock.LOGGER.error("Invalid OneBlock stage data; keeping the previous catalogue", error);
        } finally {
            gases.invalidate();
        }
    }

    private static Stage parse(ResourceLocation id, JsonObject json, GasStorage gases) {
        long start = json.get("start").getAsBigDecimal().longValueExact();
        if (start < 0) throw new IllegalArgumentException("Negative stage start: " + id);
        Component title = Component.Serializer.fromJson(json.get("name"));
        if (title == null) throw new IllegalArgumentException("Missing stage name: " + id);
        List<WeightedTable.Entry<String>> blocks = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("blocks")) {
            JsonObject entry = element.getAsJsonObject();
            if (missingOptionalMod(entry)) continue;
            ResourceLocation blockId = new ResourceLocation(entry.get("id").getAsString());
            if (!ForgeRegistries.BLOCKS.containsKey(blockId) || !safeBlock(ForgeRegistries.BLOCKS.getValue(blockId))) {
                throw new IllegalArgumentException("Unsafe or unknown output block " + blockId + " in " + id);
            }
            blocks.add(new WeightedTable.Entry<>(blockId.toString(), weight(entry)));
        }
        List<WeightedTable.Entry<ResourceReward>> resources = new ArrayList<>();
        if (json.has("resources")) {
            for (JsonElement element : json.getAsJsonArray("resources")) {
                JsonObject entry = element.getAsJsonObject();
                if (missingOptionalMod(entry)) continue;
                String type = entry.get("type").getAsString();
                ResourceReward reward;
                if (type.equals("none")) {
                    reward = ResourceReward.NONE;
                } else {
                    ResourceLocation resourceId = new ResourceLocation(entry.get("id").getAsString());
                    int amount = entry.get("amount").getAsBigDecimal().intValueExact();
                    if (type.equals("fluid")) {
                        if (!ForgeRegistries.FLUIDS.containsKey(resourceId)
                                || ForgeRegistries.FLUIDS.getValue(resourceId) == Fluids.EMPTY) {
                            throw new IllegalArgumentException("Unknown fluid " + resourceId + " in " + id);
                        }
                        reward = new ResourceReward(ResourceReward.Kind.FLUID, resourceId.toString(), amount);
                    } else if (type.equals("gas")) {
                        if (!gases.known(resourceId)) throw new IllegalArgumentException("Unknown gas " + resourceId + " in " + id);
                        reward = new ResourceReward(ResourceReward.Kind.GAS, resourceId.toString(), amount);
                    } else throw new IllegalArgumentException("Unknown resource type " + type + " in " + id);
                }
                resources.add(new WeightedTable.Entry<>(reward, weight(entry)));
            }
        }
        if (resources.isEmpty()) resources.add(new WeightedTable.Entry<>(ResourceReward.NONE, 1));
        return new Stage(id, title, start, new WeightedTable<>(blocks), new WeightedTable<>(resources));
    }

    private static boolean missingOptionalMod(JsonObject entry) {
        return entry.has("requires") && !ModList.get().isLoaded(entry.get("requires").getAsString());
    }

    private static int weight(JsonObject entry) {
        int weight = entry.get("weight").getAsBigDecimal().intValueExact();
        if (weight < 1 || weight > 1_000_000) throw new IllegalArgumentException("Weight must be between 1 and 1000000");
        return weight;
    }
}
