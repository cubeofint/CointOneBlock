package com.crazer.cointoneblock.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.crazer.cointoneblock.CointOneBlock;
import com.crazer.cointoneblock.compat.GasStorage;
import com.crazer.cointoneblock.core.GenerationPlan;
import com.crazer.cointoneblock.core.GeneratorKind;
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
    public record Stage(ResourceLocation id, Component title, long start, GeneratorKind kind,
                        WeightedTable<String> blocks, WeightedTable<ResourceReward> resources) {
        public GenerationPlan select(RandomSource random, boolean initial) {
            return kind == GeneratorKind.BLOCK
                    ? new GenerationPlan(blocks.roll(random::nextInt), ResourceReward.NONE)
                    : new GenerationPlan("minecraft:air", resources.roll(random::nextInt));
        }
    }

    private static volatile List<Stage> stages = List.of(new Stage(
            CointOneBlock.id("start"), Component.translatable("stage.cointoneblock.start"), 0, GeneratorKind.BLOCK,
            new WeightedTable<>(List.of(new WeightedTable.Entry<>("minecraft:dirt", 3),
                    new WeightedTable.Entry<>("minecraft:oak_log", 1))),
            new WeightedTable<>(List.of(new WeightedTable.Entry<>(ResourceReward.NONE, 1)))));

    public StageCatalog() { super(new com.google.gson.Gson(), "oneblock/stages"); }

    public static List<Stage> stages() { return stages; }
    public static List<Stage> stages(GeneratorKind kind) { return stages.stream().filter(stage -> stage.kind() == kind).toList(); }

    public static Stage current(long mined) {
        return current(mined, GeneratorKind.BLOCK);
    }

    public static Stage current(long mined, GeneratorKind kind) {
        List<Stage> current = stages;
        for (int i = current.size() - 1; i >= 0; i--) {
            Stage stage = current.get(i);
            if (stage.kind() == kind && mined >= stage.start()) return stage;
        }
        return null;
    }

    public static long nextStart(long mined) {
        return nextStart(mined, GeneratorKind.BLOCK);
    }

    public static long nextStart(long mined, GeneratorKind kind) {
        for (Stage stage : stages) if (stage.kind() == kind && stage.start() > mined) return stage.start();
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
            for (GeneratorKind kind : GeneratorKind.values()) {
                var matching = loaded.stream().filter(stage -> stage.kind() == kind).toList();
                if (matching.isEmpty() || matching.get(0).start() != 0) throw new IllegalArgumentException("First " + kind + " stage must start at zero");
                for (int i = 1; i < matching.size(); i++) {
                    if (matching.get(i).start() == matching.get(i - 1).start()) {
                        throw new IllegalArgumentException("Duplicate " + kind + " stage start: " + matching.get(i).start());
                    }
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
        GeneratorKind kind = json.has("generator") ? GeneratorKind.valueOf(json.get("generator").getAsString().toUpperCase(java.util.Locale.ROOT)) : GeneratorKind.BLOCK;
        List<WeightedTable.Entry<String>> blocks = new ArrayList<>();
        if (kind == GeneratorKind.BLOCK) for (JsonElement element : json.getAsJsonArray("blocks")) {
            JsonObject entry = element.getAsJsonObject();
            if (missingOptionalMod(entry)) continue;
            ResourceLocation blockId = new ResourceLocation(entry.get("id").getAsString());
            if (!ForgeRegistries.BLOCKS.containsKey(blockId) || !safeBlock(ForgeRegistries.BLOCKS.getValue(blockId))) {
                throw new IllegalArgumentException("Unsafe or unknown output block " + blockId + " in " + id);
            }
            blocks.add(new WeightedTable.Entry<>(blockId.toString(), weight(entry)));
        }
        else blocks.add(new WeightedTable.Entry<>("minecraft:air", 1));
        List<WeightedTable.Entry<ResourceReward>> resources = new ArrayList<>();
        if (kind != GeneratorKind.BLOCK && json.has("resources")) {
            for (JsonElement element : json.getAsJsonArray("resources")) {
                JsonObject entry = element.getAsJsonObject();
                if (missingOptionalMod(entry)) continue;
                String type = entry.get("type").getAsString();
                ResourceReward reward;
                if (type.equals("none")) {
                    throw new IllegalArgumentException("World resource generators require a resource on each cycle");
                } else {
                    ResourceLocation resourceId = new ResourceLocation(entry.get("id").getAsString());
                    int amount = entry.get("amount").getAsBigDecimal().intValueExact();
                    if (type.equals("fluid")) {
                        if (kind != GeneratorKind.FLUID || amount != 1000) throw new IllegalArgumentException("World fluids require a fluid generator and exactly 1000 mB");
                        if (!ForgeRegistries.FLUIDS.containsKey(resourceId)
                                || ForgeRegistries.FLUIDS.getValue(resourceId) == Fluids.EMPTY
                                || ForgeRegistries.FLUIDS.getValue(resourceId).defaultFluidState().createLegacyBlock().isAir()
                                || ForgeRegistries.FLUIDS.getValue(resourceId).defaultFluidState().createLegacyBlock().getFluidState().isEmpty()
                                || !ForgeRegistries.FLUIDS.getValue(resourceId).defaultFluidState().isSource()) {
                            throw new IllegalArgumentException("Fluid has no placeable source block: " + resourceId + " in " + id);
                        }
                        reward = new ResourceReward(ResourceReward.Kind.FLUID, resourceId.toString(), amount);
                    } else if (type.equals("gas")) {
                        if (kind != GeneratorKind.GAS) throw new IllegalArgumentException("Gas requires a gas generator");
                        if (!gases.known(resourceId)) throw new IllegalArgumentException("Unknown gas " + resourceId + " in " + id);
                        reward = new ResourceReward(ResourceReward.Kind.GAS, resourceId.toString(), amount);
                    } else throw new IllegalArgumentException("Unknown resource type " + type + " in " + id);
                }
                resources.add(new WeightedTable.Entry<>(reward, weight(entry)));
            }
        }
        if (resources.isEmpty()) resources.add(new WeightedTable.Entry<>(ResourceReward.NONE, 1));
        return new Stage(id, title, start, kind, new WeightedTable<>(blocks), new WeightedTable<>(resources));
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
