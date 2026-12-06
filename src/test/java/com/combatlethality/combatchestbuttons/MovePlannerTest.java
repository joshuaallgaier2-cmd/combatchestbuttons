package com.combatlethality.combatchestbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.combatlethality.combatchestbuttons.MovePlanner.Slot;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovePlannerTest {
	private static Slot container(int index, String item, int count, int max) {
		return new Slot(index, -1, item, count, max, true, true, true);
	}

	private static Slot emptyContainer(int index) {
		return new Slot(index, -1, "", 0, 64, true, true, true);
	}

	private static Slot player(int invSlot, String item, int count, int max) {
		return new Slot(100 + invSlot, invSlot, item, count, max, true, true, true);
	}

	private static Slot emptyPlayer(int invSlot) {
		return new Slot(100 + invSlot, invSlot, "", 0, 64, true, true, true);
	}

	/** A typical single chest: 27 container slots, then 27 main, then 9 hotbar. */
	private static List<Slot> chestMenu() {
		List<Slot> slots = new ArrayList<>();
		for (int i = 0; i < 27; i++) {
			slots.add(emptyContainer(i));
		}
		for (int i = 9; i < 36; i++) {
			slots.add(emptyPlayer(i));
		}
		for (int i = 0; i < 9; i++) {
			slots.add(emptyPlayer(i));
		}
		return slots;
	}

	@Test
	void depositMovesMainInventoryNotHotbar() {
		List<Slot> menu = chestMenu();
		menu.set(27, player(9, "dirt", 64, 64)); // first main-inventory slot
		menu.set(27 + 26, player(35, "stone", 16, 64)); // last main-inventory slot
		menu.set(27 + 27, player(0, "diamond", 1, 64)); // hotbar, must stay
		assertEquals(List.of(100 + 9, 100 + 35), MovePlanner.plan(menu, true, false));
	}

	@Test
	void takeMovesContainerIntoInventoryIncludingHotbar() {
		List<Slot> menu = chestMenu();
		menu.set(0, container(0, "oak_log", 64, 64));
		menu.set(5, container(5, "cobble", 32, 64));
		// destinations include hotbar (empty) so there is room
		assertEquals(List.of(0, 5), MovePlanner.plan(menu, false, false));
	}

	@Test
	void takeDoesNotTargetArmorSlots() {
		List<Slot> menu = chestMenu();
		menu.add(new Slot(200, 36, "", 0, 64, true, true, true)); // armor, ignored as destination
		menu.set(0, container(0, "dirt", 1, 64));
		// still plans the take because hotbar/main are empty
		assertEquals(List.of(0), MovePlanner.plan(menu, false, false));
	}

	@Test
	void depositShiftOnlyMovesTypesAlreadyInTheChest() {
		List<Slot> menu = chestMenu();
		menu.set(0, container(0, "dirt", 10, 64));
		menu.set(27, player(9, "dirt", 64, 64));
		menu.set(28, player(10, "stone", 64, 64));
		assertEquals(List.of(100 + 9), MovePlanner.plan(menu, true, true));
	}

	@Test
	void takeShiftOnlyMovesTypesAlreadyInTheInventory() {
		List<Slot> menu = chestMenu();
		menu.set(0, container(0, "dirt", 64, 64));
		menu.set(1, container(1, "stone", 64, 64));
		menu.set(27 + 27, player(0, "dirt", 8, 64)); // dirt already in hotbar
		assertEquals(List.of(0), MovePlanner.plan(menu, false, true));
	}

	@Test
	void shiftDoesNothingWhenTheOtherSideIsEmpty() {
		List<Slot> menu = chestMenu();
		menu.set(27, player(9, "dirt", 64, 64));
		assertEquals(List.of(), MovePlanner.plan(menu, true, true));
		menu = chestMenu();
		menu.set(0, container(0, "dirt", 64, 64));
		assertEquals(List.of(), MovePlanner.plan(menu, false, true));
	}

	@Test
	void skipsWhenThereIsNoRoom() {
		List<Slot> menu = chestMenu();
		// fill every container slot with unstackable-with-dirt items, full
		for (int i = 0; i < 27; i++) {
			menu.set(i, container(i, "stone", 64, 64));
		}
		menu.set(27, player(9, "dirt", 64, 64));
		assertEquals(List.of(), MovePlanner.plan(menu, true, false));
	}

	@Test
	void stacksOntoAPartialMatchingStack() {
		List<Slot> menu = chestMenu();
		for (int i = 0; i < 27; i++) {
			menu.set(i, container(i, "stone", 64, 64));
		}
		menu.set(3, container(3, "dirt", 10, 64)); // only dirt space
		menu.set(27, player(9, "dirt", 20, 64));
		assertEquals(List.of(100 + 9), MovePlanner.plan(menu, true, false));
	}

	@Test
	void doesNotMergeDifferentItemsOrFullStacks() {
		Slot dest = container(0, "dirt", 64, 64);
		Slot dirt = player(9, "dirt", 1, 64);
		Slot stone = player(10, "stone", 1, 64);
		assertFalse(dest.hasRoomFor(dirt));
		assertFalse(dest.hasRoomFor(stone));
		assertTrue(container(1, "dirt", 63, 64).hasRoomFor(dirt));
		assertFalse(container(1, "dirt", 63, 64).hasRoomFor(stone));
	}

	@Test
	void skipsEmptyAndLockedSources() {
		List<Slot> menu = chestMenu();
		menu.set(27, new Slot(109, 9, "dirt", 16, 64, false, true, true)); // mayPickup false
		assertEquals(List.of(), MovePlanner.plan(menu, true, false));
	}

	@Test
	void ignoresInactiveDestinations() {
		List<Slot> menu = chestMenu();
		for (int i = 0; i < 27; i++) {
			menu.set(i, new Slot(i, -1, "", 0, 64, true, true, false));
		}
		menu.set(27, player(9, "dirt", 16, 64));
		assertEquals(List.of(), MovePlanner.plan(menu, true, false));
	}

	@Test
	void emptyPlaceableSlotCountsAsRoom() {
		assertTrue(MovePlanner.hasRoomFor(List.of(emptyContainer(0)), player(9, "dirt", 1, 64)));
		assertFalse(MovePlanner.hasRoomFor(List.of(new Slot(0, -1, "", 0, 64, true, false, true)), player(9, "dirt", 1, 64)));
	}
}