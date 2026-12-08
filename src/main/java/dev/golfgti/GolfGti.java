package dev.golfgti;

import dev.golfgti.block.CustomsSignBlock;
import dev.golfgti.block.CustomsWorkbenchBlock;
import dev.golfgti.block.FuelPumpBlock;
import dev.golfgti.block.HeadlightGlowBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.sound.BlockSoundGroup;
import dev.golfgti.entity.DebrisEntity;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.entity.HitPartEntity;
import dev.golfgti.entity.MachineryRegistry;
import dev.golfgti.entity.VehicleSpec;
import dev.golfgti.item.GolfItem;
import dev.golfgti.net.CarActionPayload;
import dev.golfgti.net.CarImpactPayload;
import dev.golfgti.net.CarStatePayload;
import dev.golfgti.net.CrashFxPayload;
import dev.golfgti.net.RadioPayload;
import dev.golfgti.net.SmashPayload;
import dev.golfgti.net.TrackChunkPayload;
import dev.golfgti.net.TrackRequestPayload;
import dev.golfgti.net.OpenCustomsPayload;
import dev.golfgti.net.TunePayload;
import dev.golfgti.tuning.Customs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class GolfGti implements ModInitializer {
	public static final String MOD_ID = "golfgti";

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	public static final EntityType<GolfEntity> GOLF = Registry.register(Registries.ENTITY_TYPE, id("golf_gti"),
			EntityType.Builder.<GolfEntity>create(GolfEntity::new, SpawnGroup.MISC)
					.dimensions(1.9f, 1.6f)
					.maxTrackingRange(10)
					.trackingTickInterval(2)
					.build("golf_gti"));

	/** A panel or wheel torn off a car in a crash. */
	public static final EntityType<DebrisEntity> DEBRIS = Registry.register(Registries.ENTITY_TYPE, id("debris"),
			EntityType.Builder.<DebrisEntity>create(DebrisEntity::new, SpawnGroup.MISC)
					.dimensions(0.7f, 0.4f)
					.maxTrackingRange(8)
					.trackingTickInterval(2)
					.build("debris"));

	/** A stick of dynamite thrown, its fuse burning. */
	public static final EntityType<dev.golfgti.entity.DynamiteEntity> DYNAMITE_STICK = Registry.register(Registries.ENTITY_TYPE, id("dynamite"),
			EntityType.Builder.<dev.golfgti.entity.DynamiteEntity>create(dev.golfgti.entity.DynamiteEntity::new, SpawnGroup.MISC)
					.dimensions(0.25f, 0.25f)
					.maxTrackingRange(8)
					.trackingTickInterval(2)
					.build("dynamite"));

	/** A Molotov cocktail thrown. */
	public static final EntityType<dev.golfgti.entity.MolotovEntity> MOLOTOV = Registry.register(Registries.ENTITY_TYPE, id("molotov"),
			EntityType.Builder.<dev.golfgti.entity.MolotovEntity>create(dev.golfgti.entity.MolotovEntity::new, SpawnGroup.MISC)
					.dimensions(0.25f, 0.25f)
					.maxTrackingRange(8)
					.trackingTickInterval(2)
					.build("molotov"));

	/** One cell of a long vehicle's hit area. */
	public static final EntityType<HitPartEntity> HIT_PART = Registry.register(Registries.ENTITY_TYPE, id("hit_part"),
			EntityType.Builder.<HitPartEntity>create(HitPartEntity::new, SpawnGroup.MISC)
					.dimensions(1f, 1f)
					.maxTrackingRange(10)
					.trackingTickInterval(20)
					.disableSummon()
					.makeFireImmune()
					.build("hit_part"));

	public static final Block HEADLIGHT_GLOW = Registry.register(Registries.BLOCK, id("headlight_glow"),
			new HeadlightGlowBlock(AbstractBlock.Settings.create()
					.replaceable()
					.noCollision()
					.dropsNothing()
					.nonOpaque()
					.noBlockBreakParticles()
					.pistonBehavior(PistonBehavior.DESTROY)
					.luminance(state -> 15)));

	public static final Item GOLF_ITEM = Registry.register(Registries.ITEM, id("golf_gti"), new GolfItem(VehicleSpec.GOLF, new Item.Settings().maxCount(1)));
	/** The rest of the fleet: the items that park them, in the order of data/golfgti/fleet.json. */
	public static final List<Item> FLEET_ITEMS = registerFleet();
	/** Fuel poured out or leaked: a film on the ground that fire runs along. */
	public static final Block FUEL_SPILL = Registry.register(Registries.BLOCK, id("fuel_spill"),
			new dev.golfgti.block.FuelSpillBlock(AbstractBlock.Settings.create()
					.replaceable()
					.noCollision()
					.dropsNothing()
					.nonOpaque()
					.breakInstantly()
					.ticksRandomly()
					.pistonBehavior(PistonBehavior.DESTROY)));
	/** A puddle made by someone relieving himself in the open: dries up, and rain washes it away. */
	public static final Block URINE_PUDDLE = Registry.register(Registries.BLOCK, id("urine_puddle"),
			new dev.golfgti.block.UrinePuddleBlock(AbstractBlock.Settings.create()
					.replaceable()
					.noCollision()
					.dropsNothing()
					.nonOpaque()
					.breakInstantly()
					.ticksRandomly()
					.pistonBehavior(PistonBehavior.DESTROY)));
	public static final Item FUEL_CANISTER = Registry.register(Registries.ITEM, id("fuel_canister"), new dev.golfgti.item.FuelCanisterItem(new Item.Settings().maxCount(16)));
	/** Weapons that are swung with the view: see {@link dev.golfgti.combat.Melee}. */
	public static final Item MACHETE = Registry.register(Registries.ITEM, id("machete"), new dev.golfgti.combat.WeaponItem(dev.golfgti.combat.WeaponItem.Kind.MACHETE));
	public static final Item FIRE_AXE = Registry.register(Registries.ITEM, id("fire_axe"), new dev.golfgti.combat.WeaponItem(dev.golfgti.combat.WeaponItem.Kind.FIRE_AXE));
	public static final Item SLEDGEHAMMER = Registry.register(Registries.ITEM, id("sledgehammer"), new dev.golfgti.combat.WeaponItem(dev.golfgti.combat.WeaponItem.Kind.SLEDGEHAMMER));
	public static final Item BRASS_KNUCKLES = Registry.register(Registries.ITEM, id("brass_knuckles"), new dev.golfgti.combat.WeaponItem(dev.golfgti.combat.WeaponItem.Kind.BRASS_KNUCKLES));
	public static final Item BANDAGE = Registry.register(Registries.ITEM, id("bandage"), new dev.golfgti.combat.DressingItem(false, new Item.Settings().maxCount(16)));
	public static final Item TOURNIQUET = Registry.register(Registries.ITEM, id("tourniquet"), new dev.golfgti.combat.DressingItem(true, new Item.Settings().maxCount(4)));
	public static final Item SHOTGUN = Registry.register(Registries.ITEM, id("shotgun"), new dev.golfgti.combat.ShotgunItem());
	public static final Item BUCKSHOT_SHELL = Registry.register(Registries.ITEM, id("buckshot_shell"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.BUCKSHOT));
	public static final Item SLUG_SHELL = Registry.register(Registries.ITEM, id("slug_shell"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.SLUG));
	public static final Item REVOLVER = Registry.register(Registries.ITEM, id("revolver"), new dev.golfgti.combat.RevolverItem());
	public static final Item REVOLVER_ROUND = Registry.register(Registries.ITEM, id("revolver_round"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.MAGNUM));
	public static final Item ROUND_9MM = Registry.register(Registries.ITEM, id("round_9mm"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.NINE, 64));
	public static final Item ROUND_556 = Registry.register(Registries.ITEM, id("round_556"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.FIVE_FIVE_SIX, 64));
	public static final Item ROUND_762 = Registry.register(Registries.ITEM, id("round_762"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.SEVEN_SIX_TWO, 64));
	public static final Item ROUND_308 = Registry.register(Registries.ITEM, id("round_308"), new dev.golfgti.combat.ShellItem(dev.golfgti.combat.Shotgun.Shell.THREE_OH_EIGHT, 25));
	public static final Item PISTOL = Registry.register(Registries.ITEM, id("pistol"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.PISTOL));
	public static final Item SMG = Registry.register(Registries.ITEM, id("smg"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.SMG));
	public static final Item CARBINE = Registry.register(Registries.ITEM, id("carbine"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.CARBINE));
	public static final Item ASSAULT_RIFLE = Registry.register(Registries.ITEM, id("assault_rifle"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.ASSAULT_RIFLE));
	public static final Item SNIPER_RIFLE = Registry.register(Registries.ITEM, id("sniper_rifle"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.SNIPER_RIFLE));
	public static final Item SAWN_OFF_SHOTGUN = Registry.register(Registries.ITEM, id("sawn_off_shotgun"), new dev.golfgti.combat.FirearmItem(dev.golfgti.combat.Firearm.Kind.SAWN_OFF));
	/** The guns of {@link dev.golfgti.combat.Firearm}, each by its kind. */
	public static final java.util.Map<dev.golfgti.combat.Firearm.Kind, Item> FIREARMS = firearms();

	private static java.util.Map<dev.golfgti.combat.Firearm.Kind, Item> firearms() {
		java.util.Map<dev.golfgti.combat.Firearm.Kind, Item> made = new java.util.EnumMap<>(dev.golfgti.combat.Firearm.Kind.class);
		made.put(dev.golfgti.combat.Firearm.Kind.PISTOL, PISTOL);
		made.put(dev.golfgti.combat.Firearm.Kind.SMG, SMG);
		made.put(dev.golfgti.combat.Firearm.Kind.CARBINE, CARBINE);
		made.put(dev.golfgti.combat.Firearm.Kind.ASSAULT_RIFLE, ASSAULT_RIFLE);
		made.put(dev.golfgti.combat.Firearm.Kind.SNIPER_RIFLE, SNIPER_RIFLE);
		made.put(dev.golfgti.combat.Firearm.Kind.SAWN_OFF, SAWN_OFF_SHOTGUN);
		return made;
	}
	public static final Item MOLOTOV_ITEM = Registry.register(Registries.ITEM, id("molotov"), new dev.golfgti.combat.MolotovItem());
	public static final Item LIGHTER = Registry.register(Registries.ITEM, id("lighter"), new dev.golfgti.item.LighterItem(new Item.Settings().maxCount(1)));
	public static final Item DYNAMITE = Registry.register(Registries.ITEM, id("dynamite"), new dev.golfgti.combat.DynamiteItem());
	/** Cut to a car by using it on one; after that it locks and unlocks that car. */
	public static final Item COLLAR = Registry.register(Registries.ITEM, id("collar"), new dev.golfgti.item.CollarItem(new Item.Settings().maxCount(16)));
	public static final Item LEASH = Registry.register(Registries.ITEM, id("leash"), new dev.golfgti.item.LeashItem(new Item.Settings().maxCount(1)));
	public static final Item CAR_KEY = Registry.register(Registries.ITEM, id("car_key"), new Item(new Item.Settings().maxCount(1)));
	public static final Item OWNERS_MANUAL = Registry.register(Registries.ITEM, id("owners_manual"), new dev.golfgti.item.ManualItem(new Item.Settings().maxCount(1)));
	public static final Item SPARE_WHEEL = Registry.register(Registries.ITEM, id("spare_wheel"), new Item(new Item.Settings().maxCount(4)));
	public static final Item TYRE_SET = Registry.register(Registries.ITEM, id("tyre_set"), new Item(new Item.Settings().maxCount(4)));
	public static final Item BRAKE_PADS = Registry.register(Registries.ITEM, id("brake_pads"), new Item(new Item.Settings().maxCount(16)));
	public static final Item COOLANT = Registry.register(Registries.ITEM, id("coolant"), new Item(new Item.Settings().maxCount(16)));
	public static final Block FUEL_PUMP = Registry.register(Registries.BLOCK, id("fuel_pump"),
			new FuelPumpBlock(AbstractBlock.Settings.create().strength(3.5f).requiresTool().nonOpaque().sounds(BlockSoundGroup.METAL)));
	public static final Item FUEL_PUMP_ITEM = Registry.register(Registries.ITEM, id("fuel_pump"), new BlockItem(FUEL_PUMP, new Item.Settings()));

	/** The customs workshop: the tool chest that takes the orders, the floor of its bay and the sign over the door. */
	public static final Block CUSTOMS_WORKBENCH = Registry.register(Registries.BLOCK, id("customs_workbench"),
			new CustomsWorkbenchBlock(AbstractBlock.Settings.create().strength(3.5f).requiresTool().nonOpaque().sounds(BlockSoundGroup.METAL)));
	public static final Item CUSTOMS_WORKBENCH_ITEM = Registry.register(Registries.ITEM, id("customs_workbench"), new BlockItem(CUSTOMS_WORKBENCH, new Item.Settings()));
	public static final Block CUSTOMS_FLOOR = Registry.register(Registries.BLOCK, id("customs_floor"),
			new Block(AbstractBlock.Settings.create().strength(2.5f, 6f).requiresTool().sounds(BlockSoundGroup.NETHERITE)));
	public static final Item CUSTOMS_FLOOR_ITEM = Registry.register(Registries.ITEM, id("customs_floor"), new BlockItem(CUSTOMS_FLOOR, new Item.Settings()));
	/** Laid across a track: a vehicle that crosses it starts its lap, and finishes the one it was on. */
	public static final Block TIMING_LINE = Registry.register(Registries.BLOCK, id("timing_line"),
			new Block(AbstractBlock.Settings.create().strength(1.8f).requiresTool().sounds(BlockSoundGroup.STONE)));
	public static final Item TIMING_LINE_ITEM = Registry.register(Registries.ITEM, id("timing_line"), new BlockItem(TIMING_LINE, new Item.Settings()));
	/** Laid across a track part of the way round: gives a split time, and shows that the lap was driven in full. */
	public static final Block TIMING_SECTOR = Registry.register(Registries.BLOCK, id("timing_sector"),
			new Block(AbstractBlock.Settings.create().strength(1.8f).requiresTool().sounds(BlockSoundGroup.STONE)));
	public static final Item TIMING_SECTOR_ITEM = Registry.register(Registries.ITEM, id("timing_sector"), new BlockItem(TIMING_SECTOR, new Item.Settings()));
	/** The start of a rally stage: a car that stops on it is counted down and sent off against the clock. */
	public static final Block STAGE_START = Registry.register(Registries.BLOCK, id("stage_start"),
			new Block(AbstractBlock.Settings.create().strength(1.8f).requiresTool().sounds(BlockSoundGroup.STONE)));
	public static final Item STAGE_START_ITEM = Registry.register(Registries.ITEM, id("stage_start"), new BlockItem(STAGE_START, new Item.Settings()));
	/** The flying finish of a rally stage: crossing it stops the clock. */
	public static final Block STAGE_FINISH = Registry.register(Registries.BLOCK, id("stage_finish"),
			new Block(AbstractBlock.Settings.create().strength(1.8f).requiresTool().sounds(BlockSoundGroup.STONE)));
	public static final Item STAGE_FINISH_ITEM = Registry.register(Registries.ITEM, id("stage_finish"), new BlockItem(STAGE_FINISH, new Item.Settings()));
	public static final Block CUSTOMS_SIGN = Registry.register(Registries.BLOCK, id("customs_sign"),
			new CustomsSignBlock(AbstractBlock.Settings.create().strength(1.0f).nonOpaque().noCollision().luminance(state -> 13).sounds(BlockSoundGroup.GLASS)));
	public static final Item CUSTOMS_SIGN_ITEM = Registry.register(Registries.ITEM, id("customs_sign"), new BlockItem(CUSTOMS_SIGN, new Item.Settings()));

	public static final SoundEvent ENGINE_LOW = sound("engine_low");
	public static final SoundEvent ENGINE_HIGH = sound("engine_high");
	public static final SoundEvent ENGINE_LOW_IN = sound("engine_low_in");
	public static final SoundEvent ENGINE_HIGH_IN = sound("engine_high_in");
	public static final SoundEvent STARTER = sound("starter");
	public static final SoundEvent HORN = sound("horn");
	public static final SoundEvent SIREN = sound("siren");
	public static final SoundEvent SIREN_YELP = sound("siren_yelp");
	public static final SoundEvent BLINKER_ON = sound("blinker_on");
	public static final SoundEvent BLINKER_OFF = sound("blinker_off");
	public static final SoundEvent SKID = sound("skid");
	public static final SoundEvent CRASH = sound("crash");
	public static final SoundEvent SHIFT = sound("shift");
	public static final SoundEvent DOOR = sound("door");
	public static final SoundEvent SWITCH = sound("switch");
	public static final SoundEvent STALL = sound("stall");
	public static final SoundEvent GRIND = sound("grind");
	public static final SoundEvent BELT = sound("belt");
	public static final SoundEvent SCRAPE = sound("scrape");
	public static final SoundEvent BURST = sound("burst");
	public static final SoundEvent BODY_HIT = sound("body_hit");
	public static final SoundEvent SHOTGUN_FIRE = sound("shotgun_fire");
	public static final SoundEvent SHOTGUN_RACK = sound("shotgun_rack");
	public static final SoundEvent SHOTGUN_LOAD = sound("shotgun_load");
	public static final SoundEvent SHOTGUN_DRY = sound("shotgun_dry");
	public static final SoundEvent SHELL_DROP = sound("shell_drop");
	public static final SoundEvent REVOLVER_FIRE = sound("revolver_fire");
	public static final SoundEvent PISTOL_FIRE = sound("pistol_fire");
	public static final SoundEvent SMG_FIRE = sound("smg_fire");
	public static final SoundEvent RIFLE_FIRE = sound("rifle_fire");
	public static final SoundEvent RIFLE_HEAVY_FIRE = sound("rifle_heavy_fire");
	public static final SoundEvent SNIPER_FIRE = sound("sniper_fire");
	public static final SoundEvent GUN_MAG = sound("gun_mag");
	public static final SoundEvent RIFLE_BOLT = sound("rifle_bolt");
	public static final SoundEvent DYNAMITE_FUSE = sound("dynamite_fuse");
	public static final SoundEvent SHOT_IMPACT = sound("shot_impact");
	public static final SoundEvent BODY_CRUSH = sound("body_crush");
	public static final SoundEvent GORE_SPLAT = sound("gore_splat");
	public static final SoundEvent MELEE_SWING_LIGHT = sound("melee_swing_light");
	public static final SoundEvent MELEE_SWING_HEAVY = sound("melee_swing_heavy");
	public static final SoundEvent MELEE_CUT = sound("melee_cut");
	public static final SoundEvent MELEE_STAB = sound("melee_stab");
	public static final SoundEvent MELEE_BLUNT = sound("melee_blunt");
	public static final SoundEvent MELEE_CLANG = sound("melee_clang");
	public static final SoundEvent MELEE_ARMOR_THUD = sound("melee_armor_thud");
	public static final SoundEvent MELEE_PARRY = sound("melee_parry");
	public static final SoundEvent BONE_SNAP = sound("bone_snap");
	public static final SoundEvent BANDAGE_WRAP = sound("bandage_wrap");
	public static final SoundEvent TOURNIQUET_TIGHTEN = sound("tourniquet_tighten");
	public static final SoundEvent MATCH_STRIKE = sound("match_strike");
	public static final SoundEvent DYNAMITE_THROW = sound("dynamite_throw");
	public static final SoundEvent CHAMPAGNE_POP = sound("champagne_pop");
	public static final SoundEvent STAGE_SWITCH = sound("stage_switch");
	public static final SoundEvent SPEAKER_ON = sound("speaker_on");
	public static final SoundEvent SPEAKER_OFF = sound("speaker_off");
	public static final SoundEvent WIND = sound("wind");
	public static final SoundEvent GRAVEL = sound("gravel");
	public static final SoundEvent CABIN = sound("cabin");
	/** Carrier for the head unit: the audio itself is streamed from the listener's own track files. */
	public static final SoundEvent RADIO = sound("radio");

	public static final SoundEvent CUSTOMS_OPEN = sound("customs_open");
	public static final SoundEvent CUSTOMS_CLOSE = sound("customs_close");
	public static final SoundEvent CUSTOMS_NAV = sound("customs_nav");
	public static final SoundEvent CUSTOMS_SELECT = sound("customs_select");
	public static final SoundEvent CUSTOMS_BACK = sound("customs_back");
	public static final SoundEvent CUSTOMS_BUY = sound("customs_buy");
	public static final SoundEvent CUSTOMS_DENY = sound("customs_deny");
	public static final SoundEvent CUSTOMS_SPRAY = sound("customs_spray");
	public static final SoundEvent CUSTOMS_WRENCH = sound("customs_wrench");
	public static final SoundEvent CUSTOMS_RATCHET = sound("customs_ratchet");
	public static final SoundEvent CUSTOMS_WELD = sound("customs_weld");
	public static final SoundEvent CUSTOMS_LIFT = sound("customs_lift");
	public static final SoundEvent CUSTOMS_DYNO = sound("customs_dyno");
	public static final SoundEvent CUSTOMS_NEON = sound("customs_neon");
	public static final SoundEvent CUSTOMS_AMBIENCE = sound("customs_ambience");
	public static final SoundEvent TURBO_SPOOL = sound("turbo_spool");
	public static final SoundEvent TURBO_BLOWOFF = sound("turbo_blowoff");
	public static final SoundEvent EXHAUST_POP = sound("exhaust_pop");
	public static final SoundEvent HORN_SPORT = sound("horn_sport");
	public static final SoundEvent HORN_TRUCK = sound("horn_truck");
	public static final SoundEvent HORN_CLASSIC = sound("horn_classic");
	public static final SoundEvent AIR_BRAKE = sound("air_brake");
	public static final SoundEvent LOVE_KISS = sound("love_kiss");
	public static final SoundEvent TOY_BUZZ = sound("toy_buzz");
	public static final SoundEvent LOVE_BREATH = sound("love_breath");
	public static final SoundEvent LOVE_MOAN_F = sound("love_moan_f");
	public static final SoundEvent LOVE_MOAN_M = sound("love_moan_m");
	public static final SoundEvent BED_CREAK = sound("bed_creak");

	public static final SimpleParticleType EXHAUST = Registry.register(Registries.PARTICLE_TYPE, id("exhaust"), FabricParticleTypes.simple());
	public static final SimpleParticleType TIRE_SMOKE = Registry.register(Registries.PARTICLE_TYPE, id("tire_smoke"), FabricParticleTypes.simple());

	/** Shards of metal and glass and sparks; only ever spawned by the client's crash effects. */
	public static final SimpleParticleType SHARD = Registry.register(Registries.PARTICLE_TYPE, id("shard"), FabricParticleTypes.simple());
	public static final SimpleParticleType GLASS = particle("glass");
	public static final SimpleParticleType SPARK = particle("spark");
	public static final SimpleParticleType SMOKE_DARK = particle("smoke_dark");
	public static final SimpleParticleType STEAM = particle("steam");
	public static final SimpleParticleType DUST = particle("dust");
	public static final SimpleParticleType MIST = particle("mist");
	public static final SimpleParticleType DROPLET = particle("droplet");
	/** A drop of blood; where it lands, the client leaves a spot. */
	public static final SimpleParticleType BLOOD = particle("blood");
	public static final SimpleParticleType MUD = particle("mud");
	public static final SimpleParticleType FLAME = particle("flame");
	public static final SimpleParticleType BACKFIRE = particle("backfire");
	public static final SimpleParticleType FIREBALL = particle("fireball");
	public static final SimpleParticleType FLASH = particle("flash");
	public static final SimpleParticleType WISP = particle("wisp");
	public static final SimpleParticleType FIZZ = particle("fizz");
	public static final SimpleParticleType FIBRE = particle("fibre");
	/** Droplets thrown on a body in the acts of love: a yellow stream, and white spurts. */
	public static final SimpleParticleType STREAM = particle("stream");
	public static final SimpleParticleType SPURT = particle("spurt");

	private static SimpleParticleType particle(String name) {
		return Registry.register(Registries.PARTICLE_TYPE, id(name), FabricParticleTypes.simple());
	}

	public static final RegistryKey<DamageType> RUN_OVER = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("run_over"));
	public static final RegistryKey<DamageType> BLEEDING = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("bleeding"));
	public static final RegistryKey<DamageType> DRAGGED = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("dragged"));
	public static final RegistryKey<DamageType> SHOT = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("shot"));

	public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, id("main"), FabricItemGroup.builder()
			.displayName(Text.translatable("itemGroup.golfgti.main"))
			.icon(() -> new ItemStack(GOLF_ITEM))
			.entries((context, entries) -> {
				entries.add(GOLF_ITEM);
				FLEET_ITEMS.forEach(entries::add);
				entries.add(FUEL_CANISTER);
				entries.add(FUEL_PUMP_ITEM);
				entries.add(CUSTOMS_WORKBENCH_ITEM);
				entries.add(CUSTOMS_FLOOR_ITEM);
				entries.add(CUSTOMS_SIGN_ITEM);
				dev.golfgti.village.Village.ITEMS.forEach(entries::add);
				entries.add(TIMING_LINE_ITEM);
				entries.add(TIMING_SECTOR_ITEM);
				entries.add(STAGE_START_ITEM);
				entries.add(STAGE_FINISH_ITEM);
				entries.add(CAR_KEY);
				entries.add(COLLAR);
				entries.add(LEASH);
				entries.add(dev.golfgti.crime.Crime.ROPE);
				entries.add(dev.golfgti.crime.Crime.RANSOM_NOTE);
				entries.add(dev.golfgti.crime.Crime.LEDGER);
				entries.add(dev.golfgti.crime.Crime.PLACARD);
				entries.add(dev.golfgti.crime.Crime.INTERROGATION_CHAIR_ITEM);
				entries.add(dev.golfgti.crime.Bank.SAFE_ITEM);
				entries.add(dev.golfgti.crime.Bank.TELLER_WINDOW_ITEM);
				entries.add(dev.golfgti.crime.Bank.DEPOSIT_BOXES_ITEM);
				entries.add(dev.golfgti.crime.Bank.SIGN_ITEM);
				entries.add(dev.golfgti.crime.Bank.LOCKPICK);
				entries.add(dev.golfgti.crime.Law.GUARD_SPAWN_EGG);
				entries.add(dev.golfgti.crime.Law.OFFICER_SPAWN_EGG);
				entries.add(OWNERS_MANUAL);
				entries.add(SPARE_WHEEL);
				entries.add(TYRE_SET);
				entries.add(BRAKE_PADS);
				entries.add(COOLANT);
				entries.add(MachineryRegistry.TOW_ROPE);
				entries.add(MachineryRegistry.TRAILER_ITEM);
				entries.add(MACHETE);
				entries.add(FIRE_AXE);
				entries.add(SLEDGEHAMMER);
				entries.add(BRASS_KNUCKLES);
				entries.add(dev.golfgti.combat.BodyArmor.PLATE_CARRIER);
				entries.add(dev.golfgti.combat.BodyArmor.BALLISTIC_HELMET);
				entries.add(BANDAGE);
				entries.add(TOURNIQUET);
				entries.add(SHOTGUN);
				entries.add(BUCKSHOT_SHELL);
				entries.add(SLUG_SHELL);
				entries.add(REVOLVER);
				entries.add(REVOLVER_ROUND);
				FIREARMS.values().forEach(entries::add);
				entries.add(ROUND_9MM);
				entries.add(ROUND_556);
				entries.add(ROUND_762);
				entries.add(ROUND_308);
				entries.add(DYNAMITE);
				entries.add(MOLOTOV_ITEM);
				entries.add(LIGHTER);
			})
			.build());

	private static List<Item> registerFleet() {
		VehicleSpec.GOLF.bind(GOLF, GOLF_ITEM);
		List<Item> items = new ArrayList<>();
		for (VehicleSpec spec : VehicleSpec.all()) {
			if (spec == VehicleSpec.GOLF) {
				continue;
			}
			EntityType<GolfEntity> type = Registry.register(Registries.ENTITY_TYPE, id(spec.id),
					EntityType.Builder.<GolfEntity>create(GolfEntity::new, SpawnGroup.MISC)
							.dimensions(spec.width, spec.height)
							.maxTrackingRange(10)
							.trackingTickInterval(2)
							.build(spec.id));
			Item item = Registry.register(Registries.ITEM, id(spec.id), new GolfItem(spec, new Item.Settings().maxCount(1)));
			spec.bind(type, item);
			items.add(item);
		}
		return List.copyOf(items);
	}

	public static SoundEvent sound(String name) {
		Identifier id = id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	@Override
	public void onInitialize() {
		dev.golfgti.village.Village.init();
		dev.golfgti.crime.Crime.init();
		dev.golfgti.combat.BodyArmor.init();
		MachineryRegistry.init();
		PayloadTypeRegistry.playC2S().register(CarStatePayload.ID, CarStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CarActionPayload.ID, CarActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CarImpactPayload.ID, CarImpactPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CrashFxPayload.ID, CrashFxPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(dev.golfgti.net.ThrownPayload.ID, dev.golfgti.net.ThrownPayload.CODEC);
		net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance().add(FUEL_SPILL, 100, 60);
		PayloadTypeRegistry.playS2C().register(dev.golfgti.net.BloodTrackPayload.ID, dev.golfgti.net.BloodTrackPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(dev.golfgti.net.CarShovePayload.ID, dev.golfgti.net.CarShovePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(RadioPayload.ID, RadioPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SmashPayload.ID, SmashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(dev.golfgti.net.StrikePayload.ID, dev.golfgti.net.StrikePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(dev.golfgti.net.GunPayload.ID, dev.golfgti.net.GunPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TrackRequestPayload.ID, TrackRequestPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TrackRequestPayload.ID, TrackRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TrackChunkPayload.ID, TrackChunkPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TrackChunkPayload.ID, TrackChunkPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TunePayload.ID, TunePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenCustomsPayload.ID, OpenCustomsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TunePayload.ID, (payload, context) -> Customs.order(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(TrackRequestPayload.ID, (payload, context) -> TrackRelay.request(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(TrackChunkPayload.ID, (payload, context) -> TrackRelay.receive(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(dev.golfgti.net.StrikePayload.ID, (payload, context) -> dev.golfgti.combat.Melee.strike(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(dev.golfgti.net.GunPayload.ID, (payload, context) -> {
			if (payload.load()) {
				dev.golfgti.combat.ShotgunItem.load(context.player());
			} else {
				dev.golfgti.combat.ShotgunItem.trigger(context.player());
			}
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(dev.golfgti.combat.Melee::guard);
		dev.golfgti.combat.Trauma.register();
		dev.golfgti.combat.Voice.init();
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register(dev.golfgti.combat.Voice::died);
		dev.golfgti.entity.Drag.register();
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> dev.golfgti.combat.Trauma.hurt(entity, source, taken));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> dev.golfgti.combat.Trauma.loaded(entity));
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			net.minecraft.util.ActionResult crime = dev.golfgti.crime.Crime.use(player, world, hand, entity);
			if (crime != null) {
				return crime;
			}
			net.minecraft.util.ActionResult refused = dev.golfgti.combat.Trauma.refuseTrade(player, entity, hand);
			if (refused != null) {
				return refused;
			}
			net.minecraft.util.ActionResult unwelcome = dev.golfgti.village.Indecency.refuseService(player, entity, hand);
			if (unwelcome != null) {
				return unwelcome;
			}
			net.minecraft.util.ActionResult dragged = dev.golfgti.entity.Drag.use(player, world, hand, entity);
			return dragged != null ? dragged : net.minecraft.util.ActionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(TrackRelay::tick);
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TrackRelay.disconnect(handler.getPlayer().getUuid()));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> TrackRelay.clear());
		ServerTickEvents.END_SERVER_TICK.register(ManualGiver::tick);
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			dev.golfgti.entity.BloodTracks.tick(world);
			dev.golfgti.entity.Wounds.tick(world);
			dev.golfgti.combat.Trauma.tick(world);
			dev.golfgti.entity.Drag.tick(world);
			dev.golfgti.entity.Spray.tick(world);
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> dev.golfgti.entity.BloodTracks.sendAll(handler.getPlayer()));
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> dev.golfgti.entity.BloodTracks.sendAll(player));

		// Only the player in the driver's seat may steer the car's state.
		ServerPlayNetworking.registerGlobalReceiver(CarStatePayload.ID, (payload, context) -> {
			if (context.player().getVehicle() instanceof GolfEntity car && car.getControllingPassenger() == context.player()) {
				car.applyDriverState(payload);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(CarImpactPayload.ID, (payload, context) -> {
			if (context.player().getVehicle() instanceof GolfEntity car && car.getControllingPassenger() == context.player()) {
				car.applyDriverImpact(payload);
			}
		});
		// Anybody sitting in the car can reach the head unit
		ServerPlayNetworking.registerGlobalReceiver(RadioPayload.ID, (payload, context) -> {
			if (context.player().getVehicle() instanceof GolfEntity car) {
				car.setRadio(payload.track(), payload.volume(), payload.restart(), payload.position(), context.player().getUuid());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SmashPayload.ID, (payload, context) -> {
			if (context.player().getVehicle() instanceof GolfEntity car && car.getControllingPassenger() == context.player()) {
				car.smashFromDriver(payload.pos(), context.player());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(CarActionPayload.ID, (payload, context) -> {
			if (!(context.player().getVehicle() instanceof GolfEntity car)) {
				return;
			}
			if (payload.action() == CarActionPayload.SEATBELT) {
				car.toggleBelt(context.player());
			} else if (car.getControllingPassenger() == context.player()) {
				car.handleAction(payload.action(), context.player());
			}
		});
	}
}
