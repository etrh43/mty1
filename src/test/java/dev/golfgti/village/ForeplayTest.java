package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ForeplayTest {
	@Test
	void everyNatureIsFoundAndIsTheSameEachTime() {
		int[] seen = new int[3];
		for (int bits = 0; bits < 5000; bits++) {
			assertEquals(Foreplay.nature(bits), Foreplay.nature(bits));
			seen[Foreplay.nature(bits)]++;
		}
		for (int count : seen) {
			assertTrue(count > 500, "a nature is too rare: " + count);
		}
	}

	@Test
	void theEagerNeverAskAndTheOthersAskOnceThenAreRushed() {
		assertEquals(Foreplay.Answer.FINE, Foreplay.answer(Foreplay.EAGER, 0, 0));
		assertEquals(Foreplay.Answer.ASKS, Foreplay.answer(Foreplay.WARM, 100, 0));
		assertEquals(Foreplay.Answer.RUSHED, Foreplay.answer(Foreplay.WARM, 100, 1));
		assertEquals(Foreplay.Answer.FINE, Foreplay.answer(Foreplay.WARM, Foreplay.needs(Foreplay.WARM), 0));
		assertEquals(Foreplay.Answer.ASKS, Foreplay.answer(Foreplay.SLOW, Foreplay.needs(Foreplay.WARM), 0));
		assertEquals(Foreplay.Answer.FINE, Foreplay.answer(Foreplay.SLOW, Foreplay.needs(Foreplay.SLOW), 3));
	}

	@Test
	void onlyMouthAndBodyWantItFirst() {
		for (int position = 0; position <= 5; position++) {
			assertTrue(Foreplay.wanted(position));
		}
		for (int position = 6; position < Taste.ACTS; position++) {
			assertFalse(Foreplay.wanted(position));
		}
		assertFalse(Foreplay.wanted(Intimacy.TIE_POSITION));
	}

	@Test
	void thePositionsOfTheMenuDoNotRunIntoEachOther() {
		for (int position = 0; position < 64; position++) {
			int owners = (position < Intimacy.POSITIONS ? 1 : 0) + (position == Intimacy.CAR_POSITION ? 1 : 0) + (position == Intimacy.TIE_POSITION ? 1 : 0)
					+ (HoleActs.position(position) ? 1 : 0) + (Rough.isPosition(position) ? 1 : 0) + (Foreplay.isPosition(position) ? 1 : 0)
					+ (Toybox.isPosition(position) ? 1 : 0);
			assertTrue(owners <= 1, "position " + position + " has " + owners + " meanings");
		}
	}

	@Test
	void foreplayBringsNobodyToTheEnd() {
		assertEquals(0, ActFit.climaxers(Intimacy.KISS, Intimacy.KISS));
		assertEquals(0, ActFit.climaxers(Intimacy.KNEEL, Intimacy.LYING));
		assertEquals(0, ActFit.climaxers(Intimacy.SPREAD, Intimacy.SPREAD));
	}

	@Test
	void toyTastesAreStableAndAllThreeAreFound() {
		for (int what = Toybox.USED; what <= Toybox.LEADING; what++) {
			int[] seen = new int[3];
			for (int bits = 0; bits < 5000; bits++) {
				assertEquals(Toybox.taste(bits, what), Toybox.taste(bits, what));
				seen[Toybox.taste(bits, what)]++;
			}
			for (int count : seen) {
				assertTrue(count > 300, "taste too rare for " + what + ": " + count);
			}
		}
	}

	@Test
	void onlyTheActsWithTwoPlacesTurnRound() {
		assertTrue(Toybox.reversible(0) && Toybox.reversible(2) && Toybox.reversible(3) && Toybox.reversible(4));
		assertFalse(Toybox.reversible(1) || Toybox.reversible(5) || Toybox.reversible(8) || Toybox.reversible(Intimacy.CAR_POSITION));
		assertTrue(Toybox.needsStrap(true));
		assertFalse(Toybox.needsStrap(false));
	}

	@Test
	void aWatcherIsNoticedSoonerNearAndUpright() {
		assertEquals(0, Peeking.noticeChance(Peeking.SIGHT + 1, false));
		assertTrue(Peeking.noticeChance(10, true) < Peeking.noticeChance(3, true));
		assertTrue(Peeking.noticeChance(10, true) < Peeking.noticeChance(10, false));
		assertTrue(Peeking.noticeChance(3, true) < Peeking.noticeChance(3, false));
		assertEquals(Peeking.Taken.CAUGHT, Peeking.taken(Bond.ACQUAINTANCE, false));
		assertEquals(Peeking.Taken.WELCOME, Peeking.taken(Bond.LOVER, false));
		assertEquals(Peeking.Taken.WELCOME, Peeking.taken(Bond.STRANGER, true));
		assertTrue(Peeking.facing(0, 0, 1, 0.2, 0, 5));
		assertFalse(Peeking.facing(0, 0, 1, 5, 0, 1));
	}

	@Test
	void talkPicksTheMoodOfTheMomentAndWalksItsLines() {
		assertEquals(Talk.Mood.AFTER, Talk.mood(true, true, true, true, true, true, true));
		assertEquals(Talk.Mood.CLOSE, Talk.mood(false, true, true, true, true, true, true));
		assertEquals(Talk.Mood.WARM, Talk.mood(false, false, true, true, true, true, true));
		assertEquals(Talk.Mood.RUSHED, Talk.mood(false, false, false, true, true, true, true));
		assertEquals(Talk.Mood.LEADS, Talk.mood(false, false, false, false, true, true, true));
		assertEquals(Talk.Mood.TOY, Talk.mood(false, false, false, false, false, true, true));
		assertEquals(Talk.Mood.LIKES, Talk.mood(false, false, false, false, false, false, true));
		assertEquals(Talk.Mood.PLAIN, Talk.mood(false, false, false, false, false, false, false));
		java.util.Set<String> keys = new java.util.HashSet<>();
		for (int said = 0; said < Talk.LINES; said++) {
			keys.add(Talk.key(Talk.Mood.LIKES, -7, said));
		}
		assertEquals(Talk.LINES, keys.size());
		assertTrue(keys.contains("message.golfgti.talk_likes_0"));
	}

	@Test
	void everyLineOfTalkIsInBothLanguages() throws Exception {
		for (String locale : new String[] {"en_us", "ru_ru"}) {
			String lang = new String(ForeplayTest.class.getResourceAsStream("/assets/golfgti/lang/" + locale + ".json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			for (Talk.Mood mood : Talk.Mood.values()) {
				for (int said = 0; said < Talk.LINES; said++) {
					assertTrue(lang.contains("\"" + Talk.key(mood, 0, said) + "\""), locale + " lacks " + Talk.key(mood, 0, said));
				}
			}
		}
	}
}
