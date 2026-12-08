package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.golfgti.combat.Melee;

class StatuteTest {
	@Test
	void theLevelsAreASuspectWantedAndDangerous() {
		assertEquals(0, Statute.level(0));
		assertEquals(1, Statute.level(1));
		assertEquals(1, Statute.level(Statute.WANTED - 1));
		assertEquals(2, Statute.level(Statute.WANTED));
		assertEquals(2, Statute.level(Statute.DANGEROUS - 1));
		assertEquals(3, Statute.level(Statute.DANGEROUS));
		assertEquals(Statute.MOST, Statute.add(90, 70));
		assertEquals(0, Statute.add(5, -70));
	}

	@Test
	void everyCrimeOfTheVillageCountsWithTheLawAndTheWorstCountMost() {
		for (Fear.Act act : Fear.Act.values()) {
			assertTrue(Statute.heat(act) > 0, act.name());
		}
		assertTrue(Statute.heat(Fear.Act.KILLING) >= Statute.DANGEROUS);
		assertTrue(Statute.level(Statute.heat(Fear.Act.ROBBERY)) == 2);
		assertTrue(Statute.level(Statute.heat(Fear.Act.BEATING)) == 1);
		assertTrue(Statute.level(Statute.heat(Fear.Act.BEATING) * 2) == 2, "a second blow makes one wanted");
	}

	@Test
	void theOffencesAgainstTheLawItself() {
		assertEquals(2, Statute.level(Statute.Offence.DEFIANCE.heat));
		assertEquals(2, Statute.level(Statute.Offence.TRESPASS.heat));
		assertEquals(1, Statute.level(Statute.Offence.GUNFIRE.heat));
		assertEquals(2, Statute.level(Statute.Offence.GUNFIRE.heat * 2));
		assertEquals(3, Statute.level(Statute.Offence.MENACE.heat));
		assertEquals(3, Statute.level(Statute.Offence.SHOOTING.heat));
		assertEquals(Statute.MOST, Statute.Offence.KILLING.heat);
	}

	@Test
	void outOfSightTheHeatFallsToNothingAndSlowestForTheWorst() {
		int[] seconds = new int[3];
		int[] starts = {Statute.WANTED - 1, Statute.DANGEROUS - 1, Statute.MOST};
		for (int i = 0; i < starts.length; i++) {
			int heat = starts[i];
			long second = 0;
			while (heat > 0) {
				int cooled = Statute.cooled(heat, second++);
				assertTrue(cooled <= heat);
				heat = cooled;
				assertTrue(second < 1000);
			}
			seconds[i] = (int) second;
		}
		assertTrue(seconds[0] <= 12, "a suspect is forgotten in seconds");
		assertTrue(seconds[1] > seconds[0] && seconds[2] > seconds[1]);
		assertTrue(seconds[2] >= 120, "a killer is looked for for minutes");
		assertEquals(0, Statute.cooled(0, 5));
	}

	@Test
	void heSeesWhatIsBeforeHimAndHearsWhatIsClose() {
		assertTrue(Statute.perceives(10, 0, true, false, false, false));
		assertTrue(Statute.perceives(10, Statute.VIEW, true, false, false, false));
		assertFalse(Statute.perceives(10, Statute.VIEW + 5, true, false, false, false), "behind him");
		assertFalse(Statute.perceives(10, 180, true, false, false, false));
		assertFalse(Statute.perceives(10, 0, false, false, false, false), "a wall between");
		assertFalse(Statute.perceives(Statute.SIGHT + 1, 0, true, false, false, false));
		assertTrue(Statute.perceives(3, 180, false, false, false, false), "heard at his back");
		assertFalse(Statute.perceives(3, 180, true, true, false, false), "not if they creep");
		assertTrue(Statute.perceives(1.5, 180, true, true, false, false), "unless they touch him");
	}

	@Test
	void creepingAndTheDarkShortenHisSightAndOneHeHuntsIsSeenAllRound() {
		assertTrue(Statute.perceives(14, 0, true, false, false, false));
		assertFalse(Statute.perceives(14, 0, true, true, false, false));
		assertTrue(Statute.perceives(20, 0, true, false, false, false));
		assertFalse(Statute.perceives(20, 0, true, false, true, false));
		assertTrue(Statute.perceives(10, 170, true, false, false, true));
		assertFalse(Statute.perceives(10, 170, false, false, false, true));
	}

