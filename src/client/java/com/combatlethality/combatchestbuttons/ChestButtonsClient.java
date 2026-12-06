package com.combatlethality.combatchestbuttons;

import com.combatlethality.combatchestbuttons.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Adds vanilla-style "Deposit all" and "Take all" buttons beside chests, barrels,
 * ender chests and shulker boxes. Shift-clicking a button only moves item types
 * already on the other side.
 */
public class ChestButtonsClient implements ClientModInitializer {
	public static final String MOD_ID = "chestbuttons";
	public static final Logger LOGGER = LoggerFactory.getLogger("combatchestbuttons");

	private static final int BUTTON_HEIGHT = 16;
	private static final int GAP = 2;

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
		int buttonWidth = Math.max(font.width(depositText), font.width(takeText)) + 10;
		int left = acc.chestbuttons$getLeftPos();
		int top = acc.chestbuttons$getTopPos();
		int right = left + acc.chestbuttons$getImageWidth();
		int x = right + GAP;
		int y = top + 4;
		if (x + buttonWidth > width) {
			x = left - GAP - buttonWidth;
		}
		if (x < 0) {
			// Not enough room on either side: put both buttons in a row above the container.
			x = right - buttonWidth * 2 - GAP;
			y = Math.max(0, top - BUTTON_HEIGHT - GAP);
			Screens.getWidgets(screen).add(makeDeposit(containerScreen, depositText, x, y, buttonWidth));
			Screens.getWidgets(screen).add(makeTake(containerScreen, takeText, x + buttonWidth + GAP, y, buttonWidth));
		} else {
			Screens.getWidgets(screen).add(makeDeposit(containerScreen, depositText, x, y, buttonWidth));
			Screens.getWidgets(screen).add(makeTake(containerScreen, takeText, x, y + BUTTON_HEIGHT + GAP, buttonWidth));
		}
	}

	private static Button makeDeposit(AbstractContainerScreen<?> screen, Component text, int x, int y, int w) {
		return Button.builder(text, b -> moveItems(screen, true, Minecraft.getInstance().hasShiftDown()))
				.bounds(x, y, w, BUTTON_HEIGHT)
				.tooltip(Tooltip.create(Component.translatable("chestbuttons.deposit.tooltip")))
				.build();
	}

	private static Button makeTake(AbstractContainerScreen<?> screen, Component text, int x, int y, int w) {
		return Button.builder(text, b -> moveItems(screen, false, Minecraft.getInstance().hasShiftDown()))
				.bounds(x, y, w, BUTTON_HEIGHT)
				.tooltip(Tooltip.create(Component.translatable("chestbuttons.take.tooltip")))
				.build();
	}

	private static void moveItems(AbstractContainerScreen<?> screen, boolean deposit, boolean onlyMatching) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gameMode == null || mc.gui.screen() != screen) {
			return;
		}
		AbstractContainerMenu menu = screen.getMenu();
		if (!menu.getCarried().isEmpty()) {
			return; // don't run while the cursor is holding an item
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

	/** A key that treats two stacks as the same if vanilla would merge them. */
	static String itemKey(ItemStack stack) {
		if (stack.isEmpty()) {
			return "";
		}
		DataComponentMap components = stack.getComponents();
		return stack.getItem().toString() + "#" + components;
	}
}