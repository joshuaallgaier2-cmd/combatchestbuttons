package com.combatlethality.combatchestbuttons;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure sort logic (no Minecraft types): merges partial stacks, then rearranges them
 * with ordinary left-click pickup/place actions so it works on a vanilla/Paper server.
 */
public final class SortPlanner {
	private SortPlanner() {
	}

	/** One stack in a slot or on the cursor. An empty stack has an empty {@code key}. */
	public record Stack(String key, int count, int max, SortKey sort) {
		public static final Stack EMPTY = new Stack("", 0, 0, SortKey.NONE);

		public static Stack of(String key, int count, int max, SortKey sort) {
			if (key == null || key.isEmpty() || count <= 0) {
				return EMPTY;
			}
			return new Stack(key, count, max, sort);
		}

		public boolean isEmpty() {
			return key == null || key.isEmpty() || count <= 0;
		}

		public boolean sameAs(Stack other) {
			if (isEmpty()) {
				return other == null || other.isEmpty();
			}
			return other != null && !other.isEmpty() && key.equals(other.key) && count == other.count;
		}

		public boolean sameKind(Stack other) {
			return !isEmpty() && other != null && !other.isEmpty() && key.equals(other.key);
		}
	}

	/** Sort order: creative-tab position, then registry id, then name, then damage (pristine first). Count is applied later (larger first). */
	public record SortKey(int tabOrder, int registryOrder, String name, int damage) implements Comparable<SortKey> {
		public static final SortKey NONE = new SortKey(Integer.MAX_VALUE, Integer.MAX_VALUE, "", 0);

		@Override
		public int compareTo(SortKey o) {
			int c = Integer.compare(tabOrder, o.tabOrder);
			if (c != 0) {
				return c;
			}
			c = Integer.compare(registryOrder, o.registryOrder);
			if (c != 0) {
				return c;
			}
			c = name.compareTo(o.name);
			if (c != 0) {
				return c;
			}
			return Integer.compare(damage, o.damage);
		}
	}

	public static int compareStacks(Stack a, Stack b) {
		if (a.isEmpty() && b.isEmpty()) {
			return 0;
		}
		if (a.isEmpty()) {
			return 1;
		}
		if (b.isEmpty()) {
			return -1;
		}
		int c = a.sort.compareTo(b.sort);
		if (c != 0) {
			return c;
		}
		c = a.key.compareTo(b.key);
		if (c != 0) {
			return c;
		}
		return Integer.compare(b.count, a.count); // larger stacks first
	}

	/**
	 * Planned left-clicks on the given sort-range slots, in order. Each value is the
	 * slot's {@code index} (the id sent in a pickup/place packet), not a list offset.
	 */
	public static List<Integer> plan(List<IndexedStack> slots) {
		Simulator sim = Simulator.from(slots);
		List<Integer> clicks = new ArrayList<>();
		if (sim.range.isEmpty()) {
			return clicks;
		}
		compact(sim, clicks);
		permute(sim, clicks);
		return clicks;
	}

	/** A slot in the sort range: menu slot index plus the stack currently there. */
	public record IndexedStack(int index, Stack stack) {
	}

	/** Result of packing a list of stacks: merged, sorted, empties at the end. Length matches the input. */
	public static List<Stack> targetOf(List<Stack> current) {
		List<Stack> packed = new ArrayList<>();
		List<Stack> seen = new ArrayList<>();
		for (Stack s : current) {
			if (s == null || s.isEmpty()) {
				continue;
			}
			boolean grouped = false;
			for (int i = 0; i < seen.size(); i++) {
				if (seen.get(i).sameKind(s)) {
					grouped = true;
					break;
				}
			}
			if (!grouped) {
				seen.add(s);
				int total = 0;
				int max = s.max;
				SortKey sort = s.sort;
				for (Stack t : current) {
					if (t != null && t.sameKind(s)) {
						total += t.count;
						max = Math.max(max, t.max);
					}
				}
				max = Math.max(1, max);
				while (total > max) {
					packed.add(Stack.of(s.key, max, max, sort));
					total -= max;
				}
				if (total > 0) {
					packed.add(Stack.of(s.key, total, max, sort));
				}
			}
		}
		packed.sort(SortPlanner::compareStacks);
		List<Stack> target = new ArrayList<>(packed);
		while (target.size() < current.size()) {
			target.add(Stack.EMPTY);
		}
		return target;
	}

	private static void compact(Simulator sim, List<Integer> clicks) {
		int guard = 0;
		int limit = Math.max(16, sim.range.size() * sim.range.size() * 4);
		while (guard++ < limit && mergeOnce(sim, clicks)) {
			// keep combining partial stacks of the same item
		}
	}

	private static boolean mergeOnce(Simulator sim, List<Integer> clicks) {
		for (int a = 0; a < sim.range.size(); a++) {
			Stack sa = sim.get(a);
			if (sa.isEmpty() || sa.count >= sa.max) {
				continue;
			}
			for (int b = 0; b < sim.range.size(); b++) {
				if (a == b) {
					continue;
				}
				Stack sb = sim.get(b);
				if (!sa.sameKind(sb) || sb.count >= sb.max) {
					continue;
				}
				// Pick up A, pour onto B; leftover goes back into the slot we emptied.
				sim.click(a, clicks);
				sim.click(b, clicks);
				if (!sim.cursor.isEmpty()) {
					int dest = sim.get(a).isEmpty() ? a : firstEmpty(sim);
					if (dest < 0) {
						// Should be impossible: picking up A freed a slot.
						throw new IllegalStateException("No empty slot for merge leftover");
					}
					sim.click(dest, clicks);
				}
				return true;
			}
		}
		return false;
	}

