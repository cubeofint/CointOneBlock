package com.crazer.cointoneblock;

import com.crazer.cointoneblock.block.GeneratorBlockEntity;
import com.crazer.cointoneblock.data.StageCatalog;
import com.crazer.cointoneblock.core.GeneratorKind;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.items.ItemHandlerHelper;

public final class ModCommands {
    private static final SimpleCommandExceptionType NOT_GENERATOR = new SimpleCommandExceptionType(Component.translatable("commands.cointoneblock.no_generator"));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var give = Commands.literal("give").executes(context -> giveAll(context.getSource().getPlayerOrException()))
                .then(Commands.argument("players", EntityArgument.players()).executes(context -> {
                    var players = EntityArgument.getPlayers(context, "players");
                    for (var player : players) giveAll(player);
                    return players.size();
                }));
        for (GeneratorKind kind : GeneratorKind.values()) give.then(Commands.literal(kind.key())
                .executes(context -> give(context.getSource().getPlayerOrException(), kind))
                .then(Commands.argument("players", EntityArgument.players()).executes(context -> {
                    var players = EntityArgument.getPlayers(context, "players");
                    for (var player : players) give(player, kind);
                    return players.size();
                })));
        dispatcher.register(Commands.literal("cointoneblock").requires(source -> source.hasPermission(2))
                .then(give)
                .then(Commands.literal("info").executes(context -> {
                    var generator = target(context.getSource());
                    var stage = StageCatalog.current(generator.mined(), generator.kind());
                    context.getSource().sendSuccess(() -> Component.translatable("commands.cointoneblock.info", generator.mined(), stage == null ? Component.literal("—") : stage.title()), false);
                    return 1;
                }))
                .then(Commands.literal("stages").executes(context -> {
                    for (var stage : StageCatalog.stages()) context.getSource().sendSuccess(
                            () -> Component.literal(stage.kind().key() + " / " + stage.id() + " — " + stage.start() + " — ").append(stage.title()), false);
                    return StageCatalog.stages().size();
                })));
    }

    private static int giveAll(ServerPlayer player) {
        for (GeneratorKind kind : GeneratorKind.values()) give(player, kind);
        return 3;
    }
    private static int give(ServerPlayer player, GeneratorKind kind) {
        var item = switch (kind) {
            case BLOCK -> ModContent.GENERATOR_ITEM;
            case FLUID -> ModContent.FLUID_GENERATOR_ITEM;
            case GAS -> ModContent.GAS_GENERATOR_ITEM;
        };
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(item.get()));
        return 1;
    }

    private static GeneratorBlockEntity target(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (player.pick(6, 0, false) instanceof BlockHitResult hit) {
            if (player.level().getBlockEntity(hit.getBlockPos()) instanceof GeneratorBlockEntity generator) return generator;
            if (player.level().getBlockEntity(hit.getBlockPos().below()) instanceof GeneratorBlockEntity generator) return generator;
        }
        throw NOT_GENERATOR.create();
    }

    private ModCommands() {}
}
