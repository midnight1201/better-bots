package net.midnight.client.mixin;

import net.midnight.client.BotSkinTracker;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void betterBots$useAssetSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		PlayerSkin skin = BotSkinTracker.skin(((PlayerInfo) (Object) this).getProfile().id());
		if (skin != null) {
			cir.setReturnValue(skin);
		}
	}
}
