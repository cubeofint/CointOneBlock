package com.mawlee.cointoneblock.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.registries.ForgeRegistries;

/** Four extract-only tanks. Different resources never replace one another. */
public final class FluidBuffer implements IFluidHandler {
    public static final int TANKS = 4;
    public static final int CAPACITY = 32_000;
    private final FluidTank[] tanks = new FluidTank[TANKS];

    public FluidBuffer(Runnable changed) {
        for (int i = 0; i < TANKS; i++) {
            tanks[i] = new FluidTank(CAPACITY) {
                @Override protected void onContentsChanged() { changed.run(); }
            };
        }
    }

    private FluidTank destination(FluidStack stack) {
        for (FluidTank tank : tanks) {
            if (!tank.isEmpty() && tank.getFluid().isFluidEqual(stack)) return tank;
        }
        for (FluidTank tank : tanks) if (tank.isEmpty()) return tank;
        return null;
    }

    public boolean canInsert(FluidStack stack) {
        FluidTank tank = destination(stack);
        return !stack.isEmpty() && tank != null && tank.fill(stack, FluidAction.SIMULATE) == stack.getAmount();
    }

    public void insert(FluidStack stack) {
        FluidTank tank = destination(stack);
        if (tank == null || tank.fill(stack, FluidAction.SIMULATE) != stack.getAmount()) {
            throw new IllegalStateException("Fluid insertion was not reserved");
        }
        tank.fill(stack, FluidAction.EXECUTE);
    }

    @Override public int getTanks() { return TANKS; }
    @Override public FluidStack getFluidInTank(int tank) { return tanks[tank].getFluid().copy(); }
    @Override public int getTankCapacity(int tank) { return CAPACITY; }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
    @Override public int fill(FluidStack resource, FluidAction action) { return 0; }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        for (FluidTank tank : tanks) {
            if (tank.getFluid().isFluidEqual(resource)) return tank.drain(resource.getAmount(), action);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        for (FluidTank tank : tanks) if (!tank.isEmpty()) return tank.drain(maxDrain, action);
        return FluidStack.EMPTY;
    }

    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (FluidTank tank : tanks) list.add(tank.writeToNBT(new CompoundTag()));
        tag.put("FluidTanks", list);
    }

    public void load(CompoundTag tag) {
        ListTag list = tag.getList("FluidTanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < TANKS; i++) tanks[i].readFromNBT(i < list.size() ? list.getCompound(i) : new CompoundTag());
    }

    public ListTag snapshot() {
        ListTag list = new ListTag();
        for (FluidTank tank : tanks) {
            FluidStack fluid = tank.getFluid();
            CompoundTag view = new CompoundTag();
            view.putLong("amount", fluid.getAmount());
            view.putLong("capacity", CAPACITY);
            if (!fluid.isEmpty()) {
                ResourceLocation key = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
                view.putString("id", key == null ? "" : key.toString());
                view.putString("name", Component.Serializer.toJson(fluid.getDisplayName()));
                // Actual fluid tint is resolved by the client, never by a client-only class on the server.
                view.putInt("color", 0xFF3F76E4);
            }
            list.add(view);
        }
        return list;
    }
}
