package net.p3pp3rf1y.sophisticatedbackpacks.client.init;

import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.world.level.block.Block;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

import java.util.function.Supplier;

public class ModBlockColors {
	private ModBlockColors() {
	}

	public static void registerBlockColorHandlers() {
		ColorProviderRegistry.BLOCK.register((state, level, pos, tintIndex) -> {
			if (tintIndex < 0 || tintIndex > 1 || pos == null) {
				return -1;
			}
			return WorldHelper.getBlockEntity(level, pos, BackpackBlockEntity.class)
					.map(backpack -> tintIndex == 0 ? backpack.getBackpackWrapper().getMainColor() : backpack.getBackpackWrapper().getAccentColor())
					.orElse(getDefaultColor(tintIndex));
		}, ModBlocks.BACKPACKS.stream().map(Supplier::get).toArray(Block[]::new));
	}

	private static int getDefaultColor(int tintIndex) {
		return tintIndex == 0 ? BackpackWrapper.DEFAULT_MAIN_COLOR : BackpackWrapper.DEFAULT_ACCENT_COLOR;
	}
}
