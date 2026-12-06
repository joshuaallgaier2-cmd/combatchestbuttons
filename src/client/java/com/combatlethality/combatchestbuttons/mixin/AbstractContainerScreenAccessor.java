package com.combatlethality.combatchestbuttons.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int chestbuttons$getLeftPos();

	@Accessor("topPos")
	int chestbuttons$getTopPos();

	@Accessor("imageWidth")
	int chestbuttons$getImageWidth();

	@Accessor("imageHeight")
	int chestbuttons$getImageHeight();
}