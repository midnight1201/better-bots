package net.midnight.bot;

import net.minecraft.SharedConstants;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public final class BotNameGenerator {
	private static final String VOWELS_LOWER = "aeiou";
	private static final String VOWELS_UPPER = "AEIOU";
	private static final int MAX_ATTEMPTS = 64;

	private BotNameGenerator() {
	}

	public static String allocate(String ownerName, RandomSource random, Predicate<String> available) {
		for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
			String candidate = mutate(ownerName, random, attempt);
			if (candidate == null || candidate.equalsIgnoreCase(ownerName)) {
				continue;
			}
			if (!StringUtil.isValidPlayerName(candidate)) {
				continue;
			}
			if (available.test(candidate)) {
				return candidate;
			}
		}
		return null;
	}

	static String mutate(String ownerName, RandomSource random, int attempt) {
		char[] chars = ownerName.toCharArray();
		List<Integer> vowelIndices = vowelIndices(chars);
		if (!vowelIndices.isEmpty()) {
			int changes = Math.min(vowelIndices.size(), 1 + attempt / 4);
			for (int i = 0; i < changes; i++) {
				int pick = vowelIndices.remove(random.nextInt(vowelIndices.size()));
				chars[pick] = otherVowel(chars[pick], random);
			}
		}

		String mutated = incrementLastNumber(new String(chars), 1 + attempt);
		if (!mutated.equals(ownerName)) {
			return mutated;
		}

		if (mutated.length() < SharedConstants.MAX_PLAYER_NAME_LENGTH) {
			return mutated + (2 + attempt);
		}

		chars[chars.length - 1] = Character.isDigit(chars[chars.length - 1]) ? '2' : otherVowelOrDigit(chars[chars.length - 1], random);
		mutated = new String(chars);
		return mutated.equals(ownerName) ? null : mutated;
	}

	private static List<Integer> vowelIndices(char[] chars) {
		List<Integer> indices = new ArrayList<>();
		for (int i = 0; i < chars.length; i++) {
			if (isVowel(chars[i])) {
				indices.add(i);
			}
		}
		return indices;
	}

	private static boolean isVowel(char character) {
		return VOWELS_LOWER.indexOf(Character.toLowerCase(character)) >= 0;
	}

	private static char otherVowel(char current, RandomSource random) {
		boolean upper = Character.isUpperCase(current);
		String set = upper ? VOWELS_UPPER : VOWELS_LOWER;
		int currentIndex = VOWELS_LOWER.indexOf(Character.toLowerCase(current));
		int offset = 1 + random.nextInt(VOWELS_LOWER.length() - 1);
		return set.charAt((currentIndex + offset) % VOWELS_LOWER.length());
	}

	private static char otherVowelOrDigit(char current, RandomSource random) {
		if (isVowel(current)) {
			return otherVowel(current, random);
		}
		return VOWELS_LOWER.charAt(random.nextInt(VOWELS_LOWER.length()));
	}

	private static String incrementLastNumber(String name, int amount) {
		int runEnd = -1;
		for (int i = name.length() - 1; i >= 0; i--) {
			if (Character.isDigit(name.charAt(i))) {
				runEnd = i + 1;
				int runStart = i;
				while (runStart > 0 && Character.isDigit(name.charAt(runStart - 1))) {
					runStart--;
				}
				return applyIncrement(name, runStart, runEnd, amount);
			}
		}
		return name;
	}

	private static String applyIncrement(String name, int start, int end, int amount) {
		String digits = name.substring(start, end);
		long value;
		try {
			value = Long.parseLong(digits);
		} catch (NumberFormatException e) {
			return name;
		}
		long next = value + amount;
		if (next < 0) {
			next = 0;
		}
		String nextDigits = Long.toString(next);
		if (nextDigits.length() < digits.length()) {
			nextDigits = "0".repeat(digits.length() - nextDigits.length()) + nextDigits;
		}
		String result = name.substring(0, start) + nextDigits + name.substring(end);
		if (result.length() > SharedConstants.MAX_PLAYER_NAME_LENGTH) {
			return name;
		}
		return result;
	}

	public static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
