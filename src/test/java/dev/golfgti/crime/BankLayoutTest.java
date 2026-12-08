package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;

/** The bank's template for each kind of village: that it has what the game looks for, where it looks for it, and can be walked. */
class BankLayoutTest {
	private static final String[] TYPES = {"plains", "desert", "savanna", "snowy", "taiga"};
	/** The safe, in the template's own coordinates. It faces west, into the hall. */
	private static final int SX = 14, SY = 1, SZ = 6;

	private record Cell(String name, NbtCompound properties) {
	}

	private record Template(Map<Long, Cell> blocks, NbtList entities) {
		String at(int x, int y, int z) {
			Cell cell = this.blocks.get(key(x, y, z));
			return cell == null ? "minecraft:air" : cell.name;
		}
	}

	private static long key(int x, int y, int z) {
		return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
	}

	private static Template load(String type) throws IOException {
		NbtCompound root = NbtIo.readCompressed(Path.of("src/main/resources/data/golfgti/structure/village/" + type + "/bank.nbt"), NbtSizeTracker.ofUnlimitedBytes());
		NbtList size = root.getList("size", NbtElement.INT_TYPE);
		assertEquals(17, size.getInt(0));
		assertEquals(12, size.getInt(1));
		assertEquals(13, size.getInt(2));
		NbtList palette = root.getList("palette", NbtElement.COMPOUND_TYPE);
		Map<Long, Cell> blocks = new HashMap<>();
		for (NbtElement element : root.getList("blocks", NbtElement.COMPOUND_TYPE)) {
			NbtCompound block = (NbtCompound) element;
			NbtList pos = block.getList("pos", NbtElement.INT_TYPE);
			NbtCompound state = palette.getCompound(block.getInt("state"));
			blocks.put(key(pos.getInt(0), pos.getInt(1), pos.getInt(2)), new Cell(state.getString("Name"), state.getCompound("Properties")));
		}
		return new Template(blocks, root.getList("entities", NbtElement.COMPOUND_TYPE));
	}

	/** What a body passes: air, the runner, doors and the gate (shut ones too), and what hangs overhead. */
	private static boolean open(String block) {
		return block.equals("minecraft:air") || block.endsWith("_carpet") || block.endsWith("_door") || block.endsWith("_gate") || block.endsWith("lantern")
				|| block.equals("minecraft:chain") || block.equals("minecraft:stone_button") || block.equals("minecraft:jigsaw");
	}

