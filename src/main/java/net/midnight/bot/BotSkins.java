package net.midnight.bot;

import net.midnight.BetterBots;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Locale;

public final class BotSkins {
	public static final List<String> COLORS = List.of(
			"black",
			"blue",
			"gray",
			"green",
			"orange",
			"pink",
			"purple",
			"red",
			"white",
			"yellow"
	);

	private BotSkins() {
	}

	public static boolean isColor(String color) {
		return color != null && COLORS.contains(normalize(color));
	}

	public static String normalize(String color) {
		return color.toLowerCase(Locale.ROOT);
	}

	public static String random(RandomSource random) {
		return COLORS.get(random.nextInt(COLORS.size()));
	}

	public static Identifier texture(String color) {
		return BetterBots.id("shirts/steve_" + normalize(color) + ".png");
	}
}
