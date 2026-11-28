package com.crazer.cointoneblock.menu;

import com.crazer.cointoneblock.ModContent;
import com.crazer.cointoneblock.block.GeneratorBlockEntity;
import com.crazer.cointoneblock.network.ModNetwork;
import com.crazer.cointoneblock.data.StageCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class GeneratorMenu extends AbstractContainerMenu {
    // Native inventory space is one third of the 1146 x 660 design canvas.
    public static final int WIDTH = 382;
    public static final int HEIGHT = 220;
    private final Player viewer;
    private final GeneratorBlockEntity generator;
    private final ContainerLevelAccess access;
    private CompoundTag snapshot = new CompoundTag();
    private CompoundTag catalog = new CompoundTag();
    private List<StageCatalog.Stage> sentStages;
    private int catalogVersion;
    private boolean inventoryVisible = true;

    public GeneratorMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, inventory.player.level().getBlockEntity(data.readBlockPos()) instanceof GeneratorBlockEntity be ? be : null);
    }

    public GeneratorMenu(int id, Inventory inventory, GeneratorBlockEntity generator) {
        super(ModContent.GENERATOR_MENU.get(), id);
        viewer = inventory.player;
        this.generator = generator;
        access = generator == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(generator.getLevel(), generator.getBlockPos());
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) addSlot(playerSlot(inventory, column + row * 9 + 9, 30 + column * 18, 108 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(playerSlot(inventory, column, 30 + column * 18, 166));
    }

    private Slot playerSlot(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y) {
            @Override public boolean isActive() { return inventoryVisible; }
        };
    }

    public void setInventoryVisible(boolean visible) { inventoryVisible = visible; }

    public CompoundTag snapshot() { return snapshot; }
    public void acceptSnapshot(CompoundTag snapshot) { this.snapshot = snapshot; }
    public CompoundTag catalog() { return catalog; }
    public int catalogVersion() { return catalogVersion; }
    public void acceptCatalog(CompoundTag catalog) { this.catalog = catalog; catalogVersion++; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && generator != null) {
            if (sentStages != StageCatalog.stages()) {
                sentStages = StageCatalog.stages();
                catalog = generator.catalog();
                ModNetwork.sendCatalog(player, containerId, catalog);
            }
            CompoundTag next = generator.snapshot(player);
            if (!next.equals(snapshot)) {
                snapshot = next;
                ModNetwork.sendSnapshot(player, containerId, next);
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button == 0 && generator != null && generator.canManage(player) && stillValid(player)) {
            generator.togglePause();
            broadcastChanges();
            return true;
        }
        return false;
    }

    @Override public boolean stillValid(Player player) {
        return generator == null || stillValid(access, player, generator.getBlockState().getBlock());
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (!moveItemStackTo(stack, index < 27 ? 27 : 0, index < 27 ? 36 : 27, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