	private static Set<Long> walk(Template bank, int x0, int z0) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {x0, z0});
		seen.add(key(x0, 1, z0));
		while (!queue.isEmpty()) {
			int[] at = queue.poll();
			for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at[0] + step[0];
				int z = at[1] + step[1];
				if (x < 0 || x > 16 || z < 0 || z > 12 || seen.contains(key(x, 1, z)) || !open(bank.at(x, 1, z)) || !open(bank.at(x, 2, z)) || open(bank.at(x, 0, z))) {
					continue;
				}
				seen.add(key(x, 1, z));
				queue.add(new int[] {x, z});
			}
		}
		return seen;
	}

	@Test
	void theSafeIsABanksOwnLockedAndFacingTheHall() throws IOException {
		for (String type : TYPES) {
			Template bank = load(type);
			Cell safe = bank.blocks.get(key(SX, SY, SZ));
			assertEquals("golfgti:bank_safe", safe.name, type);
			assertEquals("west", safe.properties.getString("facing"), type);
			assertEquals("locked", safe.properties.getString("state"), type);
			assertEquals("true", safe.properties.getString("bank"), type);
			long safes = bank.blocks.values().stream().filter(cell -> cell.name.equals("golfgti:bank_safe")).count();
			assertEquals(1, safes, type);
		}
	}

	/** West is the way the safe faces, and north is to the right of west. */
	@Test
	void theTwoClerksStandWhereTheGameWillKeepThem() throws IOException {
		for (String type : TYPES) {
			Template bank = load(type);
			assertEquals(4, bank.entities.size(), type);
			Set<Integer> slots = new HashSet<>();
			for (NbtElement element : bank.entities) {
				NbtCompound entity = (NbtCompound) element;
				NbtCompound nbt = entity.getCompound("nbt");
				if (!nbt.getString("id").equals("minecraft:villager")) {
					continue;
				}
				assertEquals("minecraft:nitwit", nbt.getCompound("VillagerData").getString("profession"), type);
				assertEquals("minecraft:" + type, nbt.getCompound("VillagerData").getString("type"), type);
				// As Fabric keeps attachments on an entity, under the attachment's own id
				int slot = nbt.getCompound("fabric:attachments").getInt(Lockwork.STAFF_ID);
				assertTrue(slot == 1 || slot == 2, type);
				slots.add(slot);
				int[] steps = Lockwork.post(slot);
				NbtList pos = entity.getList("pos", NbtElement.DOUBLE_TYPE);
				assertEquals(SX + 0.5 - steps[0], pos.getDouble(0), 1e-6, type);
				assertEquals(SY, pos.getDouble(1), 1e-6, type);
				assertEquals(SZ + 0.5 - steps[1], pos.getDouble(2), 1e-6, type);
				int x = (int) Math.floor(pos.getDouble(0));
				int z = (int) Math.floor(pos.getDouble(2));
				assertTrue(open(bank.at(x, 1, z)) && open(bank.at(x, 2, z)) && !open(bank.at(x, 0, z)), type + ": a clerk has no room to stand");
				assertEquals("golfgti:teller_window", bank.at(x - 1, 1, z), type + ": a clerk is not behind a window");
			}
			assertEquals(Set.of(1, 2), slots, type);
		}
	}

	@Test
	void theWayInLeadsThroughTheGateToTheStrongroom() throws IOException {
		for (String type : TYPES) {
			Template bank = load(type);
			assertEquals("minecraft:jigsaw", bank.at(0, 1, 6), type);
			assertTrue(bank.at(3, 1, 6).endsWith("_door") && !bank.at(3, 1, 6).equals("minecraft:iron_door"), type + ": the street door is one villagers open");
			assertTrue(bank.at(9, 1, 6).endsWith("_door") && !bank.at(9, 1, 6).equals("minecraft:iron_door"), type + ": the counter's door is one the staff open");
			assertEquals("minecraft:stone_button", bank.at(13, 2, 7), type + ": the way out of the strongroom");
			assertEquals("minecraft:iron_door", bank.at(12, 1, 6), type);
			assertEquals("minecraft:stone_button", bank.at(11, 2, 7), type);
			Set<Long> reached = walk(bank, 1, 6);
			assertTrue(reached.contains(key(5, 1, 6)), type + ": the hall");
			assertTrue(reached.contains(key(10, 1, 4)) && reached.contains(key(10, 1, 8)), type + ": the clerks' posts");
			assertTrue(reached.contains(key(13, 1, 6)), type + ": the strongroom, before the safe");
			// The hall and the clerks' side meet at the counter's door and nowhere else
			for (int z = 2; z <= 10; z++) {
				assertEquals(z == 6, open(bank.at(9, 1, z)), type + ": the counter at z " + z);
			}
		}
	}

	/** The guards are at the first places of their rounds, each in the part of the bank that is his. */
	@Test
	void theTwoGuardsStandAtTheStartOfTheirRounds() throws IOException {
		for (String type : TYPES) {
			Template bank = load(type);
			Set<Integer> slots = new HashSet<>();
			for (NbtElement element : bank.entities) {
				NbtCompound entity = (NbtCompound) element;
				NbtCompound nbt = entity.getCompound("nbt");
				if (!nbt.getString("id").equals("golfgti:bank_guard")) {
					continue;
				}
				int slot = nbt.getByte("Slot");
				slots.add(slot);
				NbtList pos = entity.getList("pos", NbtElement.DOUBLE_TYPE);
				int[] first = Statute.round(slot)[0];
				assertEquals(SX + 0.5 - first[0], pos.getDouble(0), 1e-6, type);
				assertEquals(SZ + 0.5 - first[1], pos.getDouble(2), 1e-6, type);
			}
			assertEquals(Set.of(1, 2), slots, type);
			// Every place of both rounds, the place before the strongroom door and the place one is put out to can be stood in
			Set<Long> reached = walk(bank, 1, 6);
			for (int slot = 1; slot <= 2; slot++) {
				for (int[] spot : Statute.round(slot)) {
					assertTrue(reached.contains(key(SX - spot[0], 1, SZ - spot[1])), type + ": a place of round " + slot + " cannot be reached");
				}
			}
			assertTrue(reached.contains(key(SX - Statute.barring()[0], 1, SZ - Statute.barring()[1])), type);
			assertTrue(reached.contains(key(SX - Statute.putOut()[0], 1, SZ - Statute.putOut()[1])), type);
			assertEquals("minecraft:iron_door", bank.at(SX - Statute.vaultDoor()[0], 1, SZ - Statute.vaultDoor()[1]), type);
		}
	}

	@Test
	void theStrongroomIsShutInButForItsDoor() throws IOException {
		for (String type : TYPES) {
			Template bank = load(type);
			for (int z = 4; z <= 8; z++) {
				for (int y = 1; y <= 3; y++) {
					assertTrue(open(bank.at(13, y, z)), type);
					assertFalse(open(bank.at(14, y, z)), type + ": the back wall");
					if (z != 6 || y == 3) {
						assertFalse(open(bank.at(12, y, z)), type + ": the wall to the clerks' side");
					}
				}
				assertFalse(open(bank.at(13, 4, z)), type + ": the strongroom's ceiling");
				assertFalse(open(bank.at(13, 0, z)), type + ": its floor");
			}
			assertFalse(open(bank.at(13, 1, 3)), type);
			assertFalse(open(bank.at(13, 1, 9)), type);
		}
	}
}
