package com.crazer.cointoneblock.compat;

import com.crazer.cointoneblock.core.ResourceReward;
import com.crazer.cointoneblock.storage.FluidBuffer;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.util.LazyOptional;

import java.util.Arrays;

/** Loaded exclusively when Mekanism 10.4 is installed. */
final class MekanismGasStorage implements GasStorage, IGasHandler {
    private static final Capability<IGasHandler> GAS_HANDLER = CapabilityManager.get(new CapabilityToken<>() {});
    private final GasStack[] tanks = new GasStack[FluidBuffer.TANKS];
    private final Runnable changed;
    private LazyOptional<IGasHandler> capability = LazyOptional.of(() -> this);

    MekanismGasStorage(Runnable changed) {
        this.changed = changed;
        Arrays.fill(tanks, GasStack.EMPTY);
    }

    @Override public boolean available() { return true; }
    @Override public boolean isEmpty() {
        for (GasStack tank : tanks) if (!tank.isEmpty()) return false;
        return true;
    }
    @Override public boolean known(ResourceLocation id) {
        return MekanismAPI.gasRegistry().containsKey(id) && !MekanismAPI.gasRegistry().getValue(id).isEmptyType();
    }

    @Override public CompoundTag describe(ResourceLocation id) {
        CompoundTag result = new CompoundTag();
        var gas = MekanismAPI.gasRegistry().getValue(id);
        if (gas != null && !gas.isEmptyType()) {
            result.putString("name", Component.Serializer.toJson(gas.getTextComponent()));
            result.putString("texture", gas.getIcon().toString());
            result.putInt("color", gas.getColorRepresentation());
        }
        return result;
    }

    private GasStack stack(ResourceReward reward) {
        var gas = MekanismAPI.gasRegistry().getValue(new ResourceLocation(reward.id()));
        return gas == null || gas.isEmptyType() ? GasStack.EMPTY : new GasStack(gas, reward.amount());
    }

    private int destination(GasStack stack) {
        for (int i = 0; i < tanks.length; i++) if (!tanks[i].isEmpty() && tanks[i].isTypeEqual(stack)) return i;
        for (int i = 0; i < tanks.length; i++) if (tanks[i].isEmpty()) return i;
        return -1;
    }

    @Override public boolean canInsert(ResourceReward reward) {
        GasStack stack = stack(reward);
        int index = destination(stack);
        return !stack.isEmpty() && index >= 0 && tanks[index].getAmount() + stack.getAmount() <= FluidBuffer.CAPACITY;
    }

    @Override public void insert(ResourceReward reward) {
        GasStack stack = stack(reward);
        int index = destination(stack);
        if (stack.isEmpty() || index < 0 || tanks[index].getAmount() + stack.getAmount() > FluidBuffer.CAPACITY) {
            throw new IllegalStateException("Gas insertion was not reserved");
        }
        tanks[index] = new GasStack(stack.getType(), tanks[index].getAmount() + stack.getAmount());
        changed.run();
    }

    @Override public int getTanks() { return tanks.length; }
    @Override public GasStack getChemicalInTank(int tank) { return tanks[tank].copy(); }
    @Override public long getTankCapacity(int tank) { return FluidBuffer.CAPACITY; }
    @Override public boolean isValid(int tank, GasStack stack) { return false; }
    @Override public GasStack insertChemical(int tank, GasStack stack, Action action) { return stack; }

    @Override
    public void setChemicalInTank(int tank, GasStack stack) {
        // This is an output capability: direct replacement may only remove stored gas.
        if (stack.isEmpty()) {
            if (!tanks[tank].isEmpty()) { tanks[tank] = GasStack.EMPTY; changed.run(); }
        } else if (tanks[tank].isTypeEqual(stack) && stack.getAmount() < tanks[tank].getAmount()) {
            tanks[tank] = stack.copy();
            changed.run();
        }
    }

    @Override
    public GasStack extractChemical(int tank, long amount, Action action) {
        if (amount <= 0 || tanks[tank].isEmpty()) return GasStack.EMPTY;
        long extracted = Math.min(amount, tanks[tank].getAmount());
        GasStack result = new GasStack(tanks[tank], extracted);
        if (action.execute()) {
            long remaining = tanks[tank].getAmount() - extracted;
            tanks[tank] = remaining == 0 ? GasStack.EMPTY : new GasStack(tanks[tank], remaining);
            changed.run();
        }
        return result;
    }

    @Override public void load(CompoundTag tag) {
        ListTag list = tag.getList("GasTanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < tanks.length; i++) tanks[i] = i < list.size() ? GasStack.readFromNBT(list.getCompound(i)) : GasStack.EMPTY;
    }

    @Override public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (GasStack tank : tanks) list.add(tank.write(new CompoundTag()));
        tag.put("GasTanks", list);
    }

    @Override public ListTag snapshot() {
        ListTag list = new ListTag();
        for (GasStack tank : tanks) {
            CompoundTag view = new CompoundTag();
            view.putLong("amount", tank.getAmount());
            view.putLong("capacity", FluidBuffer.CAPACITY);
            if (!tank.isEmpty()) {
                view.putString("id", tank.getTypeRegistryName().toString());
                view.putString("name", Component.Serializer.toJson(tank.getTextComponent()));
                view.putInt("color", tank.getChemicalColorRepresentation());
                view.putString("texture", tank.getType().getIcon().toString());
            }
            list.add(view);
        }
        return list;
    }

    @Override public <T> LazyOptional<T> capability(Capability<T> requested) { return requested == GAS_HANDLER ? capability.cast() : LazyOptional.empty(); }
    @Override public void invalidate() { capability.invalidate(); }
    @Override public void revive() { capability = LazyOptional.of(() -> this); }
}
