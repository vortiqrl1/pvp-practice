package dev.vortiq.pvp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Keys simply run the matching /cpvp command, so the server stays in charge. */
public class PvpClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pvppractice", "keys"));
		String[][] binds = {{"menu", "cpvp menu"}, {"kit", "cpvp kit"}, {"lobby", "cpvp lobby"}, {"restart", "cpvp restart"}, {"stats", "cpvp stats"}};
		int[] keys = {InputConstants.KEY_M, InputConstants.KEY_K, InputConstants.KEY_H, InputConstants.KEY_R, InputConstants.UNKNOWN.getValue()};
		KeyMapping[] mappings = new KeyMapping[binds.length];
		for (int i = 0; i < binds.length; i++) {
			mappings[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pvppractice." + binds[i][0], keys[i], category));
		}
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			for (int i = 0; i < mappings.length; i++) {
				while (mappings[i].consumeClick()) {
					if (client.player != null) client.player.connection.sendCommand(binds[i][1]);
				}
			}
		});
	}
}
