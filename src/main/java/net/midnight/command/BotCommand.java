package net.midnight.command;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import carpet.helpers.EntityPlayerActionPack.Action;
import carpet.helpers.EntityPlayerActionPack.ActionType;
import carpet.patches.EntityPlayerMPFake;
import carpet.utils.CommandHelper;
import carpet.utils.Messenger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.midnight.BetterBotsSettings;
import net.midnight.bot.BotLocation;
import net.midnight.bot.BotManager;
import net.midnight.bot.BotNameGenerator;
import net.midnight.bot.BotMasks;
import net.midnight.bot.BotSkins;
import net.midnight.bot.BotSpawner;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.SharedSuggestionProvider.suggest;

public class BotCommand {
	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> command = literal("bot")
				.requires(source -> CommandHelper.canUseCommand(source, BetterBotsSettings.betterBots))
				.then(literal("join").executes(BotCommand::join))
				.then(literal("leave").executes(BotCommand::leave))
				.then(literal("name")
						.then(argument("name", StringArgumentType.word())
								.suggests((context, builder) -> {
									ServerPlayer player = context.getSource().getPlayer();
									String current = player == null ? null : BotManager.getAssignedName(player.getUUID());
									return suggest(current == null ? List.of() : List.of(current), builder);
								})
								.executes(BotCommand::rename)))
				.then(literal("spawn")
						.then(literal("set")
								.then(argument("name", StringArgumentType.greedyString())
										.executes(BotCommand::spawnSet)))
						.then(literal("remove")
								.then(argument("name", StringArgumentType.word())
										.suggests(BotCommand::suggestSpawns)
										.executes(BotCommand::spawnRemove)))
						.then(literal("at")
								.then(argument("name", StringArgumentType.word())
										.suggests(BotCommand::suggestSpawns)
										.executes(BotCommand::spawnAtLabel))))
				.then(literal("color")
						.then(argument("color", StringArgumentType.word())
								.suggests((context, builder) -> suggest(BotSkins.COLORS, builder))
								.executes(BotCommand::setColor)))
				.then(literal("mask")
						.then(argument("mask", StringArgumentType.word())
								.suggests((context, builder) -> suggest(BotMasks.NAMES, builder))
								.then(argument("name", StringArgumentType.word())
										.suggests(BotCommand::suggestSpawns)
										.executes(BotCommand::setMask))))
				.then(literal("stop").executes(run(EntityPlayerActionPack::stopAll, "Stopped bot actions")))
				.then(actionCommand("use", ActionType.USE))
				.then(actionCommand("attack", ActionType.ATTACK))
				.then(actionCommand("jump", ActionType.JUMP))
				.then(actionCommand("drop", ActionType.DROP_ITEM))
				.then(dropCommand("drop", false))
				.then(actionCommand("dropStack", ActionType.DROP_STACK))
				.then(dropCommand("dropStack", true))
				.then(actionCommand("swapHands", ActionType.SWAP_HANDS))
				.then(literal("hotbar")
						.then(argument("slot", IntegerArgumentType.integer(1, 9))
								.executes(c -> manipulate(c, ap -> ap.setSlot(IntegerArgumentType.getInteger(c, "slot")),
										"Bot selected hotbar slot " + IntegerArgumentType.getInteger(c, "slot")))))
				.then(literal("sneak").executes(run(ap -> ap.setSneaking(true), "Bot sneaking")))
				.then(literal("unsneak").executes(run(ap -> ap.setSneaking(false), "Bot stopped sneaking")))
				.then(literal("move").executes(run(EntityPlayerActionPack::stopMovement, "Bot stopped moving"))
						.then(literal("forward").executes(run(ap -> ap.setForward(1), "Bot moving forward")))
						.then(literal("backward").executes(run(ap -> ap.setForward(-1), "Bot moving backward")))
						.then(literal("left").executes(run(ap -> ap.setStrafing(1), "Bot moving left")))
						.then(literal("right").executes(run(ap -> ap.setStrafing(-1), "Bot moving right"))))
				.then(literal("look")
						.then(literal("north").executes(run(ap -> ap.look(Direction.NORTH), "Bot looking north")))
						.then(literal("south").executes(run(ap -> ap.look(Direction.SOUTH), "Bot looking south")))
						.then(literal("east").executes(run(ap -> ap.look(Direction.EAST), "Bot looking east")))
						.then(literal("west").executes(run(ap -> ap.look(Direction.WEST), "Bot looking west")))
						.then(literal("up").executes(run(ap -> ap.look(Direction.UP), "Bot looking up")))
						.then(literal("down").executes(run(ap -> ap.look(Direction.DOWN), "Bot looking down")))
						.then(literal("at").then(argument("position", Vec3Argument.vec3())
								.executes(c -> {
									Vec3 pos = Vec3Argument.getVec3(c, "position");
									return manipulate(c, ap -> ap.lookAt(pos), lookAtMessage(pos));
								})))
						.then(argument("direction", RotationArgument.rotation())
								.executes(c -> {
									Vec2 rotation = RotationArgument.getRotation(c, "direction").getRotation(c.getSource());
									return manipulate(c, ap -> ap.look(rotation), lookRotationMessage(rotation));
								})))
				.then(literal("turn")
						.then(literal("left").executes(run(ap -> ap.turn(-90, 0), "Bot turned left")))
						.then(literal("right").executes(run(ap -> ap.turn(90, 0), "Bot turned right")))
						.then(literal("back").executes(run(ap -> ap.turn(180, 0), "Bot turned around")))
						.then(argument("rotation", RotationArgument.rotation())
								.executes(c -> {
									Vec2 rotation = RotationArgument.getRotation(c, "rotation").getRotation(c.getSource());
									return manipulate(c, ap -> ap.turn(rotation), "Bot turned");
								})))
				.then(literal("mount").executes(run(ap -> ap.mount(true), "Bot mounting"))
						.then(literal("anything").executes(run(ap -> ap.mount(false), "Bot mounting anything"))))
				.then(literal("dismount").executes(run(EntityPlayerActionPack::dismount, "Bot dismounted")));
		dispatcher.register(command);
	}

	private static com.mojang.brigadier.Command<CommandSourceStack> run(Consumer<EntityPlayerActionPack> action, String message) {
		return context -> manipulate(context, action, message);
	}

	private static LiteralArgumentBuilder<CommandSourceStack> actionCommand(String name, ActionType type) {
		return literal(name)
				.executes(run(ap -> ap.start(type, Action.once()), onceMessage(name)))
				.then(literal("once").executes(run(ap -> ap.start(type, Action.once()), onceMessage(name))))
				.then(literal("continuous").executes(run(ap -> ap.start(type, Action.continuous()), continuousMessage(name))))
				.then(literal("interval")
						.then(argument("ticks", IntegerArgumentType.integer(1))
								.executes(c -> {
									int ticks = IntegerArgumentType.getInteger(c, "ticks");
									return manipulate(c, ap -> ap.start(type, Action.interval(ticks)), intervalMessage(name, ticks));
								})));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> dropCommand(String name, boolean dropAll) {
		String kind = dropAll ? "stack" : "item";
		return literal(name)
				.then(literal("all").executes(run(ap -> ap.drop(-2, dropAll), "Bot dropped all " + kind + "s")))
				.then(literal("mainhand").executes(run(ap -> ap.drop(-1, dropAll), "Bot dropped mainhand " + kind)))
				.then(literal("offhand").executes(run(ap -> ap.drop(40, dropAll), "Bot dropped offhand " + kind)))
				.then(argument("slot", IntegerArgumentType.integer(0, 40))
						.executes(c -> {
							int slot = IntegerArgumentType.getInteger(c, "slot");
							return manipulate(c, ap -> ap.drop(slot, dropAll), "Bot dropped " + kind + " in slot " + slot);
						}));
	}

	private static int manipulate(CommandContext<CommandSourceStack> context, Consumer<EntityPlayerActionPack> action, String message) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can control a bot");
			return 0;
		}
		if (BotManager.isBotSpawning(owner)) {
			Messenger.m(source, "r Your bot is still joining");
			return 0;
		}
		EntityPlayerMPFake bot = BotManager.getBot(owner);
		if (bot == null) {
			Messenger.m(source, "r You don't have a bot");
			return 0;
		}
		action.accept(((ServerPlayerInterface) bot).getActionPack());
		Messenger.m(source, "gi " + message);
		return 1;
	}

	private static String onceMessage(String name) {
		return switch (name) {
			case "use" -> "Bot used";
			case "attack" -> "Bot attacked";
			case "jump" -> "Bot jumped";
			case "drop" -> "Bot dropped item";
			case "dropStack" -> "Bot dropped stack";
			case "swapHands" -> "Bot swapped hands";
			default -> "Bot " + name;
		};
	}

	private static String continuousMessage(String name) {
		return switch (name) {
			case "use" -> "Bot using continuously";
			case "attack" -> "Bot attacking continuously";
			case "jump" -> "Bot jumping continuously";
			case "drop" -> "Bot dropping items continuously";
			case "dropStack" -> "Bot dropping stacks continuously";
			case "swapHands" -> "Bot swapping hands continuously";
			default -> "Bot " + name + " continuously";
		};
	}

	private static String intervalMessage(String name, int ticks) {
		String verb = switch (name) {
			case "use" -> "using";
			case "attack" -> "attacking";
			case "jump" -> "jumping";
			case "drop" -> "dropping items";
			case "dropStack" -> "dropping stacks";
			case "swapHands" -> "swapping hands";
			default -> name;
		};
		return "Bot " + verb + " every " + ticks + " ticks";
	}

	private static String lookAtMessage(Vec3 pos) {
		return "Bot looking at " + format(pos.x) + " " + format(pos.y) + " " + format(pos.z);
	}

	private static String lookRotationMessage(Vec2 rotation) {
		return "Bot looking " + format(rotation.y) + " " + format(rotation.x);
	}

	private static String format(double value) {
		return String.format(java.util.Locale.ROOT, "%.1f", value);
	}

	private static int join(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot join");
			return 0;
		}
		if (BotManager.hasActiveBot(owner)) {
			Messenger.m(source, "r You already have a bot");
			return 0;
		}

		String botName = BotManager.getAssignedName(owner.getUUID());
		if (botName == null) {
			botName = BotNameGenerator.allocate(
					owner.getGameProfile().name(),
					owner.getRandom(),
					name -> !cannotUseName(source, name, owner.getUUID(), false)
			);
			if (botName == null) {
				Messenger.m(source, "r Could not find a valid bot name");
				return 0;
			}
			BotManager.assignName(owner.getUUID(), botName);
		} else if (cannotUseName(source, botName, owner.getUUID(), true)) {
			return 0;
		}

		BotLocation last = BotManager.getLastLocation(owner.getUUID());
		if (last != null) {
			return spawnAt(source, owner, botName, last);
		}
		return spawnAt(source, owner, botName, source.getPosition(), source.getRotation(), source.getLevel().dimension(), owner);
	}

	private static int leave(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot leave");
			return 0;
		}

		EntityPlayerMPFake bot = BotManager.getBot(owner);
		if (bot == null) {
			if (BotManager.isBotSpawning(owner)) {
				Messenger.m(source, "r Your bot is still joining");
				return 0;
			}
			Messenger.m(source, "r You don't have a bot");
			return 0;
		}

		bot.kill(bot.level());
		return 1;
	}

	private static int rename(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot name");
			return 0;
		}

		String newName = StringArgumentType.getString(context, "name");
		String current = BotManager.getAssignedName(owner.getUUID());
		if (current != null && current.equalsIgnoreCase(newName)) {
			Messenger.m(source, "gi Bot name is already ", "w " + current);
			return 1;
		}
		if (BotManager.isBotSpawning(owner)) {
			Messenger.m(source, "r Your bot is still joining");
			return 0;
		}
		if (cannotUseName(source, newName, owner.getUUID(), true)) {
			return 0;
		}

		EntityPlayerMPFake bot = BotManager.getBot(owner);
		BotManager.assignName(owner.getUUID(), newName);
		if (bot == null) {
			Messenger.m(source, "gi Bot name set to ", "w " + newName);
			return 1;
		}

		Vec3 pos = bot.position();
		Vec2 facing = new Vec2(bot.getXRot(), bot.getYRot());
		ResourceKey<Level> dimension = bot.level().dimension();
		GameType mode = bot.gameMode.getGameModeForPlayer();
		boolean flying = bot.getAbilities().flying;
		if (mode == GameType.SPECTATOR) {
			flying = true;
		} else if (mode.isSurvival()) {
			flying = false;
		}
		bot.kill(bot.level());
		BotManager.queueSpawn(owner.getUUID(), newName, pos, facing.y, facing.x, dimension, mode, flying, source.getServer().getTickCount() + 2);
		Messenger.m(source, "gi Renamed bot to ", "w " + newName);
		return 1;
	}

	private static int spawnSet(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot spawn set");
			return 0;
		}
		String name = toValidPlayerName(StringArgumentType.getString(context, "name"), source.getServer());
		if (!isValidCarpetPlayerName(name, source.getServer())) {
			Messenger.m(source, "r Invalid player name");
			return 0;
		}
		BotManager.setSpawn(owner.getUUID(), name, BotLocation.from(owner));
		Messenger.m(source, "gi Saved spawn ", "w " + name);
		return 1;
	}

	private static int spawnRemove(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot spawn remove");
			return 0;
		}
		String name = StringArgumentType.getString(context, "name");
		if (!BotManager.removeSpawn(owner.getUUID(), name)) {
			Messenger.m(source, "r No spawn named ", "r " + name);
			return 0;
		}
		Messenger.m(source, "gi Removed spawn ", "w " + name);
		return 1;
	}

	private static int spawnAtLabel(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot spawn at");
			return 0;
		}
		if (BotManager.isBotSpawning(owner)) {
			Messenger.m(source, "r Your bot is still joining");
			return 0;
		}
		String name = StringArgumentType.getString(context, "name");
		BotManager.NamedSpawn spawn = BotManager.getSpawn(owner.getUUID(), name);
		if (spawn == null) {
			Messenger.m(source, "r No spawn named ", "r " + name);
			return 0;
		}
		if (cannotUseName(source, spawn.label(), owner.getUUID(), true)) {
			return 0;
		}

		BotManager.applySpawnMask(owner.getUUID(), spawn);
		BotManager.assignName(owner.getUUID(), spawn.label());
		EntityPlayerMPFake bot = BotManager.getBot(owner);
		if (bot != null) {
			GameType mode = spawn.location().modeOr(bot.gameMode.getGameModeForPlayer());
			boolean flying = spawn.location().flying();
			if (mode == GameType.SPECTATOR) {
				flying = true;
			} else if (mode.isSurvival()) {
				flying = false;
			}
			bot.kill(bot.level());
			BotManager.queueSpawn(
					owner.getUUID(),
					spawn.label(),
					spawn.location().pos(),
					spawn.location().yaw(),
					spawn.location().pitch(),
					spawn.location().dimensionKey(),
					mode,
					flying,
					source.getServer().getTickCount() + 2
			);
			Messenger.m(source, "gi Moving bot to ", "w " + spawn.label());
			return 1;
		}
		return spawnAt(source, owner, spawn.label(), spawn.location());
	}

	private static CompletableFuture<Suggestions> suggestSpawns(
			CommandContext<CommandSourceStack> context,
			SuggestionsBuilder builder
	) {
		ServerPlayer player = context.getSource().getPlayer();
		List<String> labels = player == null ? List.of() : BotManager.spawnLabels(player.getUUID());
		return suggest(labels, builder);
	}

	private static int spawnAt(CommandSourceStack source, ServerPlayer owner, String botName, BotLocation location) {
		GameType mode = location.modeOr(owner.gameMode.getGameModeForPlayer());
		boolean flying = location.flying();
		if (mode == GameType.SPECTATOR) {
			flying = true;
		} else if (mode.isSurvival()) {
			flying = false;
		}
		if (!Level.isInSpawnableBounds(BlockPos.containing(location.pos()))) {
			Messenger.m(source, "r Player " + botName + " cannot be placed outside of the world");
			return 0;
		}
		boolean success = BotSpawner.spawn(
				source.getServer(),
				owner.getUUID(),
				botName,
				location.pos(),
				location.yaw(),
				location.pitch(),
				location.dimensionKey(),
				mode,
				flying
		);
		if (!success) {
			Messenger.m(source, "r Failed to spawn bot ", "r " + botName);
			return 0;
		}
		BotManager.bindAndSyncSkin(source.getServer(), owner.getUUID(), botName, owner.getRandom());
		Messenger.m(source, "gi Spawned bot ", "w " + botName);
		return 1;
	}

	private static int spawnAt(CommandSourceStack source, ServerPlayer owner, String botName, Vec3 pos, Vec2 facing, ResourceKey<Level> dimType, ServerPlayer modeSource) {
		GameType mode = modeSource.gameMode.getGameModeForPlayer();
		boolean flying = modeSource.getAbilities().flying;
		if (mode == GameType.SPECTATOR) {
			flying = true;
		} else if (mode.isSurvival()) {
			flying = false;
		}

		if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) {
			Messenger.m(source, "r Player " + botName + " cannot be placed outside of the world");
			return 0;
		}

		boolean success = BotSpawner.spawn(source.getServer(), owner.getUUID(), botName, pos, facing.y, facing.x, dimType, mode, flying);
		if (!success) {
			Messenger.m(source, "r Failed to spawn bot ", "r " + botName);
			return 0;
		}

		BotManager.bindAndSyncSkin(source.getServer(), owner.getUUID(), botName, owner.getRandom());
		Messenger.m(source, "gi Spawned bot ", "w " + botName);
		return 1;
	}

	private static int setColor(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot color");
			return 0;
		}
		String color = StringArgumentType.getString(context, "color");
		if (!BotSkins.isColor(color)) {
			Messenger.m(source, "r Invalid color");
			return 0;
		}
		String normalized = BotSkins.normalize(color);
		String current = BotManager.getColor(owner.getUUID());
		if (normalized.equals(current)) {
			Messenger.m(source, "gi Bot color is already ", "w " + normalized);
			return 1;
		}
		BotManager.setColor(owner.getUUID(), normalized);
		BotManager.syncColor(source.getServer(), owner.getUUID());
		Messenger.m(source, "gi Bot color set to ", "w " + normalized);
		return 1;
	}

	private static int setMask(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerPlayer owner = source.getPlayer();
		if (owner == null || owner instanceof EntityPlayerMPFake) {
			Messenger.m(source, "r Only players can use /bot mask");
			return 0;
		}
		String mask = StringArgumentType.getString(context, "mask");
		if (!BotMasks.isMask(mask)) {
			Messenger.m(source, "r Invalid mask");
			return 0;
		}
		String name = StringArgumentType.getString(context, "name");
		String normalized = BotMasks.normalize(mask);
		if (!BotManager.setSpawnMask(owner.getUUID(), name, normalized)) {
			Messenger.m(source, "r No spawn named ", "r " + name);
			return 0;
		}
		BotManager.syncColor(source.getServer(), owner.getUUID());
		Messenger.m(source, "gi Set mask " + normalized + " on " + name);
		return 1;
	}

	private static boolean cannotUseName(CommandSourceStack source, String playerName, UUID ownerId, boolean notify) {
		MinecraftServer server = source.getServer();
		PlayerList manager = server.getPlayerList();

		if (playerName.length() > maxNameLength(server)) {
			if (notify) {
				Messenger.m(source, "r Player name: " + playerName + " is too long");
			}
			return true;
		}
		if (!isValidCarpetPlayerName(playerName, server)) {
			if (notify) {
				Messenger.m(source, "r Invalid player name");
			}
			return true;
		}
		if (BotManager.isAssignedToOther(playerName, ownerId)) {
			if (notify) {
				Messenger.m(source, "r Player ", "r " + playerName, "r is already in use");
			}
			return true;
		}
		ServerPlayer existing = manager.getPlayerByName(playerName);
		if (existing != null && !existing.getUUID().equals(BotSpawner.uuidForOwner(ownerId))) {
			if (notify) {
				Messenger.m(source, "r Player ", "r " + playerName, "r is already logged on");
			}
			return true;
		}
		return false;
	}

	private static String toValidPlayerName(String raw, MinecraftServer server) {
		String input = raw.trim();
		StringBuilder sanitized = new StringBuilder(input.length());
		for (int i = 0; i < input.length(); i++) {
			char character = input.charAt(i);
			if (character == ' ' || character == '\t') {
				sanitized.append('_');
				continue;
			}
			if (character > 32 && character < 127) {
				sanitized.append(character);
			}
		}
		int maxLength = maxNameLength(server);
		if (sanitized.length() > maxLength) {
			return sanitized.substring(0, maxLength);
		}
		return sanitized.toString();
	}

	private static boolean isValidCarpetPlayerName(String playerName, MinecraftServer server) {
		if (playerName.isEmpty() || playerName.length() > maxNameLength(server)) {
			return false;
		}
		if (playerName.length() <= SharedConstants.MAX_PLAYER_NAME_LENGTH) {
			return StringUtil.isValidPlayerName(playerName);
		}
		return playerName.chars().noneMatch(codePoint -> codePoint <= 32 || codePoint >= 127);
	}

	private static int maxNameLength(MinecraftServer server) {
		return server.getPort() >= 0 ? SharedConstants.MAX_PLAYER_NAME_LENGTH : 40;
	}
}
