package dev.vy.drt.tracking;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognizes player-authored chat lines that share incoming chat with server notices on Hypixel.
 * Ordinary chat can mention a floor or mimic a summary and must never become run evidence.
 * Input is uppercased, formatting-stripped and trimmed by the tracker.
 */
public final class PlayerChatLine {
	private static final Pattern CHANNEL = Pattern.compile("^([A-Z][A-Z0-9 /_-]{0,24})\\s*>\\s*");
	private static final Pattern PRIVATE_MESSAGE = Pattern.compile(
		"^(?:FROM|TO)\\s+(?:\\[[^\\]]{1,32}]\\s*)*[A-Z0-9_]{1,16}:\\s");
	private static final Pattern USERNAME_AND_MESSAGE = Pattern.compile("^([A-Z0-9_]{1,16}):\\s");
	private static final Set<String> SERVER_LABELS = Set.of(
		"AREA", "BOSS", "CLASS", "COMPLETED", "COST", "DUNGEON", "DURATION", "FLOOR", "GRADE",
		"LEVEL", "LOCATION", "MODE", "PARTY", "PLAYERS", "PROFIT", "REWARD", "REWARDS", "ROOM",
		"RUN", "RUNS", "SCORE", "STATUS", "TIER", "TIME", "TOTAL", "TYPE", "WAVE", "ZONE"
	);

	private PlayerChatLine() {
	}

	/** {@code true} for channel, ranked/unranked public, private, NPC and boss dialogue lines. */
	public static boolean isPlayerChat(String normalized) {
		if (normalized == null || normalized.isBlank()) return false;
		String line = normalized.stripLeading();
		if (PRIVATE_MESSAGE.matcher(line).lookingAt()) return true;

		Matcher channel = CHANNEL.matcher(line);
		boolean prefixed = channel.lookingAt();
		if (prefixed) line = line.substring(channel.end());

		int cursor = 0;
		int rankTags = 0;
		while (cursor < line.length() && line.charAt(cursor) == '[') {
			int close = line.indexOf(']', cursor + 1);
			if (close < 0 || close - cursor - 1 > 32 || ++rankTags > 4) break;
			cursor = close + 1;
			while (cursor < line.length() && line.charAt(cursor) == ' ') cursor++;
			prefixed = true;
		}
		String body = line.substring(cursor);
		Matcher username = USERNAME_AND_MESSAGE.matcher(body);
		if (!username.lookingAt()) return false;
		return prefixed || !SERVER_LABELS.contains(username.group(1));
	}
}
