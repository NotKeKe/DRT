package dev.vy.drt.client.overlay;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** Decides where the DRT HUD is drawn for the current screen. */
public final class HudRenderPolicy {
	public enum Placement {
		/** The normal HUD layer, used when no screen owns the HUD. */
		HUD_LAYER,
		/** Drawn after the screen is extracted so the inventory background cannot dim it. */
		SCREEN_FRONT,
		/** The chat screen hides the HUD entirely. */
		HIDDEN
	}

	private HudRenderPolicy() {
	}

	public static Placement placement(Class<?> screenType) {
		if (screenType != null && ChatScreen.class.isAssignableFrom(screenType)) {
			return Placement.HIDDEN;
		}
		if (screenType != null && InventoryScreen.class.isAssignableFrom(screenType)) {
			return Placement.SCREEN_FRONT;
		}
		return Placement.HUD_LAYER;
	}
}
