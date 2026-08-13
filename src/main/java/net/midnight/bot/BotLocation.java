package net.midnight.bot;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public record BotLocation(
		double x,
		double y,
		double z,
		float yaw,
		float pitch,
		String dimension,
		String gameType,
		boolean flying
) {
	public static BotLocation from(ServerPlayer player) {
		return new BotLocation(
				player.getX(),
				player.getY(),
				player.getZ(),
				player.getYRot(),
				player.getXRot(),
				player.level().dimension().identifier().toString(),
				player.gameMode.getGameModeForPlayer().getName(),
				player.getAbilities().flying
		);
	}

	public Vec3 pos() {
		return new Vec3(x, y, z);
	}

	public Vec2 facing() {
		return new Vec2(pitch, yaw);
	}

	public ResourceKey<Level> dimensionKey() {
		Identifier id = Identifier.parse(dimension);
		return ResourceKey.create(Registries.DIMENSION, id);
	}

	public ServerLevel level(MinecraftServer server) {
		return resolveLevel(server, dimensionKey(), dimension);
	}

	public static ServerLevel resolveLevel(MinecraftServer server, ResourceKey<Level> dimension) {
		return resolveLevel(server, dimension, dimension.identifier().toString());
	}

	private static ServerLevel resolveLevel(MinecraftServer server, ResourceKey<Level> dimension, String dimensionId) {
		ServerLevel world = server.getLevel(dimension);
		if (world != null) {
			return world;
		}
		for (ServerLevel candidate : server.getAllLevels()) {
			if (candidate.dimension().equals(dimension) || candidate.dimension().identifier().toString().equals(dimensionId)) {
				return candidate;
			}
		}
		return null;
	}

	public GameType modeOr(GameType fallback) {
		GameType parsed = GameType.byName(gameType, null);
		return parsed == null ? fallback : parsed;
	}
}
