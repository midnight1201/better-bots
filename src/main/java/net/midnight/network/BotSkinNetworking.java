package net.midnight.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class BotSkinNetworking {
	private BotSkinNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(BotSkinPayload.TYPE, BotSkinPayload.STREAM_CODEC);
	}

	public static void sendTo(ServerPlayer player, UUID botUuid, String color, String mask) {
		ServerPlayNetworking.send(player, new BotSkinPayload(botUuid, color, mask));
	}

	public static void broadcast(MinecraftServer server, UUID botUuid, String color, String mask) {
		if (server == null || server.getPlayerList() == null) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			sendTo(player, botUuid, color, mask);
		}
	}
}
