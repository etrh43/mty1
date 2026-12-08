package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class LockworkTest {
	@Test
	void theOrderIsEveryPinOnceAndTheSameForTheSameSeed() {
		for (long seed = 0; seed < 200; seed++) {
			int[] order = Lockwork.order(seed);
			int[] sorted = order.clone();
			Arrays.sort(sorted);
			assertArrayEquals(new int[] {0, 1, 2, 3, 4, 5}, sorted);
			assertArrayEquals(order, Lockwork.order(seed));
		}
	}

	@Test
	void locksDiffer() {
		long distinct = java.util.stream.LongStream.range(0, 100).mapToObj(seed -> Arrays.toString(Lockwork.order(seed))).distinct().count();
		assertTrue(distinct > 60);
	}

	@Test
	void onlyThePinThatBindsSetsAndTheLastOneOpens() {
		int[] order = Lockwork.order(7);
		for (int set = 0; set < Lockwork.PINS; set++) {
			for (int pin = 0; pin < Lockwork.PINS; pin++) {
				boolean already = false;
				for (int i = 0; i < set; i++) {
					already |= order[i] == pin;
				}
				Lockwork.Outcome outcome = Lockwork.press(order, set, pin);
				if (already) {
					assertEquals(Lockwork.Outcome.STALE, outcome);
				} else if (pin == order[set]) {
					assertEquals(set == Lockwork.PINS - 1 ? Lockwork.Outcome.OPEN : Lockwork.Outcome.SET, outcome);
				} else {
					assertEquals(Lockwork.Outcome.WRONG, outcome);
				}
			}
		}
	}

	@Test
	void whatIsNotAPinDoesNothing() {
		int[] order = Lockwork.order(3);
		assertEquals(Lockwork.Outcome.STALE, Lockwork.press(order, 0, -1));
		assertEquals(Lockwork.Outcome.STALE, Lockwork.press(order, 0, Lockwork.PINS));
		assertEquals(Lockwork.Outcome.STALE, Lockwork.press(order, Lockwork.PINS, 0));
		assertEquals(Lockwork.Outcome.STALE, Lockwork.press(order, -1, 0));
	}

	@Test
	void theMaskIsThePinsThatAreSet() {
		int[] order = Lockwork.order(11);
		assertEquals(0, Lockwork.mask(order, 0));
		assertEquals(1 << order[0] | 1 << order[1], Lockwork.mask(order, 2));
		assertEquals((1 << Lockwork.PINS) - 1, Lockwork.mask(order, Lockwork.PINS));
	}

	/** A lock can always be opened by whoever remembers what did not bind: at most fifteen wrong pins. */
	@Test
	void aPatientHandOpensEveryLock() {
		for (long seed = 0; seed < 50; seed++) {
			int[] order = Lockwork.order(seed);
			int[] known = new int[Lockwork.PINS];
			int learned = 0;
			int set = 0;
			int wrong = 0;
			boolean open = false;
			while (!open) {
				int pin = set < learned ? known[set] : -1;
				if (pin < 0) {
					for (int candidate = 0; candidate < Lockwork.PINS && pin < 0; candidate++) {
						Lockwork.Outcome outcome = Lockwork.press(order, set, candidate);
						if (outcome == Lockwork.Outcome.STALE) {
							continue;
						}
						if (outcome == Lockwork.Outcome.WRONG) {
							wrong++;
							continue;
						}
						pin = candidate;
						known[learned++] = candidate;
					}
					// every wrong pin dropped the rest: they are set again from memory
				}
				Lockwork.Outcome outcome = Lockwork.press(order, set, pin);
				assertTrue(outcome == Lockwork.Outcome.SET || outcome == Lockwork.Outcome.OPEN);
				open = outcome == Lockwork.Outcome.OPEN;
				set++;
			}
			assertTrue(wrong <= 15, "wrong pins: " + wrong);
		}
	}

	@Test
	void aPickSnapsAboutOneWrongPinInThree() {
		int snapped = 0;
		for (int roll = 0; roll < 100; roll++) {
			snapped += Lockwork.snaps(roll) ? 1 : 0;
		}
		assertEquals(Lockwork.SNAPS, snapped);
	}

	@Test
	void aBlownSafeGivesLessThanOnePicked() {
		for (int roll = 0; roll < 200; roll++) {
			int picked = Lockwork.loot(roll, false);
			int blown = Lockwork.loot(roll, true);
			assertTrue(picked >= Lockwork.LEAST && picked < Lockwork.LEAST + Lockwork.SPREAD);
			assertTrue(blown > 0 && blown < picked);
			assertEquals(picked * Lockwork.SURVIVES / 100, blown);
		}
		assertFalse(Lockwork.loot(0, false) == Lockwork.loot(Lockwork.SPREAD - 1, false));
	}

	@Test
	void theTwoClerksStandEitherSideOfTheGate() {
		assertArrayEquals(new int[] {4, -2}, Lockwork.post(1));
		assertArrayEquals(new int[] {4, 2}, Lockwork.post(2));
	}
}
