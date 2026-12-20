package dev.vy.drt.tracking;

/**
 * Decides whether the tracker is still inside a dungeon instance. A recent dungeon entry
 * signal gets a short grace period so a transiently missing scoreboard does not end the run,
 * but a confirmed Dungeon Hub location overrides that grace.
 */
public final class DungeonPresence {
	private DungeonPresence() {
	}

	public static boolean insideDungeon(
		boolean explicitDungeonSignal,
		boolean inDungeonHub,
		long nowMillis,
		long dungeonSignalUntilMillis
	) {
		if (explicitDungeonSignal) return true;
		return !inDungeonHub && nowMillis <= dungeonSignalUntilMillis;
	}
}
