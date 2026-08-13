package net.midnight.network;

import net.midnight.BetterBots;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record BotSkinPayload(UUID botUuid, String color, String mask) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BotSkinPayload> TYPE =
			new CustomPacketPayload.Type<>(BetterBots.id("skin"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BotSkinPayload> STREAM_CODEC = StreamCodec.ofMember(
			BotSkinPayload::write,
			BotSkinPayload::read
	);

	private void write(RegistryFriendlyByteBuf buf) {
		UUIDUtil.STREAM_CODEC.encode(buf, botUuid);
		buf.writeUtf(color == null ? "" : color);
		buf.writeUtf(mask == null ? "" : mask);
	}

	private static BotSkinPayload read(RegistryFriendlyByteBuf buf) {
		return new BotSkinPayload(
				UUIDUtil.STREAM_CODEC.decode(buf),
				emptyToNull(buf.readUtf()),
				emptyToNull(buf.readUtf())
		);
	}

	private static String emptyToNull(String value) {
		return value == null || value.isEmpty() ? null : value;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
