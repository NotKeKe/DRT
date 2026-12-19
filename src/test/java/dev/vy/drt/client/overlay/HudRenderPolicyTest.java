package dev.vy.drt.client.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.junit.jupiter.api.Test;

class HudRenderPolicyTest {
	@Test
	void inventoryDrawsTheHudAboveItsBackground() {
		assertEquals(HudRenderPolicy.Placement.SCREEN_FRONT,
				HudRenderPolicy.placement(InventoryScreen.class));
	}

	@Test
	void chatHidesTheHud() {
		assertEquals(HudRenderPolicy.Placement.HIDDEN,
				HudRenderPolicy.placement(ChatScreen.class));
	}

	@Test
	void otherScreensKeepTheNormalHudLayer() {
		assertEquals(HudRenderPolicy.Placement.HUD_LAYER, HudRenderPolicy.placement(Screen.class));
		assertEquals(HudRenderPolicy.Placement.HUD_LAYER, HudRenderPolicy.placement(null));
	}
}
