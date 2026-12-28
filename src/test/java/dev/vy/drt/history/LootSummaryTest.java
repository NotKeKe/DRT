package dev.vy.drt.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vy.drt.config.DungeonRunRecord;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class LootSummaryTest {
	@Test
	void totalsIncludeTheKnownPortionOfIncompleteRecordsAndCountThem() {
		DungeonRunRecord complete = record(1_000_000L, 4_000_000L);
		DungeonRunRecord incomplete = record(1_000_000L, 2_000_000L);
		incomplete.financialsKnown = false;

		LootSummary.Summary summary = LootSummary.summarize(List.of(complete, incomplete));

		assertEquals(2_000_000L, summary.totalCostCoins());
		assertEquals(8_000_000L, summary.totalValueCoins());
		assertEquals(6_000_000L, summary.totalProfitCoins());
		assertEquals(1, summary.incompleteProfitRecords());
		assertTrue(summary.partialProfit());
	}

	@Test
	void completeRecordsDoNotMarkTheSummaryAsPartialAndNullRowsAreIgnored() {
		LootSummary.Summary summary = LootSummary.summarize(
			Arrays.asList(record(500_000L, 1_500_000L), null)
		);

		assertEquals(500_000L, summary.totalCostCoins());
		assertEquals(2_000_000L, summary.totalValueCoins());
		assertEquals(1_500_000L, summary.totalProfitCoins());
		assertEquals(0, summary.incompleteProfitRecords());
		assertFalse(summary.partialProfit());
	}

	private static DungeonRunRecord record(long cost, long profit) {
		return new DungeonRunRecord(1_000L, 1, 1, "M6", "S+", "Bedrock Chest",
			cost, cost + profit, profit, List.of());
	}
}