	/** The plan of the bank in gen_village.py: the safe at x 14, facing west; x 13 is one step ahead of it. */
	@Test
	void thePartsOfTheBank() {
		for (int aside = -2; aside <= 2; aside++) {
			assertEquals(Statute.Zone.VAULT, Statute.zone(1, aside, 0));
		}
		assertEquals(Statute.Zone.VAULT, Statute.zone(2, 0, 0), "the doorway");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(2, 1, 0), "the wall beside it");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(1, 3, 0), "the stone beside the strongroom");
		for (int ahead = 3; ahead <= 5; ahead++) {
			assertEquals(Statute.Zone.STAFF, Statute.zone(ahead, -4, 0));
			assertEquals(Statute.Zone.STAFF, Statute.zone(ahead, 4, 1));
		}
		for (int ahead = 6; ahead <= 11; ahead++) {
			assertEquals(Statute.Zone.HALL, Statute.zone(ahead, 0, 0));
		}
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(12, 0, 0), "the porch");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(0, 0, 0), "the safe itself");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(4, 5, 0), "the side wall");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(4, 0, 4), "the roof");
		assertEquals(Statute.Zone.OUTSIDE, Statute.zone(4, 0, -2));
	}

	@Test
	void theGuardsStandWhereTheirPartOfTheBankIs() {
		for (int[] spot : Statute.round(1)) {
			assertEquals(Statute.Zone.STAFF, Statute.zone(spot[0], spot[1], 0));
			assertEquals(1, Math.abs(spot[1]), "beside the strongroom door, not in it");
			assertEquals(Statute.vaultDoor()[0] + 1, spot[0]);
		}
		assertTrue(Statute.round(2).length >= 3);
		for (int[] spot : Statute.round(2)) {
			assertEquals(Statute.Zone.HALL, Statute.zone(spot[0], spot[1], 0));
		}
		assertEquals(Statute.Zone.VAULT, Statute.zone(Statute.vaultDoor()[0], Statute.vaultDoor()[1], 0));
		assertEquals(Statute.Zone.STAFF, Statute.zone(Statute.barring()[0], Statute.barring()[1], 0));
		assertEquals(Statute.vaultDoor()[1], Statute.barring()[1], "square before the door");
		assertEquals(Statute.Zone.HALL, Statute.zone(Statute.putOut()[0], Statute.putOut()[1], 0));
	}

	@Test
	void anHonestCustomerIsLeftAlone() {
		assertEquals(Statute.Force.NONE, Statute.force(0, Statute.Arms.NONE, Statute.Zone.HALL, true));
		assertEquals(Statute.Force.NONE, Statute.force(0, Statute.Arms.NONE, Statute.Zone.OUTSIDE, true));
		assertEquals(Statute.Force.NONE, Statute.force(0, Statute.Arms.NONE, Statute.Zone.OUTSIDE, false));
	}

	@Test
	void theLadderOfForce() {
		// behind the counter: an order; in the strongroom: the baton at once
		assertEquals(Statute.Force.ORDER, Statute.force(0, Statute.Arms.NONE, Statute.Zone.STAFF, true));
		assertEquals(Statute.Force.BATON, Statute.force(0, Statute.Arms.NONE, Statute.Zone.VAULT, true));
		// a weapon in the hall is the guard's business, one in the street is not; a constable minds both
		for (Statute.Arms arms : new Statute.Arms[] {Statute.Arms.BLADE, Statute.Arms.GUN, Statute.Arms.EXPLOSIVE}) {
			assertEquals(Statute.Force.ORDER, Statute.force(0, arms, Statute.Zone.HALL, true));
			assertEquals(Statute.Force.NONE, Statute.force(0, arms, Statute.Zone.OUTSIDE, true));
			assertEquals(Statute.Force.ORDER, Statute.force(0, arms, Statute.Zone.OUTSIDE, false));
		}
		assertEquals(Statute.Force.WATCH, Statute.force(5, Statute.Arms.NONE, Statute.Zone.OUTSIDE, false));
		assertEquals(Statute.Force.BATON, Statute.force(Statute.WANTED, Statute.Arms.NONE, Statute.Zone.OUTSIDE, false));
		assertEquals(Statute.Force.BATON, Statute.force(Statute.WANTED, Statute.Arms.BLADE, Statute.Zone.OUTSIDE, false));
		assertEquals(Statute.Force.FIREARM, Statute.force(Statute.WANTED, Statute.Arms.GUN, Statute.Zone.OUTSIDE, false));
		assertEquals(Statute.Force.FIREARM, Statute.force(Statute.WANTED, Statute.Arms.EXPLOSIVE, Statute.Zone.HALL, true));
		assertEquals(Statute.Force.FIREARM, Statute.force(Statute.DANGEROUS, Statute.Arms.NONE, Statute.Zone.OUTSIDE, false));
	}

	@Test
	void forceNeverFallsAsTheHeatRises() {
		for (Statute.Arms arms : Statute.Arms.values()) {
			for (Statute.Zone zone : Statute.Zone.values()) {
				for (boolean guard : new boolean[] {true, false}) {
					int before = 0;
					for (int heat = 0; heat <= Statute.MOST; heat++) {
						int force = Statute.force(heat, arms, zone, guard).ordinal();
						assertTrue(force >= before || Statute.level(heat) == 2 && zone == Statute.Zone.VAULT, arms + " " + zone + " " + heat);
						before = force;
					}
				}
			}
		}
	}

	@Test
	void anOrderStandsLongerTheFirstTimeAndShorterUnderAGun() {
		assertTrue(Statute.patience(false, Statute.Arms.NONE) > Statute.patience(true, Statute.Arms.NONE));
		assertTrue(Statute.patience(false, Statute.Arms.BLADE) > Statute.patience(false, Statute.Arms.GUN));
		assertTrue(Statute.patience(true, Statute.Arms.GUN) >= 20);
	}

	@Test
	void whoPutsHisHandsUp() {
		assertTrue(Statute.yields(10, true, false, false));
		assertTrue(Statute.yields(60, true, false, false));
		assertFalse(Statute.yields(60, false, false, false), "a constable of the same courage does not");
		assertTrue(Statute.yields(10, false, false, false));
		assertFalse(Statute.yields(95, true, false, false));
		assertFalse(Statute.yields(0, true, true, false), "not with his own gun out");
		assertFalse(Statute.yields(0, true, false, true), "not with another of the law by");
		int guards = 0;
		int constables = 0;
		for (long id = 0; id < 1000; id++) {
			int courage = Statute.courage(id * 7919 + 13);
			assertTrue(courage >= 0 && courage < 100);
			guards += Statute.yields(courage, true, false, false) ? 1 : 0;
			constables += Statute.yields(courage, false, false, false) ? 1 : 0;
		}
		assertTrue(guards > 600 && guards < 800, "about seven guards in ten: " + guards);
		assertTrue(constables > 250 && constables < 450, "about a third of the constables: " + constables);
	}

	@Test
	void hisAimIsWorseFarOffAtARunnerInTheDarkAndWhenHeIsHurt() {
		int near = Statute.hitChance(4, false, false, false);
		assertTrue(near > Statute.hitChance(16, false, false, false));
		assertTrue(near > Statute.hitChance(4, true, false, false));
		assertTrue(near > Statute.hitChance(4, false, true, false));
		assertTrue(near > Statute.hitChance(4, false, false, true));
		assertTrue(Statute.hitChance(0, false, false, false) <= 80);
		assertTrue(Statute.hitChance(60, true, true, true) >= 12);
	}

	@Test
	void whereAShotLands() {
		int[] count = new int[Melee.Zone.values().length];
		for (int roll = 0; roll < 100; roll++) {
			count[Statute.struck(roll).ordinal()]++;
		}
		assertEquals(100, count[0] + count[1] + count[2] + count[3]);
		assertTrue(count[Melee.Zone.TORSO.ordinal()] > 50);
		assertTrue(count[Melee.Zone.HEAD.ordinal()] > 0 && count[Melee.Zone.HEAD.ordinal()] < 12);
	}

	@Test
	void theBatonLeavesThreeHearts() {
		assertEquals(5f, Statute.baton(20f, 5f));
		assertEquals(2f, Statute.baton(8f, 5f));
		assertEquals(0f, Statute.baton(6f, 5f));
		assertEquals(0f, Statute.baton(3f, 5f));
		assertTrue(Statute.subdued(6f));
		assertFalse(Statute.subdued(6.5f));
	}

	@Test
	void theFineAndWhatIsLeftOwing() {
		assertEquals(0, Statute.fine(0));
		assertTrue(Statute.fine(Statute.WANTED) >= 10);
		assertTrue(Statute.fine(Statute.MOST) > Statute.fine(Statute.DANGEROUS));
		assertTrue(Statute.fine(Statute.MOST) <= 64, "one stack pays any fine");
		assertEquals(0, Statute.owing(20, 20));
		assertEquals(0, Statute.owing(20, 30));
		assertTrue(Statute.owing(20, 0) > 0);
		for (int fine = 1; fine <= Statute.fine(Statute.MOST); fine++) {
			assertEquals(1, Statute.level(Statute.owing(fine, 0)), "one who cannot pay is watched, not hunted");
		}
	}
}
