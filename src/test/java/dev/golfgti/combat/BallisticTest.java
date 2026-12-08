package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

class BallisticTest {
	private static final Path MODELS = Path.of("src/main/resources/assets/golfgti/models/item");

	@Test
	void nothingIsStoppedWhereNothingIsWorn() {
		for (Shotgun.Shell shell : Shotgun.Shell.values()) {
			for (Melee.Zone zone : Melee.Zone.values()) {
				assertEquals(1f, Ballistic.through(zone, shell, false, false));
			}
		}
	}

	@Test
	void theVestCoversTheTorsoAndTheHelmetTheHeadAndNeitherALimb() {
		for (Shotgun.Shell shell : Shotgun.Shell.values()) {
			assertTrue(Ballistic.through(Melee.Zone.TORSO, shell, true, false) < 1f);
			assertEquals(1f, Ballistic.through(Melee.Zone.TORSO, shell, false, true));
			assertTrue(Ballistic.through(Melee.Zone.HEAD, shell, false, true) < 1f);
			assertEquals(1f, Ballistic.through(Melee.Zone.HEAD, shell, true, false));
			assertEquals(1f, Ballistic.through(Melee.Zone.ARM, shell, true, true));
			assertEquals(1f, Ballistic.through(Melee.Zone.LEG, shell, true, true));
		}
	}

	@Test
	void aSlugComesThroughMoreThanABulletAndABulletMoreThanShot() {
		for (Melee.Zone zone : new Melee.Zone[] {Melee.Zone.TORSO, Melee.Zone.HEAD}) {
			float shot = Ballistic.through(zone, Shotgun.Shell.BUCKSHOT, true, true);
			float bullet = Ballistic.through(zone, Shotgun.Shell.MAGNUM, true, true);
			float slug = Ballistic.through(zone, Shotgun.Shell.SLUG, true, true);
			assertTrue(shot < bullet && bullet < slug && slug < 1f);
		}
		// The plate is the better cover of the two
		for (Shotgun.Shell shell : Shotgun.Shell.values()) {
			assertTrue(Ballistic.through(Melee.Zone.TORSO, shell, true, true) < Ballistic.through(Melee.Zone.HEAD, shell, true, true));
		}
	}

	@Test
	void stoppingWearsTheArmour() {
		assertEquals(0, Ballistic.wear(0f));
		assertEquals(1, Ballistic.wear(0.3f));
		assertEquals(6, Ballistic.wear(24f));
	}

	/** The lowest and highest y, and the least and greatest distance from the middle in x and z, of a model's boxes. */
	private static double[] bounds(String name) throws IOException {
		JsonArray elements = JsonParser.parseString(Files.readString(MODELS.resolve(name + ".json"))).getAsJsonObject().getAsJsonArray("elements");
		double[] b = {99, -99, 99, -99, 99, -99};
		for (JsonElement element : elements) {
			JsonArray from = element.getAsJsonObject().getAsJsonArray("from");
			JsonArray to = element.getAsJsonObject().getAsJsonArray("to");
			for (int axis = 0; axis < 3; axis++) {
				b[axis * 2] = Math.min(b[axis * 2], from.get(axis).getAsDouble());
				b[axis * 2 + 1] = Math.max(b[axis * 2 + 1], to.get(axis).getAsDouble());
			}
		}
		return b;
	}

	@Test
	void theVestIsBuiltAboutATorsoHungFromTheNeck() throws IOException {
		// The torso of the player model is 8 x 12 x 4 under the neck; the model's cell is centred on (8, 8, 8)
		double neck = 8 - Ballistic.WORN_BODY;
		double[] b = bounds("plate_carrier");
		assertEquals(14.0, neck);
		assertTrue(b[0] < 4 && b[1] > 12, "the vest goes round the sides of the torso");
		assertTrue(b[4] < 6 && b[5] > 10, "the vest has a front and a back outside the torso");
		assertTrue(b[2] >= neck - 12 && b[2] < neck - 6, "the vest ends between the chest and the hips");
	}

	@Test
	void theHelmetIsBuiltAboutAHeadStoodOnTheNeck() throws IOException {
		double chin = 8 - Ballistic.WORN_HEAD;
		double[] b = bounds("ballistic_helmet");
		assertEquals(4.0, chin);
		// The head is 8 each way and its second layer half a unit more: the shell is outside both
		assertTrue(b[0] < 3.5 && b[1] > 12.5 && b[4] < 3.5 && b[5] > 12.5);
		assertTrue(b[3] > chin + 8.5, "the crown is over the head");
		assertTrue(b[2] >= chin, "nothing of the helmet hangs into the shoulders");
	}
}
