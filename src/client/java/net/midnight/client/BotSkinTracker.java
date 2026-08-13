package net.midnight.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.midnight.BetterBots;
import net.midnight.bot.BotMasks;
import net.midnight.bot.BotSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class BotSkinTracker {
	private static final int FACE_X = 8;
	private static final int FACE_Y = 8;
	private static final int FACE_SIZE = 8;

	private static final Map<UUID, String> colors = new HashMap<>();
	private static final Map<UUID, String> masks = new HashMap<>();
	private static final Map<String, PlayerSkin> skins = new HashMap<>();

	private BotSkinTracker() {
	}

	public static void setSkin(UUID botUuid, String color, String mask) {
		if (!BotSkins.isColor(color)) {
			return;
		}
		colors.put(botUuid, BotSkins.normalize(color));
		if (mask != null && BotMasks.isMask(mask)) {
			masks.put(botUuid, BotMasks.normalize(mask));
		} else {
			masks.remove(botUuid);
		}
	}

	public static PlayerSkin skin(UUID botUuid) {
		String color = colors.get(botUuid);
		if (color == null) {
			return null;
		}
		String mask = masks.get(botUuid);
		String key = mask == null ? color : color + "/" + mask + "/face";
		return skins.computeIfAbsent(key, ignored -> createSkin(color, mask));
	}

	private static PlayerSkin createSkin(String color, String mask) {
		Identifier texture = mask == null ? BotSkins.texture(color) : composite(color, mask);
		ClientAsset.Texture body = new ClientAsset.ResourceTexture(texture, texture);
		return new PlayerSkin(body, null, null, PlayerModelType.WIDE, true);
	}

	private static Identifier composite(String color, String mask) {
		Identifier id = BetterBots.id("dynamic/" + color + "_" + mask + "_face");
		NativeImage shirt = null;
		try {
			shirt = read(BotSkins.texture(color));
			if (shirt == null) {
				return BotSkins.texture(color);
			}
			NativeImage maskImage = read(BotMasks.texture(mask));
			if (maskImage != null) {
				stampFace(shirt, maskImage);
				maskImage.close();
			}
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "better-bots-skin", shirt));
			return id;
		} catch (Exception e) {
			if (shirt != null) {
				shirt.close();
			}
			BetterBots.LOGGER.warn("Failed to apply bot mask {}", mask, e);
			return BotSkins.texture(color);
		}
	}

	private static NativeImage read(Identifier id) throws IOException {
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(id);
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream stream = resource.get().open()) {
			return NativeImage.read(stream);
		}
	}

	private static void stampFace(NativeImage skin, NativeImage mask) {
		NativeImage face = mask;
		boolean scaled = false;
		if (mask.getWidth() != FACE_SIZE || mask.getHeight() != FACE_SIZE) {
			face = new NativeImage(FACE_SIZE, FACE_SIZE, false);
			mask.resizeSubRectTo(0, 0, mask.getWidth(), mask.getHeight(), face);
			scaled = true;
		}
		for (int y = 0; y < FACE_SIZE; y++) {
			for (int x = 0; x < FACE_SIZE; x++) {
				int pixel = face.getPixel(x, y);
				skin.setPixel(FACE_X + x, FACE_Y + y, pixel);
			}
		}
		if (scaled) {
			face.close();
		}
	}
}
