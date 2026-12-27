package dev.vy.drt.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vy.drt.config.DungeonRunCompletionRecord;
import dev.vy.drt.config.DungeonRunRecord;
import java.util.List;
import org.junit.jupiter.api.Test;

class LootProfitRateTest {
	@Test
	void computesPerRunAndPerHourRatesFromOneTimedRun() {
		DungeonRunCompletionRecord completion = completion("run-1", 1_800_000L, true);
		DungeonRunRecord record = record(10_000L, 1_200_000L);

		LootProfitRate.Summary summary = LootProfitRate.summarize(List.of(entry("chest-1", record, completion)));

		assertEquals(1, summary.totalRuns());
		assertEquals(1, summary.timedRuns());
		assertEquals(1_800_000L, summary.runTimeMs());
		assertEquals(Long.valueOf(1_800_000L), summary.averageRunTimeMs());
		assertEquals(1_200_000L, summary.realisedProfitCoins());
		assertTrue(summary.realisedProfitComplete());
		assertEquals(Long.valueOf(1_200_000L), summary.coinsPerRun());
		assertEquals(Long.valueOf(2_400_000L), summary.coinsPerHour());
		assertEquals(1_200_000L, summary.timedProfitCoins());
		assertTrue(summary.timedProfitComplete());
		assertFalse(summary.partialTiming());
	}

	@Test
	void sharesOneRunAcrossMultiplePurchasedChests() {
		DungeonRunCompletionRecord completion = completion("run-1", 1_800_000L, true);
		DungeonRunRecord bedrock = record(10_000L, 800_000L);
		DungeonRunRecord emerald = record(20_000L, 400_000L);

		LootProfitRate.Summary summary = LootProfitRate.summarize(List.of(
			entry("bedrock", bedrock, completion),
			entry("emerald", emerald, completion)
		));

		assertEquals(1, summary.totalRuns());
		assertEquals(1, summary.timedRuns());
		assertEquals(1_200_000L, summary.realisedProfitCoins());
		assertEquals(Long.valueOf(1_200_000L), summary.coinsPerRun());
		assertEquals(Long.valueOf(2_400_000L), summary.coinsPerHour());
		assertEquals(Long.valueOf(1_800_000L), summary.averageRunTimeMs());
	}

	@Test
	void profitPerRunIncludesUntimedAndUnlinkedRunsWhileHourRateUsesTimedRunsOnly() {
		DungeonRunCompletionRecord timed = completion("run-timed", 1_800_000L, true);
		DungeonRunCompletionRecord untimed = completion("run-untimed", 1_800_000L, false);
		DungeonRunCompletionRecord offeredOnly = completion("run-offer", 1_800_000L, true);
		DungeonRunRecord timedChest = record(10_000L, 1_000_000L);
		DungeonRunRecord untimedChest = record(20_000L, 5_000_000L);
		DungeonRunRecord unlinkedChest = record(30_000L, 3_000_000L);
		DungeonRunRecord offeredChest = record(40_000L, 4_000_000L);

		LootProfitRate.Summary summary = LootProfitRate.summarize(List.of(
			entry("timed", timedChest, timed),
			entry("untimed", untimedChest, untimed),
			entry("unlinked", unlinkedChest, null),
			new LootHistoryProjection.RunEntry("offer", "offer", offeredChest, offeredOnly,
				List.of(new LootHistoryProjection.ChestOption(offeredChest, false)), List.of())
		));

		assertEquals(3, summary.totalRuns());
		assertEquals(1, summary.timedRuns());
		assertTrue(summary.partialTiming());
		assertEquals(9_000_000L, summary.realisedProfitCoins());
		assertTrue(summary.realisedProfitComplete());
		assertEquals(Long.valueOf(3_000_000L), summary.coinsPerRun());
		assertEquals(1_000_000L, summary.timedProfitCoins());
		assertTrue(summary.timedProfitComplete());
		assertEquals(Long.valueOf(2_000_000L), summary.coinsPerHour());
		assertEquals(Long.valueOf(1_800_000L), summary.averageRunTimeMs());
	}

