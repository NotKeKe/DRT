package dev.vy.drt.tracking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DungeonPresenceTest {
	@Test
	void confirmedDungeonHubOverridesEntryGrace() {
		assertFalse(DungeonPresence.insideDungeon(false, true, 5_000L, 15_000L));
	}

	@Test
	void entryGraceStillCoversMissingScoreboardOutsideHub() {
		assertTrue(DungeonPresence.insideDungeon(false, false, 5_000L, 15_000L));
		assertFalse(DungeonPresence.insideDungeon(false, false, 15_001L, 15_000L));
	}

	@Test
	void explicitDungeonSignalWinsOverHubText() {
		assertTrue(DungeonPresence.insideDungeon(true, true, 20_000L, 0L));
	}
}
