package com.crazer.cointoneblock.compat;

import com.crazer.cointoneblock.core.ResourceReward;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;

/** This boundary contains no Mekanism types and is safe on a Forge-only server. */
public interface GasStorage {
    static GasStorage create(Runnable changed) {
        return ModList.get().isLoaded("mekanism") ? new MekanismGasStorage(changed) : new Absent();
    }

    boolean available();
    boolean isEmpty();
    boolean known(ResourceLocation id);
    CompoundTag describe(ResourceLocation id);
    boolean canInsert(ResourceReward reward);
    void insert(ResourceReward reward);
    void load(CompoundTag tag);
    void save(CompoundTag tag);
    ListTag snapshot();
    <T> LazyOptional<T> capability(Capability<T> capability);
    void invalidate();
    void revive();

    final class Absent implements GasStorage {
        private ListTag preserved = new ListTag();
        @Override public boolean available() { return false; }
        @Override public boolean isEmpty() { return preserved.isEmpty(); }
        @Override public boolean known(ResourceLocation id) { return false; }
        @Override public CompoundTag describe(ResourceLocation id) { return new CompoundTag(); }
        @Override public boolean canInsert(ResourceReward reward) { return false; }
        @Override public void insert(ResourceReward reward) { throw new IllegalStateException("Mekanism is absent"); }
        @Override public void load(CompoundTag tag) { preserved = tag.getList("GasTanks", Tag.TAG_COMPOUND).copy(); }
        @Override public void save(CompoundTag tag) { tag.put("GasTanks", preserved.copy()); }
        @Override public ListTag snapshot() { return new ListTag(); }
        @Override public <T> LazyOptional<T> capability(Capability<T> capability) { return LazyOptional.empty(); }
        @Override public void invalidate() {}
        @Override public void revive() {}
    }
}
