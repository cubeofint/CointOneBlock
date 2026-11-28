package com.mawlee.cointoneblock.block;

import com.mawlee.cointoneblock.CointOneBlock;
import com.mawlee.cointoneblock.ModContent;
import com.mawlee.cointoneblock.compat.GasStorage;
import com.mawlee.cointoneblock.core.CycleLedger;
import com.mawlee.cointoneblock.core.GenerationPlan;
import com.mawlee.cointoneblock.core.ResourceReward;
import com.mawlee.cointoneblock.data.StageCatalog;
import com.mawlee.cointoneblock.menu.GeneratorMenu;
import com.mawlee.cointoneblock.storage.FluidBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class GeneratorBlockEntity extends BlockEntity implements MenuProvider {
    private CycleLedger ledger = new CycleLedger();
    private final FluidBuffer fluids = new FluidBuffer(this::setChanged);
    private final GasStorage gases = GasStorage.create(this::setChanged);
    private LazyOptional<IFluidHandler> fluidCapability = LazyOptional.of(() -> fluids);
    private boolean paused;
    private boolean invalidSavedData;
    private CompoundTag damagedProgress;
    private UUID owner;
    private String status = "starting";

    public GeneratorBlockEntity(BlockPos pos, BlockState state) { super(ModContent.GENERATOR_ENTITY.get(), pos, state); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GeneratorBlockEntity generator) { generator.tick(); }

    private void tick() {
        if (invalidSavedData) { status = "invalid_data"; return; }
        if (paused) { status = "paused"; return; }
        if (ledger.mined() == Long.MAX_VALUE && ledger.pending() == null) { status = "invalid_data"; return; }
        BlockPos output = worldPosition.above();
        if (!level.getBlockState(output).isAir()) {
            status = !ledger.initialized() || ledger.pending() != null ? "obstructed" : "ready";
            return;
        }
        boolean preparing = ledger.pending() == null;
        GenerationPlan plan = ledger.prepare(cycle -> StageCatalog.current(cycle).select(level.random, !ledger.initialized()));
        if (preparing) setChanged();
        ResourceLocation blockId = ResourceLocation.tryParse(plan.blockId());
        Block block = blockId == null ? null : ForgeRegistries.BLOCKS.getValue(blockId);
        if (blockId == null || !ForgeRegistries.BLOCKS.containsKey(blockId) || !StageCatalog.safeBlock(block)) {
            status = "invalid_output";
            return;
        }
        ResourceReward reward = plan.reward();
        FluidStack fluid = FluidStack.EMPTY;
        if (reward.kind() == ResourceReward.Kind.FLUID) {
            ResourceLocation id = ResourceLocation.tryParse(reward.id());
            if (id == null || !ForgeRegistries.FLUIDS.containsKey(id)) { status = "missing_resource"; return; }
            fluid = new FluidStack(ForgeRegistries.FLUIDS.getValue(id), reward.amount());
            if (!fluids.canInsert(fluid)) { status = "fluid_full"; return; }
        } else if (reward.kind() == ResourceReward.Kind.GAS) {
            if (!gases.available()) { status = "mekanism_missing"; return; }
            ResourceLocation id = ResourceLocation.tryParse(reward.id());
            if (id == null || !gases.known(id)) { status = "missing_resource"; return; }
            if (!gases.canInsert(reward)) { status = "gas_full"; return; }
        }
        // Place first. A failed placement must not credit the same pending reward repeatedly.
        if (!level.setBlock(output, block.defaultBlockState(), 3)) { status = "obstructed"; return; }
        if (reward.kind() == ResourceReward.Kind.FLUID) fluids.insert(fluid);
        else if (reward.kind() == ResourceReward.Kind.GAS) gases.insert(reward);
        ledger.commit();
        status = "ready";
        setChanged();
    }

    public FluidBuffer fluids() { return fluids; }
    public long mined() { return ledger.mined(); }
    public boolean paused() { return paused; }
    public void setOwner(UUID owner) { this.owner = owner; setChanged(); }
    public boolean canManage(Player player) { return owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2); }
    public void togglePause() { paused = !paused; setChanged(); }

    @Override public Component getDisplayName() { return Component.translatable("block.cointoneblock.generator"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new GeneratorMenu(id, inventory, this); }

    public CompoundTag snapshot(Player player) {
        CompoundTag tag = new CompoundTag();
        var stage = StageCatalog.current(ledger.mined());
        tag.putString("stage", Component.Serializer.toJson(stage.title()));
        tag.putLong("start", stage.start());
        tag.putLong("next", StageCatalog.nextStart(ledger.mined()));
        tag.putLong("mined", ledger.mined());
        tag.putString("status", status);
        tag.putBoolean("paused", paused);
        tag.putBoolean("manage", canManage(player));
        tag.putBoolean("mekanism", gases.available());
        tag.put("fluids", fluids.snapshot());
        tag.put("gases", gases.snapshot());
        var state = level.getBlockState(worldPosition.above());
        ResourceLocation outputId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        tag.putString("output", outputId == null ? "minecraft:air" : outputId.toString());
        if (ledger.pending() != null && ledger.pending().reward().kind() != ResourceReward.Kind.NONE) {
            tag.putString("pending_id", ledger.pending().reward().id());
            tag.putInt("pending_amount", ledger.pending().reward().amount());
        }
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Mined", damagedProgress == null ? ledger.mined() : damagedProgress.getLong("Mined"));
        tag.putBoolean("Initialized", damagedProgress == null ? ledger.initialized() : damagedProgress.getBoolean("Initialized"));
        tag.putBoolean("Paused", paused);
        if (owner != null) tag.putUUID("Owner", owner);
        if (damagedProgress != null && damagedProgress.contains("Pending")) tag.put("Pending", damagedProgress.get("Pending").copy());
        else if (ledger.pending() != null) {
            CompoundTag pending = new CompoundTag();
            GenerationPlan plan = ledger.pending();
            pending.putString("block", plan.blockId());
            pending.putString("kind", plan.reward().kind().name());
            pending.putString("id", plan.reward().id());
            pending.putInt("amount", plan.reward().amount());
            tag.put("Pending", pending);
        }
        fluids.save(tag);
        gases.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        paused = tag.getBoolean("Paused");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        damagedProgress = null;
        invalidSavedData = false;
        try {
            GenerationPlan pending = null;
            if (tag.contains("Pending")) {
                CompoundTag saved = tag.getCompound("Pending");
                pending = new GenerationPlan(saved.getString("block"), new ResourceReward(
                        ResourceReward.Kind.valueOf(saved.getString("kind")), saved.getString("id"), saved.getInt("amount")));
            }
            ledger = new CycleLedger(tag.getLong("Mined"), tag.getBoolean("Initialized"), pending);
        } catch (RuntimeException error) {
            invalidSavedData = true;
            damagedProgress = tag.copy();
            CointOneBlock.LOGGER.error("Invalid saved OneBlock state at {}; generation stopped", worldPosition, error);
        }
        fluids.load(tag);
        gases.load(tag);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (!isRemoved()) {
            if (capability == ForgeCapabilities.FLUID_HANDLER) return fluidCapability.cast();
            LazyOptional<T> gas = gases.capability(capability);
            if (gas.isPresent()) return gas;
        }
        return super.getCapability(capability, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); fluidCapability.invalidate(); gases.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); fluidCapability = LazyOptional.of(() -> fluids); gases.revive(); }
}
