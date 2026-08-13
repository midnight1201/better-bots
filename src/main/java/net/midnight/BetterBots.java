package net.midnight;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import carpet.CarpetSettings;
import carpet.api.settings.CarpetRule;
import carpet.api.settings.InvalidRuleValueException;
import carpet.api.settings.RuleHelper;
import carpet.patches.EntityPlayerMPFake;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.midnight.bot.BotManager;
import net.midnight.command.BotCommand;
import net.midnight.network.BotSkinNetworking;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class BetterBots implements ModInitializer, CarpetExtension {
	public static final String MOD_ID = "better-bots";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final Gson GSON = new Gson();
	private static final TypeToken<Map<String, String>> STRING_MAP = new TypeToken<>() {};

	@Override
	public void onInitialize() {
		CarpetServer.manageExtension(this);
		BotSkinNetworking.register();
		LOGGER.info("Hello Fabric world!");
	}

	@Override
	public void onGameStarted() {
		CarpetServer.settingsManager.parseSettingsClass(BetterBotsSettings.class);
		CarpetServer.settingsManager.registerRuleObserver((source, changedRule, userInput) -> {
			if ("betterBots".equals(changedRule.name()) && BetterBotsSettings.betterBots) {
				setRule("commandPlayer", "false", source);
				disconnectFakePlayers(serverOf(source));
			} else if ("betterBots".equals(changedRule.name())) {
				BotManager.disconnectAll(serverOf(source));
			} else if ("commandPlayer".equals(changedRule.name()) && isCommandPlayerEnabled()) {
				setRule("betterBots", "false", source);
			}
		});
	}

	@Override
	public void onServerLoaded(MinecraftServer server) {
		BotManager.load(server);
		if (BetterBotsSettings.betterBots) {
			setRule("commandPlayer", "false", server.createCommandSourceStack());
			disconnectFakePlayers(server);
		} else if (isCommandPlayerEnabled()) {
			setRule("betterBots", "false", server.createCommandSourceStack());
		}
	}

	@Override
	public void onServerClosed(MinecraftServer server) {
		BotManager.saveNames();
		BotManager.disconnectAll(server);
	}

	@Override
	public void onTick(MinecraftServer server) {
		BotManager.tick(server);
	}

	@Override
	public void onPlayerLoggedIn(ServerPlayer player) {
		BotManager.onLoggedIn(player);
	}

	@Override
	public void onPlayerLoggedOut(ServerPlayer player) {
		BotManager.onLoggedOut(player);
	}

	@Override
	public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandBuildContext) {
		BotCommand.register(dispatcher);
	}

	@Override
	public String version() {
		return MOD_ID;
	}

	private static boolean isCommandPlayerEnabled() {
		return !"false".equals(CarpetSettings.commandPlayer);
	}

	private static void setRule(String name, String value, CommandSourceStack source) {
		CarpetRule<?> rule = CarpetServer.settingsManager.getCarpetRule(name);
		if (rule == null || value.equals(RuleHelper.toRuleString(rule.value()))) {
			return;
		}
		try {
			rule.set(source, value);
		} catch (InvalidRuleValueException ignored) {
		}
	}

	private static MinecraftServer serverOf(CommandSourceStack source) {
		return source != null ? source.getServer() : CarpetServer.minecraft_server;
	}

	private static void disconnectFakePlayers(MinecraftServer server) {
		if (server == null || server.getPlayerList() == null) {
			return;
		}
		List<ServerPlayer> players = List.copyOf(server.getPlayerList().getPlayers());
		for (ServerPlayer player : players) {
			if (player instanceof EntityPlayerMPFake fake) {
				fake.kill(Component.literal("Better Bots enabled"));
			}
		}
	}

	@Override
	public Map<String, String> canHasTranslations(String lang) {
		String path = "assets/" + MOD_ID + "/lang/" + lang + ".json";
		try (InputStream in = BetterBots.class.getClassLoader().getResourceAsStream(path)) {
			if (in == null) {
				return Collections.emptyMap();
			}
			return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), STRING_MAP);
		} catch (IOException e) {
			return Collections.emptyMap();
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
