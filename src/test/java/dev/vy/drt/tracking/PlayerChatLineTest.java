package dev.vy.drt.tracking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PlayerChatLineTest {
	@Test
	void recognizesPlayerChatThatMentionsOtherFloors() {
		assertTrue(PlayerChatLine.isPlayerChat(
			"PARTY > [MVP+] NICEBOYA: I LOVE IT IN EVERY FLOOR UNTIL F7 OR M7 U DONT NEED TO DO ANYTHING AS TANK"));
		assertTrue(PlayerChatLine.isPlayerChat("GUILD > [VIP] STEVE: M6 OR F7?"));
		assertTrue(PlayerChatLine.isPlayerChat("OFFICER > [MVP+] ALEX: F7"));
		assertTrue(PlayerChatLine.isPlayerChat("CO-OP > [VIP+] SAM: FLOOR F7"));
		assertTrue(PlayerChatLine.isPlayerChat("ISLAND > STEVE: M7"));
	}

	@Test
	void recognizesPublicAndPrivateChatWithOrWithoutRanks() {
		assertTrue(PlayerChatLine.isPlayerChat("STEVE: I NEVER PLAYED F7 TODAY"));
		assertTrue(PlayerChatLine.isPlayerChat("[MVP+] NICEBOYA: FLOOR F7?"));
		assertTrue(PlayerChatLine.isPlayerChat("[123] [MVP+] NICEBOYA: FLOOR F7?"));
		assertTrue(PlayerChatLine.isPlayerChat("FROM [MVP+] NICEBOYA: FLOOR F7?"));
		assertTrue(PlayerChatLine.isPlayerChat("TO [VIP] STEVE: LET'S RUN M6"));
	}

	@Test
	void ignoresNpcAndBossDialogue() {
		assertTrue(PlayerChatLine.isPlayerChat("[NPC] MORT: HERE, I FOUND THIS MAP"));
		assertTrue(PlayerChatLine.isPlayerChat("[BOSS] SADAN: YOU THOUGHT I WOULD FALL FOR F7?"));
	}

	@Test
	void keepsDungeonSummaryAndEntryMessages() {
		List<String> structured = List.of(
			"MASTER MODE THE CATACOMBS - FLOOR VI",
			"MASTER MODE THE CATACOMBS - FLOOR VI STATS",
			"TEAM SCORE: 302 (S+)",
			"☠ DEFEATED SADAN IN 02M 43S",
			"> EXTRA STATS <",
			"+239,486 CATACOMBS EXPERIENCE",
			"+42,783.3 BERSERK EXPERIENCE (TEAM BONUS)",
			"[MVP+] NICEBOYA ENTERED MM THE CATACOMBS, FLOOR VI!",
			"------------------------------------------------"
		);
		for (String line : structured) assertFalse(PlayerChatLine.isPlayerChat(line), line);
	}

	@Test
	void keepsServerLabelsThatCanBeMistakenForUsernames() {
		for (String line : List.of(
			"SCORE: 302 (S+)",
			"FLOOR: VI",
			"DUNGEON: M6",
			"TIME: 02M 43S",
			"FROM THE CATACOMBS: FLOOR VI"
		)) {
			assertFalse(PlayerChatLine.isPlayerChat(line), line);
		}
	}
}
