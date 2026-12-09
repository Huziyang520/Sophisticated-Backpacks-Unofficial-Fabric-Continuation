package net.p3pp3rf1y.sophisticatedbackpacks.client.init;

import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.Block;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

import java.util.function.Supplier;

/**
 * Client-side block appearance: cloth/border tints and the render layer.
 * <p>
 * 1.21.11 falls back to {@link ChunkSectionLayer#SOLID} for unregistered blocks, which drops every
 * alpha value in the model — the tank panes become solid panels and the transparent parts of the
 * clips sheet turn into opaque quads that fight with the cloth behind them.
 */
public class ModBlockColors {
	private ModBlockColors() {
	}

	public static void registerBlockColorHandlers() {
		registerRenderLayers();

		ColorProviderRegistry.BLOCK.register((state, level, pos, tintIndex) -> {
			if (tintIndex < 0 || tintIndex > 1 || pos == null) {
				return -1;
			}
			return WorldHelper.getBlockEntity(level, pos, BackpackBlockEntity.class)
					.map(backpack -> tintIndex == 0 ? backpack.getBackpackWrapper().getMainColor() : backpack.getBackpackWrapper().getAccentColor())
					.orElse(getDefaultColor(tintIndex));
		}, ModBlocks.BACKPACKS.stream().map(Supplier::get).toArray(Block[]::new));
	}

	private static void registerRenderLayers() {
		for (Supplier<BackpackBlock> backpack : ModBlocks.BACKPACKS) {
			BlockRenderLayerMap.putBlock(backpack.get(), ChunkSectionLayer.CUTOUT);
		}
	}

	private static int getDefaultColor(int tintIndex) {
		return tintIndex == 0 ? BackpackWrapper.DEFAULT_MAIN_COLOR : BackpackWrapper.DEFAULT_ACCENT_COLOR;
	}
}
