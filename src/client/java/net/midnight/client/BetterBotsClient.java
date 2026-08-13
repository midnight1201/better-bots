package net.midnight.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.midnight.network.BotSkinPayload;

public class BetterBotsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(BotSkinPayload.TYPE, (payload, context) ->
				context.client().execute(() -> BotSkinTracker.setSkin(payload.botUuid(), payload.color(), payload.mask())));
	}
}