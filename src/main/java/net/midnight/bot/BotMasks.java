package net.midnight.bot;

import net.midnight.BetterBots;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

public final class BotMasks {
	public static final List<String> NAMES = List.of(
			"bedrock",
			"bee",
			"blaze",
			"chick",
			"chicken",
			"cobble",
			"cow",
			"creeper",
			"dirt",
			"drowned",
			"enderman",
			"fox",
			"ghast",
			"guardian",
			"husk",
			"illager",
			"iron",
			"log",
			"magma",
			"mooshroom",
			"moss",
			"obsidian",
			"pig",
			"piglin",
			"sand",
			"sheep",
			"skeleton",
			"slime",
			"spider",
			"stone",
			"villager",
			"wiskel",
			"witch",
			"wither",
			"ziglin",
			"zombie"
	);

	private BotMasks() {
	}

	public static boolean isMask(String mask) {
		return mask != null && NAMES.contains(normalize(mask));
	}

	public static String normalize(String mask) {
		return mask.toLowerCase(Locale.ROOT);
	}

	public static Identifier texture(String mask) {
		return BetterBots.id("masks/" + normalize(mask) + ".png");
	}
}
