package dev.golfgti.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.world.World;

/**
 * A villager is 1.95 high, and a carpet lifts whoever stands on it by a sixteenth: 2.0125, which does not go under a lintel two
 * blocks above the floor. So a carpet laid up to a door, as the mod's own buildings had it and as players lay them, shut the
 * villagers out or in. They are 1.9 high here, a player's width under the lintel on a carpet, and nothing else about them changes.
 */
@Mixin(VillagerEntity.class)
public abstract class VillagerEntityMixin extends MerchantEntity {
	private static final float HEIGHT = 1.9f / 1.95f;

	protected VillagerEntityMixin(EntityType<? extends MerchantEntity> type, World world) {
		super(type, world);
	}

	@Override
	public EntityDimensions getBaseDimensions(EntityPose pose) {
		EntityDimensions dimensions = super.getBaseDimensions(pose);
		return pose == EntityPose.SLEEPING ? dimensions : dimensions.scaled(1f, HEIGHT);
	}

	/** The size an entity is given when it is made is its type's: it is worked out again, now that this is in the way. */
	@Inject(method = "<init>(Lnet/minecraft/entity/EntityType;Lnet/minecraft/world/World;Lnet/minecraft/village/VillagerType;)V", at = @At("TAIL"))
	private void golfgti$ownHeight(CallbackInfo ci) {
		calculateDimensions();
	}
}
