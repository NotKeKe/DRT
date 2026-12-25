package dev.vy.drt.price;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vy.drt.config.DrtConfig;
import dev.vy.drt.config.DungeonLootEntry;
import dev.vy.drt.config.DungeonRunRecord;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LootValueRepairTest {
	@AfterEach
	void clearSeededPrices() throws Exception {
		setStaticMap("itemIdToAuctionData", Map.of());
		setStaticMap("itemIdToBazaarData", Map.of());
		setStaticMap("itemIdToPrice", Map.of());
		setStaticMap("itemIdToSource", Map.of());
	}

	@Test
	void discDisplayNamesUseNumberedHypixelIds() {
		assertEquals("DUNGEON_DISC_1", ManualLootSuggestions.strictItemIdForDisplayName("Dungeon Disc"));
		assertEquals("DUNGEON_DISC_2", ManualLootSuggestions.strictItemIdForDisplayName("Clown Disc"));
		assertEquals("DUNGEON_DISC_3", ManualLootSuggestions.strictItemIdForDisplayName("Watcher Disc"));
		assertEquals("DUNGEON_DISC_4", ManualLootSuggestions.strictItemIdForDisplayName("Old Disc"));
		assertEquals("DUNGEON_DISC_5", ManualLootSuggestions.strictItemIdForDisplayName("Necron Disc"));
		assertNull(ManualLootSuggestions.strictItemIdForDisplayName("Not A Real Disc"));
	}

	@Test
	void blankClownDiscIdIsRepairedFromSavedRawName() {
		DungeonRunRecord record = record(new DungeonLootEntry("Clown Disc", "", 1));

		assertTrue(LootValueRepair.repairItemIdentities(record));
		assertEquals("DUNGEON_DISC_2", record.lootEntries.getFirst().itemId);
		assertFalse(LootValueRepair.repairItemIdentities(record));
	}

	@Test
	void legacyUnnumberedDiscIdsAreUpgradedWithoutGuessingUnknownItems() {
		DungeonRunRecord record = record(
			new DungeonLootEntry("Dungeon Disc", "DUNGEON_DISC", 1),
			new DungeonLootEntry("Clown Disc", "CLOWN_DISC", 1),
			new DungeonLootEntry("Watcher Disc", "WATCHER_DISC", 1),
			new DungeonLootEntry("Old Disc", "OLD_DISC", 1),
			new DungeonLootEntry("Necron Disc", "NECRON_DISC", 1),
			new DungeonLootEntry("Unsupported Reward", "", 1),
			new DungeonLootEntry("Wither Chestplate", "WITHER_CHESTPLATE", 1)
		);

		assertTrue(LootValueRepair.repairItemIdentities(record));
		assertEquals("DUNGEON_DISC_1", record.lootEntries.get(0).itemId);
		assertEquals("DUNGEON_DISC_2", record.lootEntries.get(1).itemId);
		assertEquals("DUNGEON_DISC_3", record.lootEntries.get(2).itemId);
		assertEquals("DUNGEON_DISC_4", record.lootEntries.get(3).itemId);
		assertEquals("DUNGEON_DISC_5", record.lootEntries.get(4).itemId);
		assertEquals("", record.lootEntries.get(5).itemId);
		assertEquals("WITHER_CHESTPLATE", record.lootEntries.get(6).itemId);
	}

	@Test
	void repairingClownDiscRestoresValueProfitAndCompleteness() throws Exception {
		setStaticMap("itemIdToAuctionData", Map.of(
			"DUNGEON_DISC_2",
			new PriceCache.AuctionPriceData("DUNGEON_DISC_2", 109_999.0D, 124_852.0D, 175_784.0D)
		));
		DungeonRunRecord record = record(new DungeonLootEntry("Clown Disc", "", 1));
		record.chestCostCoins = 100L;
		record.baseChestCostCoins = 100L;
		record.chestValueCoins = 0L;
		record.chestProfitCoins = -100L;
		record.financialsKnown = false;

		LootValueRepair.Outcome outcome = LootValueRepair.repriceRecord(record, new DrtConfig());

		assertTrue(outcome.changed());
		assertTrue(outcome.identityChanged());
		assertTrue(outcome.financialsChanged());
		assertEquals(0L, outcome.oldValueCoins());
		assertEquals(124_852L, outcome.newValueCoins());
		assertEquals("DUNGEON_DISC_2", record.lootEntries.getFirst().itemId);
		assertEquals(124_852L, record.chestValueCoins);
		assertEquals(124_752L, record.chestProfitCoins);
		assertTrue(record.hasKnownFinancials());
		assertFalse(record.hasIncompleteKnownValue());
	}

	@Test
	void unknownLootStillKeepsProfitIncompleteAfterRepair() throws Exception {
		setStaticMap("itemIdToAuctionData", Map.of(
			"DUNGEON_DISC_2",
			new PriceCache.AuctionPriceData("DUNGEON_DISC_2", 109_999.0D, 124_852.0D, 175_784.0D)
		));
		DungeonRunRecord record = record(
			new DungeonLootEntry("Clown Disc", "", 1),
			new DungeonLootEntry("Unsupported Reward", "", 1)
		);
		record.chestValueCoins = 0L;
		record.chestProfitCoins = 0L;
		record.financialsKnown = false;

		LootValueRepair.Outcome outcome = LootValueRepair.repriceRecord(record, new DrtConfig());

		assertTrue(outcome.changed());
		assertTrue(outcome.identityChanged());
		assertFalse(outcome.financialsChanged());
		assertEquals(124_852L, record.chestValueCoins);
		assertEquals("DUNGEON_DISC_2", record.lootEntries.getFirst().itemId);
		assertEquals("", record.lootEntries.get(1).itemId);
		assertFalse(record.hasKnownFinancials());
		assertTrue(record.hasIncompleteKnownValue());
	}

	private static DungeonRunRecord record(DungeonLootEntry... entries) {
		return new DungeonRunRecord(1L, 1, 1, "M7", "S+", "Bedrock Chest", 0L, 0L, 0L, List.of(entries));
	}

	private static void setStaticMap(String fieldName, Map<?, ?> value) throws Exception {
		Field field = PriceCache.class.getDeclaredField(fieldName);
		field.setAccessible(true);
		field.set(null, value);
	}
}
