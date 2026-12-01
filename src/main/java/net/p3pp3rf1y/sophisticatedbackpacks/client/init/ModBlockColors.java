package net.p3pp3rf1y.sophisticatedbackpacks.client.init;

import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

import java.util.List;
import java.util.function.Supplier;

/**
 * Tints a placed backpack with its own cloth and border colors.
 * <p>
 * 26.3 collects tints through a factory that fills an index-addressed list, so the entries are
 * appended in tint index order rather than returned per lookup.
 */
public class ModBlockColors {
	private static final BlockTintSource MAIN_COLOR_TINT = new BlockTintSource() {
		@Override
		public int color(BlockState state) {
			return BackpackWrapper.DEFAULT_MAIN_COLOR;
		}

		@Override
		public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return WorldHelper.getBlockEntity(level, pos, BackpackBlockEntity.class)
					.map(backpack -> backpack.getBackpackWrapper().getMainColor())
					.orElse(BackpackWrapper.DEFAULT_MAIN_COLOR);
		}

		@Override
		public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return colorInWorld(state, level, pos);
		}
	};

	private static final BlockTintSource ACCENT_COLOR_TINT = new BlockTintSource() {
		@Override
		public int color(BlockState state) {
			return BackpackWrapper.DEFAULT_ACCENT_COLOR;
		}

		@Override
		public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return WorldHelper.getBlockEntity(level, pos, BackpackBlockEntity.class)
					.map(backpack -> backpack.getBackpackWrapper().getAccentColor())
					.orElse(BackpackWrapper.DEFAULT_ACCENT_COLOR);
		}

		@Override
		public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return colorInWorld(state, level, pos);
		}
	};

	private ModBlockColors() {
	}

	public static void registerBlockColorHandlers() {
		Block[] blocks = ModBlocks.BACKPACKS.stream().map(Supplier::get).toArray(Block[]::new);
		BlockColorRegistry.register(List.of(MAIN_COLOR_TINT, ACCENT_COLOR_TINT), blocks);
	}
}