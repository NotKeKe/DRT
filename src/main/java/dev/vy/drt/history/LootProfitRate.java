package dev.vy.drt.history;

import dev.vy.drt.config.DungeonRunCompletionRecord;
import dev.vy.drt.config.DungeonRunRecord;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-run, per-hour, and duration summaries for the Loot rows currently in view.
 * Multiple chests from one run share that run's identity and duration; offer-only rows are ignored.
 */
public final class LootProfitRate {
	public record Summary(
		int totalRuns,
		int timedRuns,
		long runTimeMs,
		long realisedProfitCoins,
		boolean realisedProfitComplete,
		Long coinsPerRun,
		long timedProfitCoins,
		boolean timedProfitComplete,
		Long coinsPerHour
	) {
		public boolean partialTiming() {
			return timedRuns < totalRuns;
		}

		public Long averageRunTimeMs() {
			return timedRuns == 0 || runTimeMs <= 0L ? null : runTimeMs / timedRuns;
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
			return new Summary(0, 0, 0L, 0L, true, null, 0L, true, null);
		}

		Map<DungeonRunCompletionRecord, LinkedRun> linked = new IdentityHashMap<>();
		int unlinkedRuns = 0;
		long realisedProfitCoins = 0L;
		boolean realisedProfitComplete = true;
		for (LootHistoryProjection.RunEntry entry : entries) {
			if (entry == null || entry.realisedRecords().isEmpty()) continue;
			DungeonRunCompletionRecord completion = entry.completion();
			LinkedRun linkedRun = null;
			if (completion == null) {
				unlinkedRuns++;
			} else {
				linkedRun = linked.computeIfAbsent(completion, ignored -> new LinkedRun());
			}
			for (DungeonRunRecord record : entry.realisedRecords()) {
				if (record == null) continue;
				boolean knownProfit = record.hasKnownProfit();
				long profit = knownProfit ? record.chestProfitCoins : 0L;
				realisedProfitCoins += profit;
				realisedProfitComplete &= knownProfit;
				if (linkedRun != null) {
					linkedRun.profitCoins += profit;
					linkedRun.profitComplete &= knownProfit;
				}
			}
		}

		int totalRuns = unlinkedRuns + linked.size();
		int timedRuns = 0;
		long runTimeMs = 0L;
		long timedProfitCoins = 0L;
		boolean timedProfitComplete = true;
		for (Map.Entry<DungeonRunCompletionRecord, LinkedRun> entry : linked.entrySet()) {
			RunHistoryLinks.RunTime time = RunHistoryLinks.runTime(entry.getKey());
			if (time == null) continue;
			timedRuns++;
			runTimeMs += time.millis();
			timedProfitCoins += entry.getValue().profitCoins;
			timedProfitComplete &= entry.getValue().profitComplete;
		}

		Long coinsPerRun = totalRuns == 0 ? null : realisedProfitCoins / totalRuns;
		Long coinsPerHour = timedRuns == 0 || runTimeMs <= 0L
			? null
			: Math.round(timedProfitCoins * 3_600_000.0D / runTimeMs);
		return new Summary(totalRuns, timedRuns, runTimeMs, realisedProfitCoins, realisedProfitComplete,
			coinsPerRun, timedProfitCoins, timedProfitComplete, coinsPerHour);
	}
}