	@Test
	void averagesRunTimeAcrossTimedRunsOnly() {
		DungeonRunCompletionRecord shortRun = completion("run-short", 1_800_000L, true);
		DungeonRunCompletionRecord longRun = completion("run-long", 3_600_000L, true);
		DungeonRunCompletionRecord untimed = completion("run-untimed", 1_800_000L, false);

		LootProfitRate.Summary summary = LootProfitRate.summarize(List.of(
			entry("short", record(10_000L, 100_000L), shortRun),
			entry("long", record(20_000L, 200_000L), longRun),
			entry("untimed", record(30_000L, 300_000L), untimed)
		));

		assertEquals(3, summary.totalRuns());
		assertEquals(2, summary.timedRuns());
		assertEquals(5_400_000L, summary.runTimeMs());
		assertEquals(Long.valueOf(2_700_000L), summary.averageRunTimeMs());
		assertTrue(summary.partialTiming());
	}

	@Test
	void reportsUnavailableTimeMetricsWithoutUsableRunTime() {
		DungeonRunCompletionRecord untimed = completion("run-untimed", 1_800_000L, false);
		DungeonRunRecord record = record(10_000L, 1_000_000L);

		LootProfitRate.Summary summary = LootProfitRate.summarize(List.of(entry("chest", record, untimed)));

		assertNull(summary.coinsPerHour());
		assertNull(summary.averageRunTimeMs());
		assertEquals(0, summary.timedRuns());
		assertEquals(1, summary.totalRuns());
		assertTrue(summary.partialTiming());
		assertEquals(Long.valueOf(1_000_000L), summary.coinsPerRun());
	}

	@Test
	void preservesNegativeProfitAndFlagsUnknownProfit() {
		DungeonRunCompletionRecord completion = completion("run-1", 1_800_000L, true);
		DungeonRunRecord loss = record(10_000L, -100_000L);
		DungeonRunRecord unknown = record(20_000L, 1_000_000L);
		unknown.financialsKnown = false;

		LootProfitRate.Summary lossSummary = LootProfitRate.summarize(List.of(entry("loss", loss, completion)));
		LootProfitRate.Summary unknownSummary = LootProfitRate.summarize(List.of(
			entry("known", record(30_000L, 200_000L), completion("run-2", 1_800_000L, true)),
			entry("unknown", unknown, completion)
		));

		assertEquals(Long.valueOf(-200_000L), lossSummary.coinsPerHour());
		assertEquals(Long.valueOf(-100_000L), lossSummary.coinsPerRun());
		assertTrue(lossSummary.realisedProfitComplete());
		assertTrue(lossSummary.timedProfitComplete());
		assertFalse(unknownSummary.realisedProfitComplete());
		assertFalse(unknownSummary.timedProfitComplete());
		assertEquals(2, unknownSummary.totalRuns());
		assertEquals(2, unknownSummary.timedRuns());
		assertEquals(Long.valueOf(100_000L), unknownSummary.coinsPerRun());
		// The screen still shows these as amber partial estimates instead of hiding them.
		assertEquals(Long.valueOf(200_000L), unknownSummary.coinsPerHour());
	}

	private static DungeonRunCompletionRecord completion(String sessionId, long timeMs, boolean plausible) {
		DungeonRunCompletionRecord completion = new DungeonRunCompletionRecord(
			1_000L, "MASTER", "M6", "S+", plausible ? timeMs : 0L, sessionId, "fp-" + sessionId);
		completion.runTimeSource = DungeonRunCompletionRecord.RUN_TIME_OFFICIAL;
		return completion;
	}

	private static DungeonRunRecord record(long timestamp, long profit) {
		return new DungeonRunRecord(timestamp, 1, 1, "M6", "S+", "Bedrock Chest", 250_000L,
			profit + 250_000L, profit, List.of());
	}

	private static LootHistoryProjection.RunEntry entry(
		String key,
		DungeonRunRecord record,
		DungeonRunCompletionRecord completion
	) {
		return new LootHistoryProjection.RunEntry(key, key, record, completion,
			List.of(new LootHistoryProjection.ChestOption(record, true)), List.of(record));
	}
}
