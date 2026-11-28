package com.crazer.cointoneblock.menu;

import com.crazer.cointoneblock.ModContent;
import com.crazer.cointoneblock.block.GeneratorBlockEntity;
import com.crazer.cointoneblock.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class GeneratorMenu extends AbstractContainerMenu {
    public static final int WIDTH = 256;
    public static final int HEIGHT = 230;
    private final Player viewer;
    private final GeneratorBlockEntity generator;
    private final ContainerLevelAccess access;
    private CompoundTag snapshot = new CompoundTag();

    public GeneratorMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, inventory.player.level().getBlockEntity(data.readBlockPos()) instanceof GeneratorBlockEntity be ? be : null);
    }

    public GeneratorMenu(int id, Inventory inventory, GeneratorBlockEntity generator) {
        super(ModContent.GENERATOR_MENU.get(), id);
        viewer = inventory.player;
        this.generator = generator;
        access = generator == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(generator.getLevel(), generator.getBlockPos());
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + row * 9 + 9, 47 + column * 18, 147 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 47 + column * 18, 205));
    }

    public CompoundTag snapshot() { return snapshot; }
    public void acceptSnapshot(CompoundTag snapshot) { this.snapshot = snapshot; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && generator != null) {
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

    @Override public boolean stillValid(Player player) { return stillValid(access, player, ModContent.GENERATOR.get()); }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
