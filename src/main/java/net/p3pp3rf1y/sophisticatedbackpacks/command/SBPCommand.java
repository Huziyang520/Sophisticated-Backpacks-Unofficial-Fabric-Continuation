package net.p3pp3rf1y.sophisticatedbackpacks.command;

import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.core.Registry;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.p3pp3rf1y.sophisticatedbackpacks.SophisticatedBackpacks;

public class SBPCommand {
	private static final int OP_LEVEL = 2;

	private SBPCommand() {}

	public static void init() {
		// 26.4 serialises argument types through the command argument type registry.
		Registry.register(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, SophisticatedBackpacks.getRL("backpack_uuid"), BackpackUUIDArgumentType.TYPE);
		Registry.register(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, SophisticatedBackpacks.getRL("player_name"), BackpackPlayerArgumentType.TYPE);

		CommandRegistrationCallback.EVENT.register(SBPCommand::registerCommands);
	}

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext, Commands.CommandSelection selection) {
		LiteralCommandNode<CommandSourceStack> mainNode = dispatcher.register(
				Commands.literal("sbp")
						.requires(cs -> cs.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
						.then(ListCommand.register())
						.then(GiveCommand.register())
						.then(RemoveNonPlayerCommand.register())
		);
		dispatcher.register(Commands.literal("sophisticatedbackpacks").requires(cs -> cs.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)).redirect(mainNode));
	}
}
