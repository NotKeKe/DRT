package dev.vy.drt.config;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrtEssenceSettingsMigrationTest {
	@Test
	void legacyZeroPairFromOfficialRoundTripBecomesLivePricing() {
		DrtConfig config = new DrtConfig();
		config.witherEssenceValuePer = 0;
		config.undeadEssenceValuePer = 0;
		config.pricingV2EssenceSettings = false;

		assertTrue(DrtEssenceSettingsMigration.apply(config, false).migrated());
		assertEquals(-1, config.witherEssenceValuePer);
		assertEquals(-1, config.undeadEssenceValuePer);
		assertTrue(config.pricingV2EssenceSettings);
	}

	@Test
	void legacyFixedDefaultsBecomeLiveButExplicitSingleOverrideIsKept() {
		DrtConfig config = new DrtConfig();
		config.witherEssenceValuePer = 2600;
		config.undeadEssenceValuePer = 722;
		assertTrue(DrtEssenceSettingsMigration.apply(config, false).migrated());
		assertEquals(-1, config.witherEssenceValuePer);
		assertEquals(-1, config.undeadEssenceValuePer);

		DrtConfig explicit = new DrtConfig();
		explicit.witherEssenceValuePer = 0;
		explicit.undeadEssenceValuePer = 722;
		assertTrue(DrtEssenceSettingsMigration.apply(explicit, false).migrated());
		assertEquals(0, explicit.witherEssenceValuePer);
		assertEquals(-1, explicit.undeadEssenceValuePer);
	}

	@Test
	void alreadyMarkedConfigIsLeftAlone() {
		DrtConfig config = new DrtConfig();
		config.witherEssenceValuePer = 0;
		config.undeadEssenceValuePer = 0;
		assertFalse(DrtEssenceSettingsMigration.apply(config, true).migrated());
		assertEquals(0, config.witherEssenceValuePer);
		assertEquals(0, config.undeadEssenceValuePer);
	}

	@Test
	void legacyZeroPairMarksEssenceRecordsForTheNormalRepricePass() {
		DrtConfig config = new DrtConfig();
		config.witherEssenceValuePer = 0;
		config.undeadEssenceValuePer = 0;
		DungeonRunRecord essenceRecord = new DungeonRunRecord(1L, 1, 1, "M6", "S+", "Wood Chest", 0L,
			157L, 157L, List.of(new DungeonLootEntry("WITHER ESSENCE", "ESSENCE_WITHER", 31)));
		DungeonRunRecord noEssenceRecord = new DungeonRunRecord(2L, 1, 2, "M6", "S+", "Wood Chest", 0L,
			157L, 157L, List.of(new DungeonLootEntry("Some Item", "SOME_ITEM", 1)));
		config.runHistory = new java.util.ArrayList<>(List.of(essenceRecord, noEssenceRecord));

		var result = DrtEssenceSettingsMigration.apply(config, false);

		assertTrue(result.legacyZeroOverrides());
		assertTrue(DrtEssenceSettingsMigration.markZeroEssenceRecordsForReprice(config));
		assertEquals(Boolean.FALSE, essenceRecord.financialsKnown);
		assertEquals(null, noEssenceRecord.financialsKnown);
	}
}
