package net.p3pp3rf1y.sophisticatedbackpacks.command;

import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.core.Registry;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.Permissions;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.p3pp3rf1y.sophisticatedbackpacks.SophisticatedBackpacks;

public class SBPCommand {
	private static final int OP_LEVEL = 2;
	// 26.4 turns node requirements into data synced to clients, so only PermissionProviderCheck is accepted.
	private static final PermissionProviderCheck<CommandSourceStack> REQUIRE_GAMEMASTER =
			Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));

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
						.requires(REQUIRE_GAMEMASTER)
						.then(ListCommand.register())
						.then(GiveCommand.register())
						.then(RemoveNonPlayerCommand.register())
		);
		dispatcher.register(Commands.literal("sophisticatedbackpacks").requires(REQUIRE_GAMEMASTER).redirect(mainNode));
	}
}
