package com.espi21.memento;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

public final class MementoCommand {

    private MementoCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("memento")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("treasure").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ItemStack held = player.getMainHandItem();
                    if (!held.is(ItemTags.SHOVELS) && !held.is(ItemTags.PICKAXES)) {
                        context.getSource().sendFailure(
                                Component.translatable("commands.memento.treasure.nothing"));
                        return 0;
                    }
                    TrailLogic.seedTreasure(player.level(), player.position(), held);
                    context.getSource().sendSuccess(
                            () -> Component.translatable("commands.memento.treasure.success"), false);
                    return 1;
                })));
    }
}
