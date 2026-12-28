package dev.vy.drt.history;

import dev.vy.drt.config.DungeonRunRecord;
import java.util.List;

/**
 * Aggregates the loot rows currently in view. The profit total includes the known
 * portion of partially priced records and reports how many records are incomplete
 * so the UI can mark the total as partial.
 */
public final class LootSummary {
	public record Summary(
		long totalCostCoins,
		long totalValueCoins,
		long totalProfitCoins,
		int incompleteProfitRecords
	) {
		public boolean partialProfit() {
			return incompleteProfitRecords > 0;
		}
	}

	private LootSummary() {}

	public static Summary summarize(List<DungeonRunRecord> records) {
		long cost = 0L;
		long value = 0L;
		long profit = 0L;
		int incompleteRecords = 0;
		if (records != null) {
			for (DungeonRunRecord record : records) {
				if (record == null) continue;
				cost += record.totalCostCoins();
				value += record.chestValueCoins;
				profit += record.chestProfitCoins;
				if (!record.hasKnownProfit()) incompleteRecords++;
			}
		}
		return new Summary(cost, value, profit, incompleteRecords);
	}
}
