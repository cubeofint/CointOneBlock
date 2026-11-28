package com.crazer.cointoneblock.block;

import com.crazer.cointoneblock.ModContent;
import com.crazer.cointoneblock.compat.GasStorage;
import com.crazer.cointoneblock.core.ResourceReward;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

/** One world output. Its extraction capability is the same output-only boundary as saved gas storage. */
public final class GasCloudBlockEntity extends BlockEntity {
    private final GasStorage gases = GasStorage.create(this::setChanged);
    private boolean initialized;
    private int color = 0xFFA9BEE2;
    private String gasId = "";
    private int originalAmount;

    public GasCloudBlockEntity(BlockPos pos, BlockState state) { super(ModContent.GAS_CLOUD_ENTITY.get(), pos, state); }

    public void initialize(ResourceReward reward) {
        if (initialized || reward.kind() != ResourceReward.Kind.GAS || !gases.canInsert(reward)) throw new IllegalStateException("Invalid gas output");
        gases.insert(reward);
        gasId = reward.id();
        originalAmount = reward.amount();
        var description = gases.describe(new net.minecraft.resources.ResourceLocation(gasId));
        color = description.getInt("color") | 0xFF000000;
        initialized = true;
        changed();
    }

    public int color() { return color; }
    public CompoundTag contents() {
        var tanks = gases.snapshot();
        CompoundTag tag = tanks.isEmpty() ? new CompoundTag() : tanks.getCompound(0).copy();
        if (!tag.contains("id")) tag.putString("id", gasId);
        tag.putLong("capacity", originalAmount);
        tag.putInt("color", color);
        return tag;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GasCloudBlockEntity cloud) {
        if (cloud.initialized && cloud.gases.available() && cloud.gases.isEmpty()) level.removeBlock(pos, false);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        gases.save(tag);
        tag.putBoolean("Initialized", initialized);
        tag.putInt("Color", color);
        tag.putString("Gas", gasId);
        tag.putInt("OriginalAmount", originalAmount);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        gases.load(tag);
        initialized = tag.getBoolean("Initialized");
        color = tag.getInt("Color");
        gasId = tag.getString("Gas");
        originalAmount = tag.getInt("OriginalAmount");
    }
    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Nullable @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) load(packet.getTag());
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (!isRemoved()) {
            var gas = gases.capability(capability);
            if (gas.isPresent()) return gas;
        }
        return super.getCapability(capability, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); gases.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); gases.revive(); }
}
