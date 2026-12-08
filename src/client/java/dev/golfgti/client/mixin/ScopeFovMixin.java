package dev.golfgti.client.mixin;

import dev.golfgti.client.Gunplay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The eye at a rifle's telescope sees a narrow field, as it does at a spyglass. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class ScopeFovMixin {
	@Inject(method = "getFovMultiplier", at = @At("HEAD"), cancellable = true)
	private void golfgti$scope(CallbackInfoReturnable<Float> cir) {
		if ((Object) this == MinecraftClient.getInstance().player) {
			float zoom = Gunplay.zoom();
			if (zoom < 1f) {
				cir.setReturnValue(zoom);
			}
		}
	}
}
