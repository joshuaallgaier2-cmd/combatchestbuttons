package com.combatlethality.combatchestbuttons;

import com.combatlethality.combatchestbuttons.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Adds vanilla-style buttons beside chests, barrels, ender chests and shulker boxes:
 * Deposit all, Take all, Sort (the container) and Sort inventory (main inventory only).
 */
public class ChestButtonsClient implements ClientModInitializer {
	public static final String MOD_ID = "chestbuttons";
	public static final Logger LOGGER = LoggerFactory.getLogger("combatchestbuttons");

	private static final int BUTTON_HEIGHT = 16;
	private static final int GAP = 2;
	/** Vanilla container GUIs put the main inventory just above the hotbar, 76px from the bottom of the image. */
	private static final int MAIN_INVENTORY_FROM_BOTTOM = 76;

	@Override
	public void onInitializeClient() {
		ScreenEvents.AFTER_INIT.register(ChestButtonsClient::afterInit);
		LOGGER.info("CombatChestButtons loaded");
	}

	/** Vanilla uses {@link ContainerScreen} for chests, barrels and ender chests. */
	static boolean isChestLike(Screen screen) {
		return screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen;
	}

	private static void afterInit(Minecraft client, Screen screen, int width, int height) {
		if (!isChestLike(screen)) {
			return;
		}
		AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
		AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) containerScreen;
		Font font = client.font;
		Component depositText = Component.translatable("chestbuttons.deposit");
		Component takeText = Component.translatable("chestbuttons.take");
		Component sortText = Component.translatable("chestbuttons.sort");
		Component sortInvText = Component.translatable("chestbuttons.sortInventory");
		int buttonWidth = Math.max(
				Math.max(font.width(depositText), font.width(takeText)),
				Math.max(font.width(sortText), font.width(sortInvText))) + 10;

		int left = acc.chestbuttons$getLeftPos();
		int top = acc.chestbuttons$getTopPos();
		int imageWidth = acc.chestbuttons$getImageWidth();
		int imageHeight = acc.chestbuttons$getImageHeight();
		int right = left + imageWidth;
		int x = right + GAP;
		int y = top + 4;
		if (x + buttonWidth > width) {
			x = left - GAP - buttonWidth;
		}

		Button deposit = makeButton(depositText, "chestbuttons.deposit.tooltip",
				b -> moveItems(containerScreen, true, Minecraft.getInstance().hasShiftDown()));
		Button take = makeButton(takeText, "chestbuttons.take.tooltip",
				b -> moveItems(containerScreen, false, Minecraft.getInstance().hasShiftDown()));
		Button sort = makeButton(sortText, "chestbuttons.sort.tooltip",
				b -> sortSlots(containerScreen, false));
		Button sortInv = makeButton(sortInvText, "chestbuttons.sortInventory.tooltip",
				b -> sortSlots(containerScreen, true));

