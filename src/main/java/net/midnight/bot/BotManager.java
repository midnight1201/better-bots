package net.midnight.bot;

import carpet.patches.EntityPlayerMPFake;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import net.midnight.BetterBots;
import net.midnight.BetterBotsSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.midnight.network.BotSkinNetworking;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BotManager {
	private static final Gson GSON = new Gson();
	private static final TypeToken<Map<String, String>> STRING_MAP = new TypeToken<>() {};
	private static final String NAMES_FILE = "better-bots-names.json";

	private static final Map<UUID, String> ownerToBotName = new HashMap<>();
	private static final Map<String, UUID> botNameToOwner = new HashMap<>();
	private static final Map<UUID, Long> ownerLastSeen = new HashMap<>();
	private static final Map<UUID, String> ownerToAssignedName = new HashMap<>();
	private static final Map<String, UUID> assignedNameToOwner = new HashMap<>();
	private static final Map<UUID, BotLocation> ownerToLastLocation = new HashMap<>();
	private static final Map<UUID, Map<String, NamedSpawn>> ownerToSpawns = new HashMap<>();
	private static final Map<UUID, String> ownerToColor = new HashMap<>();
	private static final Map<UUID, String> ownerToMask = new HashMap<>();
	private static final Map<UUID, PendingSpawn> pendingSpawns = new HashMap<>();

	private static Path namesPath;

	private BotManager() {
	}

	public static synchronized boolean hasActiveBot(ServerPlayer owner) {
		return pendingSpawns.containsKey(owner.getUUID()) || getBot(owner) != null || isBotSpawning(owner);
	}

	public static synchronized boolean isBotSpawning(ServerPlayer owner) {
		return pendingSpawns.containsKey(owner.getUUID());
	}

	public static synchronized EntityPlayerMPFake getBot(ServerPlayer owner) {
		return getBot(owner.level().getServer(), owner.getUUID());
	}

	public static synchronized EntityPlayerMPFake getBot(MinecraftServer server, UUID ownerId) {
		if (pendingSpawns.containsKey(ownerId)) {
			return null;
		}
		ServerPlayer player = server.getPlayerList().getPlayer(BotSpawner.uuidForOwner(ownerId));
		if (player instanceof EntityPlayerMPFake fake) {
			return fake;
		}
		String name = ownerToBotName.get(ownerId);
		if (name != null) {
			unbindOwner(ownerId);
		}
		return null;
	}

	public static synchronized String getAssignedName(UUID ownerId) {
		return ownerToAssignedName.get(ownerId);
	}

	public static synchronized boolean isAssignedToOther(String name, UUID ownerId) {
		UUID existing = assignedNameToOwner.get(BotNameGenerator.key(name));
		return existing != null && !existing.equals(ownerId);
	}

	public static synchronized void assignName(UUID ownerId, String botName) {
		String previous = ownerToAssignedName.put(ownerId, botName);
		if (previous != null) {
			assignedNameToOwner.remove(BotNameGenerator.key(previous));
		}
		assignedNameToOwner.put(BotNameGenerator.key(botName), ownerId);
		saveData();
	}

	public static synchronized BotLocation getLastLocation(UUID ownerId) {
		return ownerToLastLocation.get(ownerId);
	}

	public static synchronized void setSpawn(UUID ownerId, String label, BotLocation location) {
		NamedSpawn previous = getSpawn(ownerId, label);
		String mask = previous == null ? null : previous.mask();
		ownerToSpawns.computeIfAbsent(ownerId, id -> new LinkedHashMap<>())
				.put(BotNameGenerator.key(label), new NamedSpawn(label, location, mask));
		saveData();
	}

	public static synchronized boolean setSpawnMask(UUID ownerId, String label, String mask) {
		Map<String, NamedSpawn> spawns = ownerToSpawns.get(ownerId);
		if (spawns == null) {
			return false;
		}
		NamedSpawn spawn = spawns.get(BotNameGenerator.key(label));
		if (spawn == null) {
			return false;
		}
		spawns.put(BotNameGenerator.key(label), new NamedSpawn(spawn.label(), spawn.location(), mask));
		ownerToMask.put(ownerId, mask);
		saveData();
		return true;
	}

	public static synchronized boolean removeSpawn(UUID ownerId, String label) {
		Map<String, NamedSpawn> spawns = ownerToSpawns.get(ownerId);
		if (spawns == null || spawns.remove(BotNameGenerator.key(label)) == null) {
			return false;
		}
		if (spawns.isEmpty()) {
			ownerToSpawns.remove(ownerId);
		}
		saveData();
		return true;
	}

	public static synchronized NamedSpawn getSpawn(UUID ownerId, String label) {
		Map<String, NamedSpawn> spawns = ownerToSpawns.get(ownerId);
		return spawns == null ? null : spawns.get(BotNameGenerator.key(label));
	}

	public static synchronized String getColor(UUID ownerId) {
		return ownerToColor.get(ownerId);
	}

	public static synchronized String getOrAssignColor(UUID ownerId, RandomSource random) {
		String color = ownerToColor.get(ownerId);
		if (color == null || !BotSkins.isColor(color)) {
			color = BotSkins.random(random);
			ownerToColor.put(ownerId, color);
			saveData();
		}
		return color;
	}

	public static synchronized void setColor(UUID ownerId, String color) {
		ownerToColor.put(ownerId, BotSkins.normalize(color));
		saveData();
	}

	public static synchronized String getMask(UUID ownerId) {
		return ownerToMask.get(ownerId);
	}

	public static synchronized void applySpawnMask(UUID ownerId, NamedSpawn spawn) {
		if (spawn != null && spawn.mask() != null) {
			ownerToMask.put(ownerId, spawn.mask());
			saveData();
		}
	}

	public static synchronized void syncColor(MinecraftServer server, UUID ownerId) {
		String color = ownerToColor.get(ownerId);
		if (color == null) {
			return;
		}
		BotSkinNetworking.broadcast(server, BotSpawner.uuidForOwner(ownerId), color, ownerToMask.get(ownerId));
	}

	public static synchronized void sendColorsTo(ServerPlayer player) {
		for (UUID ownerId : ownerToBotName.keySet()) {
			String color = ownerToColor.get(ownerId);
			if (color != null) {
				BotSkinNetworking.sendTo(player, BotSpawner.uuidForOwner(ownerId), color, ownerToMask.get(ownerId));
			}
		}
	}

	public static synchronized List<String> spawnLabels(UUID ownerId) {
		Map<String, NamedSpawn> spawns = ownerToSpawns.get(ownerId);
		if (spawns == null || spawns.isEmpty()) {
			return List.of();
		}
		return spawns.values().stream().map(NamedSpawn::label).toList();
	}

	public static synchronized void bind(UUID ownerId, String botName) {
		unbindOwner(ownerId);
		pendingSpawns.remove(ownerId);
		ownerToBotName.put(ownerId, botName);
		botNameToOwner.put(BotNameGenerator.key(botName), ownerId);
		ownerLastSeen.put(ownerId, System.currentTimeMillis());
		if (!ownerToAssignedName.containsKey(ownerId)) {
			assignName(ownerId, botName);
		}
	}

	public static synchronized void bindAndSyncSkin(MinecraftServer server, UUID ownerId, String botName, RandomSource random) {
		bind(ownerId, botName);
		getOrAssignColor(ownerId, random);
		syncColor(server, ownerId);
	}

	public static synchronized void queueSpawn(UUID ownerId, String name, Vec3 pos, double yaw, double pitch, ResourceKey<Level> dimension, GameType mode, boolean flying, int spawnTick) {
		pendingSpawns.put(ownerId, new PendingSpawn(name, pos, yaw, pitch, dimension, mode, flying, spawnTick));
	}

	public static synchronized void onLoggedIn(ServerPlayer player) {
		if (player instanceof EntityPlayerMPFake) {
			return;
		}
		if (ownerToBotName.containsKey(player.getUUID()) || ownerToAssignedName.containsKey(player.getUUID())) {
			ownerLastSeen.put(player.getUUID(), System.currentTimeMillis());
		}
		sendColorsTo(player);
	}

	public static synchronized void onLoggedOut(ServerPlayer player) {
		if (player instanceof EntityPlayerMPFake) {
			UUID ownerId = findOwnerByBotUuid(player.getUUID());
			if (ownerId != null) {
				ownerToLastLocation.put(ownerId, BotLocation.from(player));
				saveData();
			}
			unbindByBotUuid(player.getUUID());
			return;
		}

		if (ownerToBotName.get(player.getUUID()) == null) {
			return;
		}

		MinecraftServer server = player.level().getServer();
		if (isMultiplayer(server)) {
			ownerLastSeen.put(player.getUUID(), System.currentTimeMillis());
			return;
		}

		unbindOwner(player.getUUID());
		ServerPlayer bot = server.getPlayerList().getPlayer(BotSpawner.uuidForOwner(player.getUUID()));
		if (bot instanceof EntityPlayerMPFake fake) {
			fake.kill(Component.literal("Owner left"));
		}
	}

	public static synchronized void tick(MinecraftServer server) {
		processPendingSpawns(server);
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		int hours = BetterBotsSettings.botTimeout;
		if (hours <= 0 || ownerToBotName.isEmpty()) {
			return;
		}

		long now = System.currentTimeMillis();
		long timeoutMs = hours * 3_600_000L;
		List<UUID> expired = new ArrayList<>();
		for (UUID ownerId : ownerToBotName.keySet()) {
			if (server.getPlayerList().getPlayer(ownerId) != null) {
				ownerLastSeen.put(ownerId, now);
				continue;
			}
			long lastSeen = ownerLastSeen.getOrDefault(ownerId, now);
			if (now - lastSeen >= timeoutMs) {
				expired.add(ownerId);
			}
		}
		for (UUID ownerId : expired) {
			disconnectOwnerBot(server, ownerId, "Owner timed out");
		}
	}

	public static synchronized void disconnectAll(MinecraftServer server) {
		pendingSpawns.clear();
		if (server == null || server.getPlayerList() == null) {
			clearActive();
			return;
		}
		List<UUID> owners = List.copyOf(ownerToBotName.keySet());
		clearActive();
		for (UUID ownerId : owners) {
			ServerPlayer player = server.getPlayerList().getPlayer(BotSpawner.uuidForOwner(ownerId));
			if (player instanceof EntityPlayerMPFake fake) {
				fake.kill(Component.literal("Better Bots disabled"));
			}
		}
	}

	public static synchronized void load(MinecraftServer server) {
		namesPath = server.getWorldPath(LevelResource.ROOT).resolve(NAMES_FILE);
		ownerToAssignedName.clear();
		assignedNameToOwner.clear();
		ownerToLastLocation.clear();
		ownerToSpawns.clear();
		ownerToColor.clear();
		ownerToMask.clear();
		if (!Files.exists(namesPath)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(namesPath)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			if (root == null || !root.isJsonObject()) {
				return;
			}
			JsonObject object = root.getAsJsonObject();
			if (object.has("owners")) {
				loadOwners(GSON.fromJson(object.get("owners"), OWNER_MAP));
			} else {
				Map<String, String> stored = GSON.fromJson(object, STRING_MAP);
				if (stored == null) {
					return;
				}
				for (Map.Entry<String, String> entry : stored.entrySet()) {
					UUID ownerId = UUID.fromString(entry.getKey());
					String name = entry.getValue();
					if (name == null || name.isBlank()) {
						continue;
					}
					ownerToAssignedName.put(ownerId, name);
					assignedNameToOwner.put(BotNameGenerator.key(name), ownerId);
				}
			}
		} catch (IOException | IllegalArgumentException e) {
			BetterBots.LOGGER.warn("Failed to load bot data", e);
		}
	}

	public static synchronized void saveNames() {
		saveData();
	}

	private static void loadOwners(Map<String, OwnerRecord> owners) {
		if (owners == null) {
			return;
		}
		for (Map.Entry<String, OwnerRecord> entry : owners.entrySet()) {
			OwnerRecord record = entry.getValue();
			if (record == null) {
				continue;
			}
			UUID ownerId = UUID.fromString(entry.getKey());
			if (record.name != null && !record.name.isBlank()) {
				ownerToAssignedName.put(ownerId, record.name);
				assignedNameToOwner.put(BotNameGenerator.key(record.name), ownerId);
			}
			if (record.last != null) {
				ownerToLastLocation.put(ownerId, record.last);
			}
			if (record.color != null && BotSkins.isColor(record.color)) {
				ownerToColor.put(ownerId, BotSkins.normalize(record.color));
			}
			if (record.mask != null && BotMasks.isMask(record.mask)) {
				ownerToMask.put(ownerId, BotMasks.normalize(record.mask));
			}
			if (record.spawns != null && !record.spawns.isEmpty()) {
				Map<String, NamedSpawn> spawns = new LinkedHashMap<>();
				for (Map.Entry<String, BotLocation> spawn : record.spawns.entrySet()) {
					if (spawn.getValue() == null) {
						continue;
					}
					String mask = record.spawnMasks == null ? null : record.spawnMasks.get(spawn.getKey());
					if (mask != null && !BotMasks.isMask(mask)) {
						mask = null;
					} else if (mask != null) {
						mask = BotMasks.normalize(mask);
					}
					spawns.put(BotNameGenerator.key(spawn.getKey()), new NamedSpawn(spawn.getKey(), spawn.getValue(), mask));
				}
				if (!spawns.isEmpty()) {
					ownerToSpawns.put(ownerId, spawns);
				}
			}
		}
	}

	private static void saveData() {
		if (namesPath == null) {
			return;
		}
		Map<String, OwnerRecord> owners = new LinkedHashMap<>();
		for (UUID ownerId : allKnownOwners()) {
			OwnerRecord record = new OwnerRecord();
			record.name = ownerToAssignedName.get(ownerId);
			record.last = ownerToLastLocation.get(ownerId);
			record.color = ownerToColor.get(ownerId);
			record.mask = ownerToMask.get(ownerId);
			Map<String, NamedSpawn> spawns = ownerToSpawns.get(ownerId);
			if (spawns != null && !spawns.isEmpty()) {
				record.spawns = new LinkedHashMap<>();
				record.spawnMasks = new LinkedHashMap<>();
				for (NamedSpawn spawn : spawns.values()) {
					record.spawns.put(spawn.label(), spawn.location());
					if (spawn.mask() != null) {
						record.spawnMasks.put(spawn.label(), spawn.mask());
					}
				}
				if (record.spawnMasks.isEmpty()) {
					record.spawnMasks = null;
				}
			}
			owners.put(ownerId.toString(), record);
		}
		SaveFile saveFile = new SaveFile();
		saveFile.owners = owners;
		try {
			Files.createDirectories(namesPath.getParent());
			try (Writer writer = Files.newBufferedWriter(namesPath)) {
				GSON.toJson(saveFile, writer);
			}
		} catch (IOException e) {
			BetterBots.LOGGER.warn("Failed to save bot data", e);
		}
	}

	private static List<UUID> allKnownOwners() {
		List<UUID> owners = new ArrayList<>();
		owners.addAll(ownerToAssignedName.keySet());
		for (UUID ownerId : ownerToLastLocation.keySet()) {
			if (!owners.contains(ownerId)) {
				owners.add(ownerId);
			}
		}
		for (UUID ownerId : ownerToSpawns.keySet()) {
			if (!owners.contains(ownerId)) {
				owners.add(ownerId);
			}
		}
		for (UUID ownerId : ownerToColor.keySet()) {
			if (!owners.contains(ownerId)) {
				owners.add(ownerId);
			}
		}
		for (UUID ownerId : ownerToMask.keySet()) {
			if (!owners.contains(ownerId)) {
				owners.add(ownerId);
			}
		}
		return owners;
	}

	private static void processPendingSpawns(MinecraftServer server) {
		if (pendingSpawns.isEmpty()) {
			return;
		}
		int tick = server.getTickCount();
		List<UUID> ready = new ArrayList<>();
		for (Map.Entry<UUID, PendingSpawn> entry : pendingSpawns.entrySet()) {
			if (tick >= entry.getValue().spawnTick()) {
				ready.add(entry.getKey());
			}
		}
		for (UUID ownerId : ready) {
			PendingSpawn pending = pendingSpawns.remove(ownerId);
			if (pending == null) {
				continue;
			}
			boolean success = BotSpawner.spawn(
					server,
					ownerId,
					pending.name(),
					pending.pos(),
					pending.yaw(),
					pending.pitch(),
					pending.dimension(),
					pending.mode(),
					pending.flying()
			);
			if (success) {
				bindAndSyncSkin(server, ownerId, pending.name(), RandomSource.create());
			}
		}
	}

	private static void clearActive() {
		ownerToBotName.clear();
		botNameToOwner.clear();
		ownerLastSeen.clear();
		pendingSpawns.clear();
	}

	private static void disconnectOwnerBot(MinecraftServer server, UUID ownerId, String reason) {
		unbindOwner(ownerId);
		ServerPlayer bot = server.getPlayerList().getPlayer(BotSpawner.uuidForOwner(ownerId));
		if (bot instanceof EntityPlayerMPFake fake) {
			fake.kill(Component.literal(reason));
		}
	}

	private static boolean isMultiplayer(MinecraftServer server) {
		return server.isDedicatedServer() || server.isPublished();
	}

	private static void unbindOwner(UUID ownerId) {
		String name = ownerToBotName.remove(ownerId);
		if (name != null) {
			botNameToOwner.remove(BotNameGenerator.key(name));
		}
		ownerLastSeen.remove(ownerId);
	}

	private static void unbindByBotUuid(UUID botUuid) {
		UUID ownerId = findOwnerByBotUuid(botUuid);
		if (ownerId != null) {
			unbindOwner(ownerId);
		}
	}

	private static UUID findOwnerByBotUuid(UUID botUuid) {
		for (UUID ownerId : ownerToBotName.keySet()) {
			if (BotSpawner.uuidForOwner(ownerId).equals(botUuid)) {
				return ownerId;
			}
		}
		for (UUID ownerId : ownerToAssignedName.keySet()) {
			if (BotSpawner.uuidForOwner(ownerId).equals(botUuid)) {
				return ownerId;
			}
		}
		return null;
	}

	public record NamedSpawn(String label, BotLocation location, String mask) {
	}

	private static final TypeToken<Map<String, OwnerRecord>> OWNER_MAP = new TypeToken<>() {};

	private static final class SaveFile {
		Map<String, OwnerRecord> owners;
	}

	private static final class OwnerRecord {
		String name;
		BotLocation last;
		String color;
		String mask;
		Map<String, BotLocation> spawns;
		Map<String, String> spawnMasks;
	}

	private record PendingSpawn(
			String name,
			Vec3 pos,
			double yaw,
			double pitch,
			ResourceKey<Level> dimension,
			GameType mode,
			boolean flying,
			int spawnTick
	) {
	}
}
