package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;

class FirearmTest {
	private static final Path RESOURCES = Path.of("src/main/resources");

	@Test
	void everyCartridgeHasItsOwnLetter() {
		Set<Character> codes = new HashSet<>();
		for (Shotgun.Shell shell : Shotgun.Shell.values()) {
			assertTrue(codes.add(shell.code), "two cartridges are written " + shell.code);
			assertEquals(shell, Shotgun.Shell.of(shell.code));
		}
	}

	@Test
	void theCartridgesStandInTheirOrder() {
		// A pistol bullet is the least of them, the .308 does what a slug does, and each rifle carries further than the pistol
		assertTrue(Shotgun.Shell.NINE.harm < Shotgun.Shell.MAGNUM.harm);
		assertTrue(Shotgun.Shell.FIVE_FIVE_SIX.harm < Shotgun.Shell.SEVEN_SIX_TWO.harm);
		assertTrue(Shotgun.Shell.SEVEN_SIX_TWO.harm < Shotgun.Shell.THREE_OH_EIGHT.harm);
		assertTrue(Shotgun.Shell.THREE_OH_EIGHT.harmAt(150) > Shotgun.Shell.SLUG.harmAt(150));
		assertTrue(Shotgun.Shell.FIVE_FIVE_SIX.harmAt(100) > Shotgun.Shell.NINE.harmAt(100));
		assertTrue(Shotgun.Shell.SAWN.spread > 2 * Shotgun.Shell.BUCKSHOT.spread);
		assertFalse(Shotgun.Shell.NINE.tears || Shotgun.Shell.FIVE_FIVE_SIX.tears || Shotgun.Shell.SEVEN_SIX_TWO.tears);
	}

	@Test
	void aBurstWandersMoreWithEachShotAndNoFurtherThanItsLimit() {
		Firearm.Kind smg = Firearm.Kind.SMG;
		int burst = 0;
		float last = 0f;
		for (int shot = 0; shot < 12; shot++) {
			burst = Firearm.burst(smg, burst, smg.interval);
			float bloom = Firearm.bloom(smg, burst);
			assertTrue(bloom >= last);
			last = bloom;
		}
		assertEquals(smg.loose * Firearm.BLOOM_SHOTS, last, 1e-6);
		// The trigger let go, the next shot is the first of a new one
		assertEquals(0, Firearm.burst(smg, burst, 20));
		assertEquals(0f, Firearm.bloom(Firearm.Kind.SNIPER_RIFLE, 5));
	}

	@Test
	void aMagazineTakesWhatItLacksAndASingleLoaderOneRound() {
		assertEquals(30, Firearm.taken(Firearm.Kind.CARBINE, 0, 64));
		assertEquals(12, Firearm.taken(Firearm.Kind.CARBINE, 18, 64));
		assertEquals(7, Firearm.taken(Firearm.Kind.CARBINE, 0, 7));
		assertEquals(0, Firearm.taken(Firearm.Kind.CARBINE, 30, 64));
		assertEquals(1, Firearm.taken(Firearm.Kind.SNIPER_RIFLE, 2, 64));
		assertEquals(0, Firearm.taken(Firearm.Kind.SAWN_OFF, 2, 64));
		assertEquals(0, Firearm.taken(Firearm.Kind.PISTOL, 3, 0));
	}

	@Test
	void onlyTheRifleHasABoltAndATelescope() {
		for (Firearm.Kind kind : Firearm.Kind.values()) {
			assertEquals(kind == Firearm.Kind.SNIPER_RIFLE, kind.bolt);
			assertEquals(kind == Firearm.Kind.SNIPER_RIFLE, kind.scoped());
			assertTrue(kind.capacity > 0 && kind.interval > 0 && kind.reload > 0);
			// An automatic is never one loaded round by round
			assertFalse(kind.auto && kind.single);
		}
		assertFalse(Firearm.boltOpen(Firearm.Kind.SNIPER_RIFLE, 2f));
		assertTrue(Firearm.boltOpen(Firearm.Kind.SNIPER_RIFLE, 8f));
		assertFalse(Firearm.boltOpen(Firearm.Kind.SNIPER_RIFLE, Firearm.Kind.SNIPER_RIFLE.interval));
		assertFalse(Firearm.boltOpen(Firearm.Kind.PISTOL, 8f));
	}

	@Test
	void everyGunHasItsModelsItsSheetItsRecipeAndItsName() throws IOException {
		String lang = Files.readString(RESOURCES.resolve("assets/golfgti/lang/en_us.json"));
		for (Firearm.Kind kind : Firearm.Kind.values()) {
			String model = Files.readString(RESOURCES.resolve("assets/golfgti/models/item/" + kind.id + ".json"));
			assertTrue(model.contains("golfgti:flash"), kind.id + " shows no flash");
			assertTrue(Files.exists(RESOURCES.resolve("assets/golfgti/models/item/" + kind.id + "_flash.json")));
			assertTrue(Files.exists(RESOURCES.resolve("assets/golfgti/textures/item/" + kind.id + ".png")));
			assertTrue(Files.exists(RESOURCES.resolve("data/golfgti/recipe/" + kind.id + ".json")));
			assertTrue(lang.contains("\"item.golfgti." + kind.id + "\"") && lang.contains("\"item.golfgti." + kind.id + ".tooltip\""), kind.id + " has no name");
		}
	}

	@Test
	void everyVillageHasAGunShopWithItsGunsmithItsFittingsAndItsDoor() throws IOException {
		for (String type : new String[] {"plains", "desert", "savanna", "snowy", "taiga"}) {
			NbtCompound root = NbtIo.readCompressed(RESOURCES.resolve("data/golfgti/structure/village/" + type + "/gun_shop.nbt"), NbtSizeTracker.ofUnlimitedBytes());
			Set<String> blocks = new HashSet<>();
			for (NbtElement entry : root.getList("palette", NbtElement.COMPOUND_TYPE)) {
				blocks.add(((NbtCompound) entry).getString("Name"));
			}
			for (String fitting : new String[] {"gun_shop_sign", "gun_rack", "gun_display_case", "ammo_shelf", "range_target"}) {
				assertTrue(blocks.contains("golfgti:" + fitting), type + " lacks " + fitting);
			}
			assertTrue(blocks.contains("minecraft:jigsaw"));
			assertTrue(blocks.stream().anyMatch(name -> name.endsWith("_door")));
			long smiths = root.getList("entities", NbtElement.COMPOUND_TYPE).stream()
					.filter(entity -> ((NbtCompound) entity).getCompound("nbt").getString("id").equals("golfgti:gunsmith")).count();
			assertEquals(1, smiths, type);
		}
	}
}
