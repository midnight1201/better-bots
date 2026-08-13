package net.midnight;

import carpet.api.settings.CarpetRule;
import carpet.api.settings.Rule;
import carpet.api.settings.Validator;
import net.minecraft.commands.CommandSourceStack;

import static carpet.api.settings.RuleCategory.COMMAND;
import static carpet.api.settings.RuleCategory.CREATIVE;
import static carpet.api.settings.RuleCategory.SURVIVAL;

public class BetterBotsSettings {
	@Rule(categories = {SURVIVAL, COMMAND})
	public static boolean betterBots = false;

	@Rule(
			options = {"0", "6", "12", "24"},
			strict = false,
			categories = {CREATIVE},
			validators = BotTimeoutValidator.class
	)
	public static int botTimeout = 12;

	public static class BotTimeoutValidator extends Validator<Integer> {
		@Override
		public Integer validate(CommandSourceStack source, CarpetRule<Integer> changingRule, Integer newValue, String userInput) {
			return newValue >= 0 && newValue <= 1024 ? newValue : null;
		}

		@Override
		public String description() {
			return "You must choose a value from 1 to 1024";
		}
	}
}