		if (x < 0) {
			// Not enough room on either side: 2x2 grid above the container.
			int gridW = buttonWidth * 2 + GAP;
			int gridH = BUTTON_HEIGHT * 2 + GAP;
			x = Math.max(0, right - gridW);
			y = Math.max(0, top - gridH - GAP);
			place(screen, deposit, x, y, buttonWidth);
			place(screen, take, x + buttonWidth + GAP, y, buttonWidth);
			place(screen, sort, x, y + BUTTON_HEIGHT + GAP, buttonWidth);
			place(screen, sortInv, x + buttonWidth + GAP, y + BUTTON_HEIGHT + GAP, buttonWidth);
		} else {
			place(screen, deposit, x, y, buttonWidth);
			place(screen, take, x, y + BUTTON_HEIGHT + GAP, buttonWidth);
			place(screen, sort, x, y + (BUTTON_HEIGHT + GAP) * 2, buttonWidth);
			int invY = top + imageHeight - MAIN_INVENTORY_FROM_BOTTOM;
			if (invY < y + (BUTTON_HEIGHT + GAP) * 3) {
				invY = y + (BUTTON_HEIGHT + GAP) * 3;
			}
			place(screen, sortInv, x, invY, buttonWidth);
		}
	}

	private static Button makeButton(Component text, String tooltipKey, Button.OnPress onPress) {
		return Button.builder(text, onPress)
				.size(80, BUTTON_HEIGHT)
				.tooltip(Tooltip.create(Component.translatable(tooltipKey)))
				.build();
	}

	private static void place(Screen screen, Button button, int x, int y, int w) {
		button.setRectangle(w, BUTTON_HEIGHT, x, y);
		Screens.getWidgets(screen).add(button);
	}

	private static void moveItems(AbstractContainerScreen<?> screen, boolean deposit, boolean onlyMatching) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gameMode == null || mc.gui.screen() != screen) {
			return;
		}
		AbstractContainerMenu menu = screen.getMenu();
		if (!menu.getCarried().isEmpty()) {
			return;
		}
		Inventory inv = player.getInventory();
		List<MovePlanner.Slot> slots = new ArrayList<>();
		for (net.minecraft.world.inventory.Slot slot : menu.slots) {
			ItemStack stack = slot.getItem();
			int playerIndex = slot.container == inv ? slot.getContainerSlot() : -1;
			int max = stack.isEmpty() ? 64 : slot.getMaxStackSize(stack);
			slots.add(new MovePlanner.Slot(
					slot.index,
					playerIndex,
					itemKey(stack),
					stack.getCount(),
					max,
					slot.mayPickup(player),
					true,
					slot.isActive()));
		}
		for (int index : MovePlanner.plan(slots, deposit, onlyMatching)) {
			mc.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.QUICK_MOVE, player);
		}
	}

	/**
	 * @param inventory if true, sort the player's main 27 inventory slots; otherwise sort the open container
	 */
	private static void sortSlots(AbstractContainerScreen<?> screen, boolean inventory) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gameMode == null || mc.gui.screen() != screen) {
			return;
		}
		AbstractContainerMenu menu = screen.getMenu();
		if (!menu.getCarried().isEmpty()) {
			return;
		}
		Inventory inv = player.getInventory();
		Map<Item, Integer> tabOrder = tabOrder();
		List<SortPlanner.IndexedStack> range = new ArrayList<>();
		for (net.minecraft.world.inventory.Slot slot : menu.slots) {
			if (!slot.isActive()) {
				continue;
			}
			boolean isPlayer = slot.container == inv;
			int playerIndex = isPlayer ? slot.getContainerSlot() : -1;
			boolean inRange = inventory
					? playerIndex >= 9 && playerIndex < 36
					: !isPlayer;
			if (!inRange) {
				continue;
			}
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty() && !slot.mayPickup(player)) {
				// Leave immovable items where they are; they are not part of the sort range.
				continue;
			}
			range.add(new SortPlanner.IndexedStack(slot.index, toPlannerStack(stack, slot, tabOrder)));
		}
		for (int index : SortPlanner.plan(range)) {
			mc.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.PICKUP, player);
		}
	}

	private static SortPlanner.Stack toPlannerStack(ItemStack stack, net.minecraft.world.inventory.Slot slot, Map<Item, Integer> tabOrder) {
		if (stack.isEmpty()) {
			return SortPlanner.Stack.EMPTY;
		}
		int max = Math.max(1, slot.getMaxStackSize(stack));
		Item item = stack.getItem();
		int tab = tabOrder.getOrDefault(item, Integer.MAX_VALUE);
		int registry = BuiltInRegistries.ITEM.getId(item);
		String name = stack.getHoverName().getString();
		int damage = stack.isDamageableItem() ? stack.getDamageValue() : 0;
		return SortPlanner.Stack.of(itemKey(stack), stack.getCount(), max, new SortPlanner.SortKey(tab, registry, name, damage));
	}

	/** First appearance of each item in the creative search tab, used as a stable "vanilla" order. */
	private static Map<Item, Integer> tabOrder() {
		Map<Item, Integer> order = new HashMap<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null && mc.player != null) {
			try {
				CreativeModeTabs.tryRebuildTabContents(
						mc.level.enabledFeatures(), mc.player.canUseGameMasterBlocks(), mc.level.registryAccess());
			} catch (RuntimeException e) {
				LOGGER.debug("Could not rebuild creative tabs; sorting by registry order", e);
			}
		}
		try {
			int i = 0;
			for (ItemStack stack : CreativeModeTabs.searchTab().getDisplayItems()) {
				order.putIfAbsent(stack.getItem(), i++);
			}
		} catch (RuntimeException e) {
			LOGGER.debug("Creative search tab is not ready; sorting by registry order", e);
		}
		return order;
	}

	/** A key that treats two stacks as the same if vanilla would merge them. */
	static String itemKey(ItemStack stack) {
		if (stack.isEmpty()) {
			return "";
		}
		DataComponentMap components = stack.getComponents();
		return stack.getItem().toString() + "#" + components;
	}
}