package com.combatlethality.combatchestbuttons;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** Boots Minecraft 26.3 headlessly and checks the container-screen accessor mixin applied. */
class MixinApplyTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static boolean hasMethod(Class<?> c, String name) {
		return Arrays.stream(c.getDeclaredMethods()).anyMatch(m -> m.getName().contains(name));
	}

	@Test
	void accessorMixinApplies() throws Exception {
		Class<?> screen = Class.forName("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen", false, getClass().getClassLoader());
		assertTrue(hasMethod(screen, "chestbuttons$getLeftPos"), "leftPos accessor");
		assertTrue(hasMethod(screen, "chestbuttons$getTopPos"), "topPos accessor");
		assertTrue(hasMethod(screen, "chestbuttons$getImageWidth"), "imageWidth accessor");
		assertTrue(hasMethod(screen, "chestbuttons$getImageHeight"), "imageHeight accessor");
	}

	@Test
	void mixinAuditPasses() {
		assertDoesNotThrow(() -> MixinEnvironment.getCurrentEnvironment().audit());
	}

	@Test
	void clientClassesLinkAgainstMinecraft() {
		for (String name : new String[] {"ChestButtonsClient", "MovePlanner", "SortPlanner"}) {
			assertDoesNotThrow(
					() -> Class.forName("com.combatlethality.combatchestbuttons." + name, true, getClass().getClassLoader()),
					name);
		}
	}
}