package dev.golfgti.client;

import dev.golfgti.client.render.ShopNpcModel;
import dev.golfgti.client.render.ShopNpcRenderer;
import dev.golfgti.village.Village;
import dev.golfgti.GolfGti;
import dev.golfgti.client.render.CarMesh;
import dev.golfgti.client.render.GolfRenderer;
import dev.golfgti.client.render.FxParticles;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.entity.VehicleSpec;
import dev.golfgti.net.CarImpactPayload;
import dev.golfgti.net.CarStatePayload;
import dev.golfgti.net.CrashFxPayload;
import dev.golfgti.net.OpenCustomsPayload;
import dev.golfgti.net.SmashPayload;
import dev.golfgti.net.CarActionPayload;
import dev.golfgti.client.render.SkidMarks;
import dev.golfgti.client.radio.RadioPlayer;
import dev.golfgti.client.render.CrashFx;
import dev.golfgti.client.render.DebrisRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

public class GolfGtiClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		for (VehicleSpec spec : VehicleSpec.all()) {
			EntityRendererRegistry.register(spec.type(), GolfRenderer::new);
		}
		EntityRendererRegistry.register(GolfGti.DEBRIS, DebrisRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(ShopNpcModel.DEALER, ShopNpcModel::dealer);
		EntityModelLayerRegistry.registerModelLayer(ShopNpcModel.MECHANIC, ShopNpcModel::mechanic);
		EntityRendererRegistry.register(Village.CAR_DEALER, context -> new ShopNpcRenderer<>(context, ShopNpcModel.DEALER, false, "car_dealer"));
		EntityRendererRegistry.register(Village.GARAGE_MECHANIC, context -> new ShopNpcRenderer<>(context, ShopNpcModel.MECHANIC, true, "garage_mechanic"));
		EntityRendererRegistry.register(dev.golfgti.village.GunShop.GUNSMITH, context -> new ShopNpcRenderer<>(context, ShopNpcModel.MECHANIC, true, "gunsmith"));
		for (net.minecraft.block.Block fitting : dev.golfgti.village.GunShop.BLOCKS) {
			net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(fitting, net.minecraft.client.render.RenderLayer.getCutout());
		}
		EntityModelLayerRegistry.registerModelLayer(ShopNpcModel.BARTENDER, ShopNpcModel::bartender);
		EntityModelLayerRegistry.registerModelLayer(dev.golfgti.client.render.LawmanModel.LAYER, dev.golfgti.client.render.LawmanModel::data);
		EntityRendererRegistry.register(dev.golfgti.crime.Law.GUARD, dev.golfgti.client.render.LawmanRenderer::new);
		EntityRendererRegistry.register(dev.golfgti.crime.Law.OFFICER, dev.golfgti.client.render.LawmanRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(dev.golfgti.client.render.DancerModel.LAYER, dev.golfgti.client.render.DancerModel::data);
		EntityRendererRegistry.register(Village.BARTENDER, context -> new ShopNpcRenderer<>(context, ShopNpcModel.BARTENDER, true, "bartender"));
		EntityRendererRegistry.register(Village.DANCER, dev.golfgti.client.render.DancerRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(dev.golfgti.client.render.PatronModel.LAYER, dev.golfgti.client.render.PatronModel::data);
		EntityRendererRegistry.register(Village.PATRON, dev.golfgti.client.render.PatronRenderer::new);
		EntityRendererRegistry.register(Village.STREETWALKER, dev.golfgti.client.render.DancerRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(dev.golfgti.client.render.CitizenModel.LAYER, dev.golfgti.client.render.CitizenModel::data);
		// Over the game's own: the people of the villages are people
		EntityRendererRegistry.register(net.minecraft.entity.EntityType.VILLAGER, dev.golfgti.client.render.CitizenRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenLockPayload.ID, (payload, context) -> context.client().setScreen(new LockScreen(payload.pos(), payload.mask())));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.LockStatePayload.ID, (payload, context) -> {
			if (context.client().currentScreen instanceof LockScreen lock) {
				lock.answer(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenInterrogationPayload.ID, (payload, context) -> context.client().setScreen(new InterrogationScreen(payload.villager(), payload.may())));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenHoldupPayload.ID, (payload, context) -> context.client().setScreen(new HoldupScreen(payload.villager(), payload.may())));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenCourtPayload.ID, (payload, context) -> context.client().setScreen(new CourtScreen(payload.villager(), payload.liking(), payload.state())));
		ClientTickEvents.END_CLIENT_TICK.register(dev.golfgti.client.render.LovePose::tick);
		ClientTickEvents.START_CLIENT_TICK.register(dev.golfgti.client.render.LovePose::early);
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenServicesPayload.ID, (payload, context) -> context.client().setScreen(new ServicesScreen(payload.walker())));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.InterludePayload.ID, (payload, context) -> Interlude.begin(payload.ticks()));
		ClientTickEvents.END_CLIENT_TICK.register(Interlude::tick);
		HudRenderCallback.EVENT.register(Interlude::render);
		IntimacyClient.register();
		ReliefClient.register();
		DirectClient.register();
		EntityRendererRegistry.register(GolfGti.HIT_PART, dev.golfgti.client.render.HitPartRenderer::new);
		EntityRendererRegistry.register(GolfGti.DYNAMITE_STICK, dev.golfgti.client.render.DynamiteRenderer::new);
		dev.golfgti.client.render.DynamiteRenderer.register();
		EntityRendererRegistry.register(GolfGti.MOLOTOV, dev.golfgti.client.render.MolotovRenderer::new);
		dev.golfgti.client.render.MolotovRenderer.register();
		dev.golfgti.client.render.ItemFx.register();
		dev.golfgti.client.render.BodyArmorRenderer.register();
		EntityRendererRegistry.register(dev.golfgti.entity.MachineryRegistry.CORPSE, dev.golfgti.client.render.CorpseRenderer::new);
		EntityRendererRegistry.register(dev.golfgti.entity.MachineryRegistry.CAR_TRAILER, dev.golfgti.client.render.TrailerRenderer::new);
		FxParticles.register();
		ClientPlayNetworking.registerGlobalReceiver(CrashFxPayload.ID, (payload, context) -> CrashFx.spawn(context.client().world, payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.CarShovePayload.ID, (payload, context) -> {
			if (context.client().world != null && context.client().world.getEntityById(payload.car()) instanceof GolfEntity car) {
				car.shoved(payload.dvx(), payload.dvz(), payload.spin());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(OpenCustomsPayload.ID, (payload, context) -> {
			if (context.client().world != null && context.client().world.getEntityById(payload.car()) instanceof dev.golfgti.tuning.Tunable car) {
				context.client().setScreen(new CustomsScreen(car));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenDealerPayload.ID, (payload, context) -> context.client().setScreen(new DealerScreen(payload.dealer())));
		ClientPlayNetworking.registerGlobalReceiver(dev.golfgti.net.OpenDancerChoicePayload.ID, (payload, context) -> context.client().setScreen(new DancerChoiceScreen(payload)));
		net.minecraft.client.render.block.entity.BlockEntityRendererFactories.register(dev.golfgti.village.Club.STAGE_LIGHT_ENTITY, dev.golfgti.client.render.StageLightRenderer::new);
		GolfEntity.clientScrape = CrashFx::scrape;
		GolfEntity.clientActionSender = action -> ClientPlayNetworking.send(new CarActionPayload(action));
		GolfEntity.clientSmashSender = pos -> ClientPlayNetworking.send(new SmashPayload(pos));
		GolfEntity.clientSkid = SkidMarks::mark;
		dev.golfgti.client.PlayClient.register();
		dev.golfgti.client.render.BloodSpots.register();
		dev.golfgti.client.render.BloodPrints.register();
		dev.golfgti.client.render.Ragdoll.register();
		dev.golfgti.client.render.DragRope.register();
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			helper.register(woundLayer(renderer));
			if (type == net.minecraft.entity.EntityType.VILLAGER || type == Village.DANCER || type == Village.STREETWALKER) {
				helper.register(markLayer(renderer, type != net.minecraft.entity.EntityType.VILLAGER));
			}
			if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer player) {
				helper.register(new dev.golfgti.client.render.BarePlayerLayer(player));
				helper.register(new dev.golfgti.client.render.BloodLayer(player));
				helper.register(new dev.golfgti.client.render.KnucklesModel(player));
			}
		});
		for (net.minecraft.item.Item weapon : new net.minecraft.item.Item[] {GolfGti.MACHETE, GolfGti.FIRE_AXE, GolfGti.SLEDGEHAMMER, GolfGti.BRASS_KNUCKLES}) {
			net.minecraft.client.item.ModelPredicateProviderRegistry.register(weapon, GolfGti.id("bloody"),
					(stack, world, entity, seed) -> dev.golfgti.combat.WeaponItem.bloody(stack) ? 1f : 0f);
		}
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(GolfGti.FUEL_SPILL, net.minecraft.client.render.RenderLayer.getTranslucent());
		SkidMarks.register();
		dev.golfgti.client.render.LampGlow.register();

		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return GolfGti.id("car_mesh");
			}

			@Override
			public void reload(ResourceManager manager) {
				CarMesh.load(manager);
				dev.golfgti.client.render.FaceLayer.reload();
			}
		});

		GolfEntity.clientStateSender = car -> {
			int flags = (car.hasDriveFlag(GolfEntity.D_BRAKE) ? GolfEntity.D_BRAKE : 0)
					| (car.hasDriveFlag(GolfEntity.D_SKID) ? GolfEntity.D_SKID : 0)
					| (car.hasDriveFlag(GolfEntity.D_WHEELSPIN) ? GolfEntity.D_WHEELSPIN : 0);
			ClientPlayNetworking.send(new CarStatePayload(car.getGear(), car.getRpm(), car.getSpeed(), car.getSteer(), car.getThrottle(), flags, car.getRoll(), car.getTumblePitch(), car.getBog()));
		};

		GolfEntity.clientImpactSender = (forward, lateral, vertical, roof, struck) -> ClientPlayNetworking.send(new CarImpactPayload(forward, lateral, vertical, roof, struck));
		DriverControls.register();
		QualityClient.register();
		RadioPlayer.register();
		ClientTickEvents.START_CLIENT_TICK.register(GearLever::tick);
		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> GearLever.claimsAttack() || Swordplay.claimsAttack(player, clickCount) || Gunplay.claimsAttack(player, clickCount));
		Gunplay.register();
		ClientTickEvents.END_CLIENT_TICK.register(Gunplay::tick);
		ClientTickEvents.START_CLIENT_TICK.register(DriverControls::tick);
		ClientTickEvents.END_CLIENT_TICK.register(CarSounds::tick);
		ClientTickEvents.END_CLIENT_TICK.register(Swordplay::tick);
		ClientTickEvents.END_CLIENT_TICK.register(RainCars::tick);
		ClientTickEvents.END_CLIENT_TICK.register(CabinAcoustics::listen);
		ClientTickEvents.END_CLIENT_TICK.register(ClubSound::tick);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			CarSounds.clear();
			ClubSound.stop();
			dev.golfgti.client.render.MirrorRenderer.release();
		});
		HudRenderCallback.EVENT.register(DashHud::render);
		HudRenderCallback.EVENT.register(Swordplay::render);
	}

	/** Collar, marks and words on villagers and dancers. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static net.minecraft.client.render.entity.feature.FeatureRenderer markLayer(net.minecraft.client.render.entity.LivingEntityRenderer<?, ?> renderer, boolean dancer) {
		return new dev.golfgti.client.render.MarkLayer(renderer, dancer);
	}

	/** Every creature shows where it has been shot, whatever its renderer and its model are. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static net.minecraft.client.render.entity.feature.FeatureRenderer woundLayer(net.minecraft.client.render.entity.LivingEntityRenderer<?, ?> renderer) {
		return new dev.golfgti.client.render.WoundLayer(renderer);
	}
}
