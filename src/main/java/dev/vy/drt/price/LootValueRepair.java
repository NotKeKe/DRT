package dev.vy.drt.price;

import dev.vy.drt.config.DrtConfig;
import dev.vy.drt.config.DungeonLootEntry;
import dev.vy.drt.config.DungeonRunRecord;
import java.util.Locale;
import java.util.Map;

/**
 * Repairs saved loot rows whose item id was blank or used the old unnumbered disc alias, then
 * recalculates value, profit and financial completeness. Only strict display-name aliases are
 * used; unknown items remain unresolved and keep the record incomplete.
 */
public final class LootValueRepair {
	private static final Map<String, String> LEGACY_DISC_IDS = Map.of(
		"DUNGEON_DISC", "DUNGEON_DISC_1",
		"CLOWN_DISC", "DUNGEON_DISC_2",
		"WATCHER_DISC", "DUNGEON_DISC_3",
		"OLD_DISC", "DUNGEON_DISC_4",
		"NECRON_DISC", "DUNGEON_DISC_5"
	);

	private LootValueRepair() {
	}

	public record Outcome(
		boolean changed,
		boolean identityChanged,
		boolean financialsChanged,
		long oldValueCoins,
		long newValueCoins
	) {
		public long valueDeltaCoins() {
			return newValueCoins - oldValueCoins;
		}
	}

	/**
	 * Fills blank loot ids from strict aliases and upgrades the old unnumbered disc ids to the
	 * numbered Hypixel/NEU ids. Already resolved or genuinely unknown entries are left untouched.
	 */
	public static boolean repairItemIdentities(DungeonRunRecord record) {
		if (record == null || record.lootEntries == null) return false;
		boolean changed = false;
		for (DungeonLootEntry entry : record.lootEntries) {
			if (entry == null) continue;
			String current = entry.itemId == null ? "" : entry.itemId.trim().toUpperCase(Locale.ROOT);
			String resolved = LEGACY_DISC_IDS.get(current);
			if (resolved == null && current.isBlank()) {
				resolved = ManualLootSuggestions.strictItemIdForDisplayName(entry.rawName);
			}
			if (resolved == null || resolved.isBlank() || resolved.equals(current)) continue;
			entry.itemId = resolved;
			changed = true;
		}
		return changed;
	}

	/**
	 * Recomputes value, profit delta and completeness after identity repair. Call only after the
	 * price snapshot is loaded so a temporarily missing quote is not mistaken for a permanent one.
	 */
	public static Outcome repriceRecord(DungeonRunRecord record, DrtConfig config) {
		if (record == null) return new Outcome(false, false, false, 0L, 0L);
		long oldValue = Math.max(0L, record.chestValueCoins);
		long oldProfit = record.chestProfitCoins;
		boolean wasKnown = record.hasKnownFinancials();
		boolean identityChanged = repairItemIdentities(record);
		DungeonProfitPricing.ValueSummary summary = DungeonProfitPricing.summarizeLootValue(record.lootEntries, config);
		long newValue = summary.knownValueCoins();
		boolean isKnown = summary.complete();
		boolean valueChanged = newValue != oldValue;
		if (valueChanged) {
			record.chestValueCoins = newValue;
			record.chestProfitCoins = oldProfit + (newValue - oldValue);
		}
		boolean financialsChanged = wasKnown != isKnown;
		if (financialsChanged) record.financialsKnown = isKnown ? Boolean.TRUE : Boolean.FALSE;
		return new Outcome(
			identityChanged || valueChanged || financialsChanged,
			identityChanged,
			financialsChanged,
			oldValue,
			newValue
		);
	}
}
