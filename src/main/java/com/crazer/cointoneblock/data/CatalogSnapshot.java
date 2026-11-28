package com.crazer.cointoneblock.data;

import com.crazer.cointoneblock.compat.GasStorage;
import com.crazer.cointoneblock.core.GenerationOdds;
import com.crazer.cointoneblock.core.GeneratorKind;
import com.crazer.cointoneblock.core.ResourceReward;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Sent on menu opening and successful datapack reload, independently of live tank updates. */
public final class CatalogSnapshot {
    public static CompoundTag create(List<StageCatalog.Stage> stages, GasStorage gases) {
        CompoundTag result = new CompoundTag();
        ListTag stageViews = new ListTag();
        for (var stage : stages) {
            CompoundTag view = new CompoundTag();
            view.putString("id", stage.id().toString());
            view.putString("name", Component.Serializer.toJson(stage.title()));
            view.putLong("start", stage.start());
            view.putInt("block_total", stage.blocks().totalWeight());
            view.putInt("resource_total", stage.resources().totalWeight());
            ListTag blocks = new ListTag();
            if (stage.kind() == GeneratorKind.BLOCK) for (var entry : GenerationOdds.combine(stage.blocks().entries())) {
                CompoundTag block = new CompoundTag();
                block.putString("id", entry.value());
                block.putInt("weight", entry.weight());
                var registered = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(entry.value()));
                block.putString("name", Component.Serializer.toJson(registered.getName()));
                blocks.add(block);
            }
            ListTag resources = new ListTag();
            if (stage.kind() != GeneratorKind.BLOCK) for (var entry : GenerationOdds.combine(stage.resources().entries())) {
                ResourceReward reward = entry.value();
                CompoundTag resource = new CompoundTag();
                resource.putString("kind", reward.kind().name());
                resource.putString("id", reward.id());
                resource.putInt("amount", reward.amount());
                resource.putInt("weight", entry.weight());
                if (reward.kind() == ResourceReward.Kind.FLUID) {
                    var fluid = new FluidStack(ForgeRegistries.FLUIDS.getValue(new ResourceLocation(reward.id())), reward.amount());
                    resource.putString("name", Component.Serializer.toJson(fluid.getDisplayName()));
                } else if (reward.kind() == ResourceReward.Kind.GAS) {
                    resource.merge(gases.describe(new ResourceLocation(reward.id())));
                }
                resources.add(resource);
            }
            view.put("blocks", blocks);
            view.put("resources", resources);
            stageViews.add(view);
        }
        result.put("stages", stageViews);
        result.putBoolean("mekanism", gases.available());
        return result;
    }

    private CatalogSnapshot() {}
}
