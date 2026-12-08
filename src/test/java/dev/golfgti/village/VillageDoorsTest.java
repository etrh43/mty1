package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;

/**
 * Every building of the mod, for every kind of village: nothing a sixteenth high lies where it would lift a villager into a
 * lintel. A carpet beside a door did, and shut the villagers out of every one of them.
 */
class VillageDoorsTest {
	private static final Path ROOT = Path.of("src/main/resources/data/golfgti/structure/village");

	private static long key(int x, int y, int z) {
		return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
	}

	private static Map<Long, String> load(Path file) throws IOException {
		NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
		NbtList palette = root.getList("palette", NbtElement.COMPOUND_TYPE);
		Map<Long, String> blocks = new HashMap<>();
		for (NbtElement element : root.getList("blocks", NbtElement.COMPOUND_TYPE)) {
			NbtCompound block = (NbtCompound) element;
			NbtList pos = block.getList("pos", NbtElement.INT_TYPE);
			blocks.put(key(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette.getCompound(block.getInt("state")).getString("Name"));
		}
		return blocks;
	}

	private static boolean solid(String block) {
		return !block.equals("minecraft:air") && !block.endsWith("lantern") && !block.equals("minecraft:chain") && !block.endsWith("_light")
				&& !block.endsWith("_carpet") && !block.endsWith("candle") && !block.endsWith("_button");
	}

	@Test
	void noCarpetLiesBesideADoorOrUnderALowCeiling() throws IOException {
		List<Path> files;
		try (Stream<Path> walk = Files.walk(ROOT)) {
			files = walk.filter(path -> path.toString().endsWith(".nbt")).toList();
		}
		assertTrue(files.size() >= 25, "the templates of five kinds of village");
		for (Path file : files) {
			Map<Long, String> blocks = load(file);
			for (int x = 0; x < 20; x++) {
				for (int y = 0; y < 14; y++) {
					for (int z = 0; z < 16; z++) {
						if (!blocks.getOrDefault(key(x, y, z), "minecraft:air").endsWith("_carpet")) {
							continue;
						}
						String below = blocks.getOrDefault(key(x, y - 1, z), "minecraft:air");
						if (below.endsWith("_fence") || below.endsWith("_wall")) {
							// A table top, which nobody walks on
							continue;
						}
						for (int dx = -1; dx <= 1; dx++) {
							for (int dz = -1; dz <= 1; dz++) {
								assertFalse(blocks.getOrDefault(key(x + dx, y, z + dz), "minecraft:air").endsWith("_door"),
										file + ": a carpet at " + x + " " + y + " " + z + " lies beside a door");
							}
						}
						assertFalse(solid(blocks.getOrDefault(key(x, y + 2, z), "minecraft:air")),
								file + ": a carpet at " + x + " " + y + " " + z + " lies under a ceiling two blocks up");
					}
				}
			}
		}
	}
}
