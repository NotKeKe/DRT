package dev.vy.drt.history;

import dev.vy.drt.config.DungeonRunCompletionRecord;
import dev.vy.drt.config.DungeonRunRecord;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Profit per recorded run hour for the Loot rows currently in view.
 * Multiple chests from one run share that run's duration and profit is summed once per timed run.
 * Runs without a usable duration are tracked as untimed and never padded with zero time.
 */
public final class LootProfitRate {
	public record Summary(
		Long coinsPerHour,
		long profitCoins,
		long runTimeMs,
		int timedRuns,
		int totalRuns,
		boolean profitComplete
	) {
		public boolean available() {
			return coinsPerHour != null;
		}

		public boolean partialTiming() {
			return timedRuns < totalRuns;
		}
	}

	private static final class LinkedRun {
		private long profitCoins;
		private boolean profitComplete = true;
	}

	private LootProfitRate() {
	}

	public static Summary summarize(List<LootHistoryProjection.RunEntry> entries) {
		if (entries == null || entries.isEmpty()) {
			return new Summary(null, 0L, 0L, 0, 0, true);
		}

		Map<DungeonRunCompletionRecord, LinkedRun> linked = new IdentityHashMap<>();
		int unlinkedRuns = 0;
		for (LootHistoryProjection.RunEntry entry : entries) {
			if (entry == null || entry.realisedRecords().isEmpty()) continue;
			DungeonRunCompletionRecord completion = entry.completion();
			if (completion == null) {
				unlinkedRuns++;
				continue;
			}
			LinkedRun run = linked.computeIfAbsent(completion, ignored -> new LinkedRun());
			for (DungeonRunRecord record : entry.realisedRecords()) {
				if (record == null) continue;
				if (record.hasKnownProfit()) {
					run.profitCoins += record.chestProfitCoins;
				} else {
					run.profitComplete = false;
				}
			}
		}

		int totalRuns = unlinkedRuns + linked.size();
		int timedRuns = 0;
		long runTimeMs = 0L;
		long profitCoins = 0L;
		boolean profitComplete = true;
		for (Map.Entry<DungeonRunCompletionRecord, LinkedRun> entry : linked.entrySet()) {
			RunHistoryLinks.RunTime time = RunHistoryLinks.runTime(entry.getKey());
			if (time == null) continue;
			timedRuns++;
			runTimeMs += time.millis();
			profitCoins += entry.getValue().profitCoins;
			profitComplete &= entry.getValue().profitComplete;
		}

		Long coinsPerHour = timedRuns == 0 || runTimeMs <= 0L
			? null
			: Math.round(profitCoins * 3_600_000.0D / runTimeMs);
		return new Summary(coinsPerHour, profitCoins, runTimeMs, timedRuns, totalRuns, profitComplete);
	}
}
