package net.p3pp3rf1y.sophisticatedbackpacks.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackAccessLogger;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public class BackpackPlayerArgumentType implements SerializableArgument.ContextFree<String> {
	public static final BackpackPlayerArgumentType INSTANCE = new BackpackPlayerArgumentType();
	public static final SerializableArgument.Type<BackpackPlayerArgumentType> TYPE = SerializableArgument.singletonType(INSTANCE);

	@Override
	public String parse(StringReader reader) throws CommandSyntaxException {
		return reader.readString();
	}

	@Override
	public SerializableArgument.Type<? extends SerializableArgument.ContextFree<String>> type() {
		return TYPE;
	}

	@Override
	public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
		return suggest(BackpackAccessLogger.getPlayerNames(), builder);
	}

	@Override
	public Collection<String> getExamples() {
		return List.of("Player");
	}

	static CompletableFuture<Suggestions> suggest(Collection<String> values, SuggestionsBuilder builder) {
		String remaining = builder.getRemainingLowerCase();
		values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(remaining)).sorted().forEach(builder::suggest);
		return builder.buildFuture();
	}

	public static ArgumentType<String> playerName() {
		return INSTANCE.toBrigadier();
	}
}
