package dev.vy.drt.tracking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RewardMenuTitlesTest {
	@Test
	void croesusProfitOverlayShowsOnCatacombsChestListsWhenEnabled() {
		assertTrue(RewardMenuTitles.shouldDrawProfitOverlay(true, "MASTER CATACOMBS - FLOOR V", 6));
		assertTrue(RewardMenuTitles.shouldDrawProfitOverlay(true, "MASTER MODE CATACOMBS - FLOOR V", 6));
		assertTrue(RewardMenuTitles.shouldDrawProfitOverlay(true, "THE CATACOMBS - FLOOR V", 6));
		assertFalse(RewardMenuTitles.shouldDrawProfitOverlay(false, "MASTER CATACOMBS - FLOOR V", 6));
		assertFalse(RewardMenuTitles.shouldDrawProfitOverlay(true, "MASTER CATACOMBS - FLOOR V", 0));
		assertFalse(RewardMenuTitles.shouldDrawProfitOverlay(true, "CROESUS", 6));
		assertFalse(RewardMenuTitles.shouldDrawProfitOverlay(true, "BEDROCK CHEST", 1));
	}

	@Test
	void playerProfileTitlesAreNeverRewardMenus() {
		String profile = "HATEKUUDRA'S PROFILE";
		assertTrue(RewardMenuTitles.isPlayerProfileTitle(profile));
		assertFalse(RewardMenuTitles.isRewardMenuTitle(profile, false));
		assertFalse(RewardMenuTitles.isRewardMenuTitle(profile, true));
		assertFalse(RewardMenuTitles.isKuudraRewardMenu(profile));

		for (String name : new String[] {"CROESUS", "VESUVIUS", "BEDROCK CHEST", "PAID CHEST", "CHEST", "REWARDS"}) {
			assertFalse(RewardMenuTitles.isRewardMenuTitle(name + "'S PROFILE", false), name);
			assertFalse(RewardMenuTitles.isRewardMenuTitle(name + "'S PROFILE", true), name);
		}
		// Even a profile title that happens to look like a chest-list heading is still a profile.
		assertFalse(RewardMenuTitles.isRewardMenuTitle("MASTER CATACOMBS - FLOOR VII'S PROFILE", true));
	}

	@Test
	void kuudraRewardMenusNeedAWholeRewardScreenTitle() {
		assertTrue(RewardMenuTitles.isKuudraRewardMenu("KUUDRA - BASIC"));
		assertTrue(RewardMenuTitles.isKuudraRewardMenu("KUUDRA - INFERNAL"));
		assertTrue(RewardMenuTitles.isKuudraRewardMenu("KUUDRA CHEST"));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("KUUDRA - BASIC", false));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("KUUDRA CHEST", false));

		assertFalse(RewardMenuTitles.isKuudraRewardMenu("KUUDRA -"));
		assertFalse(RewardMenuTitles.isKuudraRewardMenu("KUUDRA LOREMASTER"));
		assertFalse(RewardMenuTitles.isRewardMenuTitle("KUUDRA LOREMASTER", false));
		assertFalse(RewardMenuTitles.isRewardMenuTitle("KUUDRA LOREMASTER", true));
		assertFalse(RewardMenuTitles.isRewardMenuTitle("HATEKUUDRA", false));
	}

	@Test
	void catacombsRewardMenusAndKuudraFallbackStillWork() {
		assertTrue(RewardMenuTitles.isRewardMenuTitle("CATACOMBS - FLOOR VII", false));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("THE CATACOMBS - FLOOR V", false));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("MASTER CATACOMBS - FLOOR V", false));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("MASTER MODE CATACOMBS - FLOOR V", false));
		assertTrue(RewardMenuTitles.isRewardMenuTitle("MASTER MODE THE CATACOMBS - FLOOR V", false));

		assertTrue(RewardMenuTitles.isRewardMenuTitle("CHEST REWARDS", true));
		assertFalse(RewardMenuTitles.isRewardMenuTitle("CHEST REWARDS", false));
		// Kuudra storage containers are real containers, not the reward screen itself.
		assertFalse(RewardMenuTitles.isRewardMenuTitle("CHEST", true));
		assertFalse(RewardMenuTitles.isRewardMenuTitle("ENDER CHEST", true));
	}
}
