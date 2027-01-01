package net.p3pp3rf1y.sophisticatedbackpacks.init;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.DispenserBlock;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;

/**
 * Places a backpack in front of a dispenser, matching the vanilla block placing behavior.
 */
public class BackpackDispenseBehavior implements DispenseBehavior {
	public static final MapCodec<BackpackDispenseBehavior> MAP_CODEC = MapCodec.unit(BackpackDispenseBehavior::new);

	@Override
	public DispenseResult execute(BlockSource source, ItemStack stack) {
		if (stack.getItem() instanceof BackpackItem backpackItem) {
			Direction dispenserDirection = source.state().getValue(DispenserBlock.FACING);
			BlockPos blockpos = source.pos().relative(dispenserDirection);
			Direction against = source.level().isEmptyBlock(blockpos.below()) ? dispenserDirection.getOpposite() : Direction.UP;
			Direction facing = dispenserDirection.getAxis() == Direction.Axis.Y ? Direction.NORTH : dispenserDirection.getOpposite();
			if (backpackItem.tryPlace(null, facing, new DirectionalPlaceContext(source.level(), blockpos, dispenserDirection, stack, against)).consumesAction()) {
				return DispenseResult.success(stack);
			}
		}
		return DispenseResult.failure();
	}

	@Override
	public MapCodec<BackpackDispenseBehavior> codec() {
		return MAP_CODEC;
	}
}
