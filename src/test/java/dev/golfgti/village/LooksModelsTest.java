package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * The models of tools/gen_looks.py: every one has the sheet it names, every face's UV lies inside that sheet, every box lies in the
 * range the game draws and no box is turned by an angle the game does not allow (it would show as the missing-model cube), and the
 * variants that the item overrides pick between exist.
 */
class LooksModelsTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/golfgti");
	private static final List<String> ITEMS = List.of("restraints", "blindfold", "gag", "clamps", "wax_candle", "wax_candle_b", "wax_candle_c", "camera", "camera_off", "tape",
			"collar", "leash", "rope", "protection_ledger", "protection_ledger_open", "warning_placard", "ransom_note", "lighter", "lighter_lit_a", "lighter_lit_b", "molotov",
			"molotov_lit_a", "molotov_lit_b", "plate_carrier", "ballistic_helmet", "lockpick");
	private static final List<String> BLOCKS = List.of("st_andrews_cross", "stocks", "interrogation_chair", "stash", "bank_safe_locked", "bank_safe_open", "bank_safe_empty",
			"bank_safe_blown", "teller_window", "deposit_boxes", "bank_sign");

	private static void check(String kind, String name) throws IOException {
		Path model = ASSETS.resolve("models").resolve(kind).resolve(name + ".json");
		assertTrue(Files.exists(model), model + " is missing");
		JsonObject json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
		String texture = json.getAsJsonObject("textures").get("0").getAsString().replace("golfgti:", "");
		Path sheet = ASSETS.resolve("textures").resolve(texture + ".png");
		assertTrue(Files.exists(sheet), sheet + " is missing");
		BufferedImage image = ImageIO.read(sheet.toFile());
		int size = json.getAsJsonArray("texture_size").get(0).getAsInt();
		assertTrue(image.getWidth() == size && image.getHeight() == size, name + ": the sheet is not the size the model says");
		int faces = 0;
		for (JsonElement element : json.getAsJsonArray("elements")) {
			JsonObject box = element.getAsJsonObject();
			for (String key : new String[] {"from", "to"}) {
				for (JsonElement value : box.getAsJsonArray(key)) {
					assertTrue(value.getAsDouble() >= -16 && value.getAsDouble() <= 32, name + ": a box lies outside -16..32");
				}
			}
			if (box.has("rotation")) {
				double angle = Math.abs(box.getAsJsonObject("rotation").get("angle").getAsDouble());
				assertTrue(angle == 0 || angle == 22.5 || angle == 45, name + ": a box is turned by " + angle);
			}
			for (var face : box.getAsJsonObject("faces").entrySet()) {
				JsonArray uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
				for (int i = 0; i < 4; i++) {
					double v = uv.get(i).getAsDouble();
					assertTrue(v >= 0 && v <= 16, name + ": a UV lies outside 0..16, the range the game reads whatever the size of the sheet");
				}
				faces++;
			}
		}
		assertTrue(faces > 0, name + " has no faces");
		if (json.has("overrides")) {
			for (JsonElement o : json.getAsJsonArray("overrides")) {
				String target = o.getAsJsonObject().get("model").getAsString().replace("golfgti:", "");
				assertTrue(Files.exists(ASSETS.resolve("models").resolve(target + ".json")), name + ": the model " + target + " is missing");
			}
		}
	}

	@Test
	void everyRedrawnItemHasItsModelAndSheet() throws IOException {
		for (String name : ITEMS) {
			check("item", name);
		}
	}

	@Test
	void everyRedrawnBlockHasItsModelAndSheet() throws IOException {
		for (String name : BLOCKS) {
			check("block", name);
		}
	}
}
