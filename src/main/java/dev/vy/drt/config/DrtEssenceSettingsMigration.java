package dev.vy.drt.config;

import java.util.List;

/** Pure config migration for the switch from fixed essence values to pricing v2. */
public final class DrtEssenceSettingsMigration {
	private DrtEssenceSettingsMigration() {
	}

	public record Result(boolean migrated, boolean legacyZeroOverrides) {
	}

	/**
	 * Upgrades the legacy fixed essence prices to live pricing. The old fork clamped the
	 * upstream v2 sentinel (-1) to 0, so a config that passed through upstream 1.2.1 and back
	 * can carry an unmarked pair of zero overrides. Treat that pair as the old default too,
	 * otherwise the user's essences stay permanently worth zero.
	 */
	public static Result apply(DrtConfig loaded, boolean hasPricingV2EssenceSettings) {
		if (hasPricingV2EssenceSettings) return new Result(false, false);
		boolean legacyZeroOverrides = loaded.witherEssenceValuePer == 0 && loaded.undeadEssenceValuePer == 0;
		if (loaded.witherEssenceValuePer == 2600 || legacyZeroOverrides) loaded.witherEssenceValuePer = -1;
		if (loaded.undeadEssenceValuePer == 722 || legacyZeroOverrides) loaded.undeadEssenceValuePer = -1;
		loaded.pricingV2EssenceSettings = true;
		return new Result(true, legacyZeroOverrides);
	}

	/**
	 * Records saved while essence values were clamped to zero have to be repriced once the
	 * live essence price is restored. Marking them incomplete reuses the normal price-ready
	 * repair pass, which runs only after a complete market snapshot is available.
	 */
	public static boolean markZeroEssenceRecordsForReprice(DrtConfig loaded) {
		if (loaded.runHistory == null) return false;
		boolean changed = false;
		for (DungeonRunRecord record : loaded.runHistory) {
			if (record == null || Boolean.FALSE.equals(record.financialsKnown)) continue;
			if (!containsValuationEssence(record.lootEntries)) continue;
			record.financialsKnown = false;
			changed = true;
		}
		return changed;
	}

	private static boolean containsValuationEssence(List<DungeonLootEntry> entries) {
		if (entries == null) return false;
		for (DungeonLootEntry entry : entries) {
			if (entry == null) continue;
			String id = entry.itemId == null ? "" : entry.itemId.trim().toUpperCase(java.util.Locale.ROOT);
			if (id.equals("ESSENCE_WITHER") || id.equals("ESSENCE_UNDEAD")) return true;
		}
		return false;
	}
}
