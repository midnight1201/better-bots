package net.midnight.bot;

import carpet.patches.EntityPlayerMPFake;
import carpet.patches.FakeClientConnection;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.UUID;

public final class BotSpawner {
	private static final String OFFLINE_KEY_PREFIX = "better-bots:";
	private static final int ALL_MODEL_PARTS = 0x7F;

	private BotSpawner() {
	}

	public static UUID uuidForOwner(UUID ownerId) {
		return UUIDUtil.createOfflinePlayerUUID(OFFLINE_KEY_PREFIX + ownerId);
	}

	public static boolean spawn(
			MinecraftServer server,
			UUID ownerId,
			String displayName,
			Vec3 pos,
			double yaw,
			double pitch,
			ResourceKey<Level> dimension,
			GameType gamemode,
			boolean flying
	) {
		ServerLevel world = BotLocation.resolveLevel(server, dimension);
		if (world == null) {
			return false;
		}
		UUID botId = uuidForOwner(ownerId);
		if (server.getPlayerList().getPlayer(botId) != null) {
			return false;
		}

		loadSpawnChunk(world, pos);
		GameProfile profile = new GameProfile(botId, displayName);
		ClientInformation info = clientInformation();
		EntityPlayerMPFake bot = EntityPlayerMPFake.respawnFake(server, world, profile, info);
		bot.fixStartingPosition = () -> bot.snapTo(pos.x, pos.y, pos.z, (float) yaw, (float) pitch);
		server.getPlayerList().placeNewPlayer(
				new FakeClientConnection(PacketFlow.SERVERBOUND),
				bot,
				new CommonListenerCookie(profile, 0, info, false)
		);
		bot.stopRiding();
		bot.teleportTo(world, pos.x, pos.y, pos.z, Set.of(), (float) yaw, (float) pitch, true);
		world.getChunkSource().move(bot);
		bot.setHealth(20.0F);
		var stepHeight = bot.getAttribute(Attributes.STEP_HEIGHT);
		if (stepHeight != null) {
			stepHeight.setBaseValue(0.6F);
		}
		bot.gameMode.changeGameModeForPlayer(gamemode);
		bot.getAbilities().flying = flying;
		ResourceKey<Level> actualDimension = world.dimension();
		server.getPlayerList().broadcastAll(new ClientboundRotateHeadPacket(bot, (byte) (bot.yHeadRot * 256 / 360)), actualDimension);
		server.getPlayerList().broadcastAll(ClientboundEntityPositionSyncPacket.of(bot), actualDimension);
		return true;
	}

	private static ClientInformation clientInformation() {
		ClientInformation defaults = ClientInformation.createDefault();
		return new ClientInformation(
				defaults.language(),
				defaults.viewDistance(),
				defaults.chatVisibility(),
				defaults.chatColors(),
				ALL_MODEL_PARTS,
				defaults.mainHand(),
				defaults.textFilteringEnabled(),
				defaults.allowsListing(),
				defaults.particleStatus()
		);
	}

	private static void loadSpawnChunk(ServerLevel world, Vec3 pos) {
		BlockPos blockPos = BlockPos.containing(pos);
		world.getChunk(blockPos.getX() >> 4, blockPos.getZ() >> 4);
	}
}
