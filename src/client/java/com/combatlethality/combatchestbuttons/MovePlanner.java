package com.combatlethality.combatchestbuttons;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure decision logic (no Minecraft types) so it can be unit tested.
 *
 * <p>Decides which slots to shift-click, in order, for Deposit all / Take all.
 */
public final class MovePlanner {
	private MovePlanner() {
	}

	/**
	 * One menu slot.
	 *
	 * @param index the menu slot index (what a click packet uses)
	 * @param playerContainerSlot inventory index if this is a player-inventory slot, otherwise -1
	 * @param itemKey identity of the stack for matching (empty string if empty); components included
	 * @param count current stack size
	 * @param maxStack how many of this item the slot can hold
	 * @param mayPickup whether the player can take this stack
	 * @param mayPlace whether this stack may be placed in the slot (only meaningful for empty slots)
	 * @param active whether the slot is currently usable
	 */
	public record Slot(
			int index,
			int playerContainerSlot,
			String itemKey,
			int count,
			int maxStack,
			boolean mayPickup,
			boolean mayPlace,
			boolean active) {
		public boolean isEmpty() {
			return itemKey == null || itemKey.isEmpty() || count <= 0;
		}

		public boolean isPlayer() {
			return playerContainerSlot >= 0;
		}

		/** Main inventory only (not the hotbar, not armor). Used as the Deposit-all source. */
		public boolean isPlayerMain() {
			return playerContainerSlot >= 9 && playerContainerSlot < 36;
		}

		/** Hotbar + main inventory (not armor). Used as the Take-all destination. */
		public boolean isPlayerStorage() {
			return playerContainerSlot >= 0 && playerContainerSlot < 36;
		}

		public boolean isContainer() {
			return playerContainerSlot < 0;
		}

		public boolean hasRoomFor(Slot stack) {
			if (!active || stack.isEmpty()) {
				return false;
			}
			if (isEmpty()) {
				return mayPlace;
			}
			return itemKey.equals(stack.itemKey) && count < maxStack;
		}
	}

	/** Menu slot indexes to shift-click, in order. Empty if nothing should move. */
	public static List<Integer> plan(List<Slot> slots, boolean deposit, boolean onlyMatching) {
		List<Slot> sources = new ArrayList<>();
		List<Slot> destinations = new ArrayList<>();
		for (Slot slot : slots) {
			if (deposit) {
				if (slot.isPlayerMain()) {
					sources.add(slot);
				} else if (slot.isContainer()) {
					destinations.add(slot);
				}
			} else if (slot.isContainer()) {
				sources.add(slot);
			} else if (slot.isPlayerStorage()) {
				destinations.add(slot);
			}
		}

		Set<String> allowed = null;
		if (onlyMatching) {
			allowed = new HashSet<>();
			for (Slot slot : destinations) {
				if (!slot.isEmpty()) {
					allowed.add(slot.itemKey);
				}
			}
			if (allowed.isEmpty()) {
				return List.of();
			}
		}

		List<Integer> clicks = new ArrayList<>();
		for (Slot slot : sources) {
			if (slot.isEmpty() || !slot.mayPickup) {
				continue;
			}
			if (allowed != null && !allowed.contains(slot.itemKey)) {
				continue;
			}
			if (hasRoomFor(destinations, slot)) {
				clicks.add(slot.index);
			}
		}
		return clicks;
	}

	public static boolean hasRoomFor(List<Slot> destinations, Slot stack) {
		for (Slot dest : destinations) {
			if (dest.hasRoomFor(stack)) {
				return true;
			}
		}
		return false;
	}
}