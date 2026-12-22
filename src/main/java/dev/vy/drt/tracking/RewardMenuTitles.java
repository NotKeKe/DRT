package dev.vy.drt.tracking;

/**
 * Title-only gate for Hypixel reward-chest screens. A container title is weak evidence, so only
 * known reward-menu shapes qualify. Player-profile viewers build their title from an arbitrary
 * player name ("HateKuudra's Profile"); those screens must never enter chest / loot capture.
 */
public final class RewardMenuTitles {
	private RewardMenuTitles() {
	}

	public static boolean isCatacombsRewardMenu(String normalizedTitle) {
		if (normalizedTitle == null || normalizedTitle.isBlank()) return false;
		return normalizedTitle.startsWith("CATACOMBS - FLOOR ")
			|| normalizedTitle.startsWith("THE CATACOMBS - FLOOR ")
			|| normalizedTitle.startsWith("MASTER CATACOMBS - FLOOR ")
			|| normalizedTitle.startsWith("MASTER MODE CATACOMBS - FLOOR ")
			|| normalizedTitle.startsWith("MASTER MODE THE CATACOMBS - FLOOR ");
	}

	public static boolean shouldDrawProfitOverlay(boolean enabled, String normalizedTitle, int chestRows) {
		return enabled && chestRows > 0 && isCatacombsRewardMenu(normalizedTitle);
	}

	/**
	 * Croesus/Vesuvius run views for Kuudra use {@code Kuudra - <tier>}. Kuudra's Free/Paid reward
	 * previews are recognized separately as canonical reward-chest titles. A title that merely
	 * contains "KUUDRA" (for example an NPC menu or a player name) is not a reward menu.
	 */
	public static boolean isKuudraRewardMenu(String normalizedTitle) {
		if (normalizedTitle == null || normalizedTitle.isBlank()) return false;
		if (normalizedTitle.startsWith("KUUDRA - ")) {
			return normalizedTitle.length() > "KUUDRA - ".length();
		}
		return switch (normalizedTitle) {
			case "KUUDRA", "KUUDRA CHEST", "KUUDRA CHESTS",
				"KUUDRA REWARD", "KUUDRA REWARDS", "KUUDRA REWARD CHEST", "KUUDRA REWARD CHESTS" -> true;
			default -> false;
		};
	}

	/** Player-profile viewer screens are never reward chests, whatever the viewed player is called. */
	public static boolean isPlayerProfileTitle(String normalizedTitle) {
		return normalizedTitle != null && normalizedTitle.contains("PROFILE");
	}

	/**
	 * @param insideKuudra whether the tracker currently has Kuudra context; the legacy fallback
	 * for generic reward/chest titles only applies there.
	 */
	public static boolean isRewardMenuTitle(String normalizedTitle, boolean insideKuudra) {
		if (normalizedTitle == null || normalizedTitle.isBlank()) return false;
		if (isPlayerProfileTitle(normalizedTitle)) return false;
		if (isCatacombsRewardMenu(normalizedTitle) || isKuudraRewardMenu(normalizedTitle)) return true;
		return insideKuudra && !isPlayerStorageTitle(normalizedTitle)
			&& (normalizedTitle.contains("REWARD") || normalizedTitle.contains("CHEST"));
	}

	private static boolean isPlayerStorageTitle(String normalizedTitle) {
		return normalizedTitle.equals("CHEST")
			|| normalizedTitle.equals("LARGE CHEST")
			|| normalizedTitle.startsWith("ENDER CHEST")
			|| normalizedTitle.contains("BACKPACK")
			|| normalizedTitle.contains("MINION");
	}
}
