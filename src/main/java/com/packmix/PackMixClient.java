package com.packmix;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class PackMixClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("packmix", "main"));
		KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.packmix.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, category));
		KeyMapping wheel = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.packmix.wheel", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				client.gui.setScreen(new PackMixScreen());
			}
			while (wheel.consumeClick()) {
				client.gui.setScreen(new WheelScreen(wheel));
			}
		});
	}
}
