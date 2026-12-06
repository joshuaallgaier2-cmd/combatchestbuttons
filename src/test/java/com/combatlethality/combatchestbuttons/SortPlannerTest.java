package com.combatlethality.combatchestbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.combatlethality.combatchestbuttons.SortPlanner.IndexedStack;
import com.combatlethality.combatchestbuttons.SortPlanner.SortKey;
import com.combatlethality.combatchestbuttons.SortPlanner.Stack;
import com.combatlethality.combatchestbuttons.SortPlanner.Simulator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SortPlannerTest {
	private static final SortKey KA = new SortKey(0, 0, "a", 0);
	private static final SortKey KB = new SortKey(1, 1, "b", 0);
	private static final SortKey KC = new SortKey(2, 2, "c", 0);
	private static final SortKey SWORD_NEW = new SortKey(10, 50, "sword", 0);
	private static final SortKey SWORD_USED = new SortKey(10, 50, "sword", 40);

	private static Stack a(int count) {
		return Stack.of("dirt", count, 64, KA);
	}

	private static Stack b(int count) {
		return Stack.of("stone", count, 64, KB);
	}

	private static Stack c(int count) {
		return Stack.of("oak_log", count, 64, KC);
	}

	private static List<IndexedStack> chest(Stack... stacks) {
		List<IndexedStack> list = new ArrayList<>();
		for (int i = 0; i < stacks.length; i++) {
			list.add(new IndexedStack(i, stacks[i]));
		}
		return list;
	}

	private static Simulator replay(List<IndexedStack> start, List<Integer> clicks) {
		Simulator sim = Simulator.from(start);
		Map<String, Integer> before = sim.counts();
		for (int click : clicks) {
			sim.clickMenuIndex(click);
			assertEquals(before, sim.counts(), "items must be conserved after clicking slot " + click);
		}
		assertTrue(sim.cursor().isEmpty(), "cursor should be empty when the sort finishes: " + sim);
		return sim;
	}

	private static void assertSorted(List<IndexedStack> start) {
		List<Integer> clicks = SortPlanner.plan(start);
		Simulator sim = replay(start, clicks);
		List<Stack> expected = SortPlanner.targetOf(stacksOf(start));
		assertEquals(expected, sim.snapshot());
	}

	private static List<Stack> stacksOf(List<IndexedStack> slots) {
		List<Stack> list = new ArrayList<>();
		for (IndexedStack s : slots) {
			list.add(s.stack());
		}
		return list;
	}

	@Test
	void alreadySortedNeedsNoClicks() {
		List<IndexedStack> start = chest(a(64), a(10), b(64), Stack.EMPTY);
		assertEquals(List.of(), SortPlanner.plan(start));
		assertEquals(List.of(a(64), a(10), b(64), Stack.EMPTY), SortPlanner.targetOf(stacksOf(start)));
	}

	@Test
	void mergesPartialStacksAndLeavesEmptyAtEnd() {
		List<IndexedStack> start = chest(a(32), b(64), a(32));
		assertEquals(List.of(a(64), b(64), Stack.EMPTY), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void mergeLeftoverWhenTwoPartialsOverflow() {
		List<IndexedStack> start = chest(a(50), a(50), Stack.EMPTY);
		assertEquals(List.of(a(64), a(36), Stack.EMPTY), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void packsManySmallStacksIntoFullOnes() {
		List<IndexedStack> start = chest(a(16), a(16), a(16), a(16), a(20));
		assertEquals(List.of(a(64), a(20), Stack.EMPTY, Stack.EMPTY, Stack.EMPTY), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void permutesUniqueItems() {
		List<IndexedStack> start = chest(c(1), b(1), a(1));
		assertEquals(List.of(a(1), b(1), c(1)), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void permutesWithoutAnEmptySlot() {
		List<IndexedStack> start = chest(c(8), b(8), a(8));
		assertSorted(start);
	}

	@Test
	void largerStacksComeBeforeTheRemainder() {
		List<IndexedStack> start = chest(a(20), b(64), a(64));
		assertEquals(List.of(a(64), a(20), b(64)), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void unstackablesDoNotMergeAndOrderByDamage() {
		Stack fresh = Stack.of("sword#0", 1, 1, SWORD_NEW);
		Stack worn = Stack.of("sword#40", 1, 1, SWORD_USED);
		List<IndexedStack> start = chest(worn, fresh, Stack.EMPTY);
		assertEquals(List.of(fresh, worn, Stack.EMPTY), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void usesMenuIndexesNotListOffsets() {
		List<IndexedStack> start = List.of(
				new IndexedStack(9, a(32)),
				new IndexedStack(10, a(32)),
				new IndexedStack(11, Stack.EMPTY));
		List<Integer> clicks = SortPlanner.plan(start);
		for (int click : clicks) {
			assertTrue(click == 9 || click == 10 || click == 11, "click must be a menu index, got " + click);
		}
		Simulator sim = replay(start, clicks);
		assertEquals(List.of(a(64), Stack.EMPTY, Stack.EMPTY), sim.snapshot());
	}

	@Test
	void emptyChestNeedsNoClicks() {
		List<IndexedStack> start = chest(Stack.EMPTY, Stack.EMPTY, Stack.EMPTY);
		assertEquals(List.of(), SortPlanner.plan(start));
	}

	@Test
	void fullMixedChestIsOnlyPermuted() {
		List<IndexedStack> start = chest(b(64), a(64), c(64), a(12));
		assertEquals(List.of(a(64), a(12), b(64), c(64)), SortPlanner.targetOf(stacksOf(start)));
		assertSorted(start);
	}

	@Test
	void everyPlanConservesItemsAndEndsSorted() {
		List<List<IndexedStack>> cases = List.of(
				chest(a(1), a(1), a(1), a(1)),
				chest(b(63), a(1), b(1), a(63)),
				chest(c(64), c(64), a(7), b(9), a(57)),
				chest(a(64), b(64), c(64), a(64)),
				chest(Stack.EMPTY, a(40), Stack.EMPTY, a(30), b(2)));
		for (List<IndexedStack> start : cases) {
			assertSorted(start);
		}
	}

	@Test
	void sortKeyOrdersByTabThenRegistryThenNameThenDamage() {
		Stack laterTab = Stack.of("x", 1, 64, new SortKey(5, 0, "a", 0));
		Stack earlierTab = Stack.of("y", 1, 64, new SortKey(1, 99, "z", 99));
		assertTrue(SortPlanner.compareStacks(earlierTab, laterTab) < 0);
		Stack lowId = Stack.of("x", 1, 64, new SortKey(1, 3, "m", 0));
		Stack highId = Stack.of("y", 1, 64, new SortKey(1, 9, "a", 0));
		assertTrue(SortPlanner.compareStacks(lowId, highId) < 0);
		assertTrue(SortPlanner.compareStacks(
				Stack.of("sword#0", 1, 1, SWORD_NEW),
				Stack.of("sword#40", 1, 1, SWORD_USED)) < 0);
	}

	@Test
	void inventorySizedRangeTwentySevenSlots() {
		Stack[] stacks = new Stack[27];
		for (int i = 0; i < 27; i++) {
			stacks[i] = Stack.EMPTY;
		}
		stacks[26] = a(20);
		stacks[10] = a(50);
		stacks[0] = b(3);
		stacks[15] = c(64);
		assertSorted(chest(stacks));
	}
}