	private static void permute(Simulator sim, List<Integer> clicks) {
		List<Stack> target = targetOf(sim.snapshot());
		int guard = 0;
		int limit = Math.max(16, sim.range.size() * sim.range.size() * 4);
		while (guard++ < limit) {
			if (sim.cursor.isEmpty()) {
				int from = firstMismatch(sim, target);
				if (from < 0) {
					return;
				}
				sim.click(from, clicks);
			}
			if (sim.cursor.isEmpty()) {
				continue;
			}
			int to = destinationForCursor(sim, target);
			if (to < 0) {
				throw new IllegalStateException("Cursor item has no target slot: " + sim.cursor);
			}
			sim.click(to, clicks);
		}
		throw new IllegalStateException("Sort did not finish in " + limit + " clicks");
	}

	private static int firstMismatch(Simulator sim, List<Stack> target) {
		for (int i = 0; i < sim.range.size(); i++) {
			if (!sim.get(i).isEmpty() && !sim.get(i).sameAs(target.get(i))) {
				return i;
			}
		}
		return -1;
	}

	private static int destinationForCursor(Simulator sim, List<Stack> target) {
		for (int i = 0; i < sim.range.size(); i++) {
			if (sim.cursor.sameAs(target.get(i)) && !sim.get(i).sameAs(target.get(i))) {
				return i;
			}
		}
		return -1;
	}

	private static int firstEmpty(Simulator sim) {
		for (int i = 0; i < sim.range.size(); i++) {
			if (sim.get(i).isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	/** Applies vanilla left-click pickup/place rules to the sort-range slots. */
	public static final class Simulator {
		private final List<Integer> range;
		private final Stack[] stacks;
		private Stack cursor = Stack.EMPTY;

		private Simulator(List<Integer> range, Stack[] stacks) {
			this.range = range;
			this.stacks = stacks;
		}

		public static Simulator from(List<IndexedStack> slots) {
			List<Integer> range = new ArrayList<>(slots.size());
			Stack[] stacks = new Stack[slots.size()];
			for (int i = 0; i < slots.size(); i++) {
				range.add(slots.get(i).index());
				Stack s = slots.get(i).stack();
				stacks[i] = s == null ? Stack.EMPTY : s;
			}
			return new Simulator(range, stacks);
		}

		public Stack get(int rangeIndex) {
			return stacks[rangeIndex];
		}

		public Stack cursor() {
			return cursor;
		}

		public List<Stack> snapshot() {
			List<Stack> out = new ArrayList<>(stacks.length);
			for (Stack s : stacks) {
				out.add(s);
			}
			return out;
		}

		/** Counts of every merge key in the slots plus the cursor. */
		public java.util.Map<String, Integer> counts() {
			java.util.Map<String, Integer> map = new java.util.LinkedHashMap<>();
			addCount(map, cursor);
			for (Stack s : stacks) {
				addCount(map, s);
			}
			return map;
		}

		private static void addCount(java.util.Map<String, Integer> map, Stack s) {
			if (s != null && !s.isEmpty()) {
				map.merge(s.key, s.count, Integer::sum);
			}
		}

		public void click(int rangeIndex, List<Integer> clicks) {
			leftClick(rangeIndex);
			clicks.add(range.get(rangeIndex));
		}

		/** Replay a menu-index click (for tests). */
		public void clickMenuIndex(int menuIndex) {
			int i = range.indexOf(menuIndex);
			if (i < 0) {
				throw new IllegalArgumentException("Slot " + menuIndex + " is not in the sort range");
			}
			leftClick(i);
		}

		private void leftClick(int i) {
			Stack slot = stacks[i];
			if (cursor.isEmpty()) {
				if (!slot.isEmpty()) {
					cursor = slot;
					stacks[i] = Stack.EMPTY;
				}
				return;
			}
			if (slot.isEmpty()) {
				stacks[i] = cursor;
				cursor = Stack.EMPTY;
				return;
			}
			if (cursor.sameKind(slot)) {
				int space = slot.max - slot.count;
				if (space <= 0) {
					// Full same-item stack: swap (vanilla does this when no space is left).
					stacks[i] = cursor;
					cursor = slot;
					return;
				}
				if (cursor.count <= space) {
					stacks[i] = Stack.of(slot.key, slot.count + cursor.count, slot.max, slot.sort);
					cursor = Stack.EMPTY;
				} else {
					stacks[i] = Stack.of(slot.key, slot.max, slot.max, slot.sort);
					cursor = Stack.of(cursor.key, cursor.count - space, cursor.max, cursor.sort);
				}
				return;
			}
			stacks[i] = cursor;
			cursor = slot;
		}

		@Override
		public String toString() {
			return "cursor=" + cursor + " slots=" + java.util.Arrays.toString(stacks);
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Simulator s && Objects.equals(cursor, s.cursor) && java.util.Arrays.equals(stacks, s.stacks);
		}

		@Override
		public int hashCode() {
			return Objects.hash(cursor, java.util.Arrays.hashCode(stacks));
		}
	}
}