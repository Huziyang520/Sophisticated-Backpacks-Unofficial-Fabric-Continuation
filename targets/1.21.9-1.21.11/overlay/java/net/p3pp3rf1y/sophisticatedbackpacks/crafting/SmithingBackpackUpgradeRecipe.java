package net.p3pp3rf1y.sophisticatedbackpacks.crafting;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;
import net.p3pp3rf1y.sophisticatedcore.crafting.IWrapperRecipe;
import net.p3pp3rf1y.sophisticatedcore.crafting.RecipeWrapperSerializer;

import java.util.Optional;

/**
 * Smithing upgrade of a backpack, e.g. diamond to netherite.
 * <p>
 * Stays a {@link SmithingTransformRecipe} subclass so every consumer that resolves smithing recipes by
 * class keeps working — JEI draws a smithing recipe through an extension registered for that exact type
 * and renders nothing at all for an unrelated {@code SmithingRecipe} implementation.
 */
public class SmithingBackpackUpgradeRecipe extends SmithingTransformRecipe implements IWrapperRecipe<SmithingTransformRecipe> {
	private final SmithingTransformRecipe compose;

	public SmithingBackpackUpgradeRecipe(SmithingTransformRecipe compose) {
		// 1.21.11 keeps the ingredients behind accessors and made the result field public; the widened
		// field is the only way to hand the composed result to the super constructor.
		super(compose.templateIngredient(), compose.baseIngredient(), compose.additionIngredient(), compose.result);
		this.compose = compose;
	}

	@Override
	public boolean isSpecial() {
		return true;
	}

	@Override
	public ItemStack assemble(SmithingRecipeInput inv, HolderLookup.Provider registries) {
		ItemStack upgradedBackpack = compose.assemble(inv, registries).copy();
		if (SophisticatedCore.isLogicalServerThread()) {
			// Only the base's own changes may carry over; its full component map would restore the base's
			// item model and default components, turning the result back into the item it was upgraded from.
			getBackpack(inv).map(ItemStack::getComponentsPatch).ifPresent(upgradedBackpack::applyComponents);
			IBackpackWrapper wrapper = BackpackWrapper.fromStack(upgradedBackpack);
			BackpackItem backpackItem = ((BackpackItem) upgradedBackpack.getItem());
			wrapper.setSlotNumbers(backpackItem.getNumberOfSlots(), backpackItem.getNumberOfUpgradeSlots());
		}
		return upgradedBackpack;
	}

	private Optional<ItemStack> getBackpack(SmithingRecipeInput inv) {
		ItemStack slotStack = inv.getItem(1);
		if (slotStack.getItem() instanceof BackpackItem) {
			return Optional.of(slotStack);
		}
		return Optional.empty();
	}

	@Override
	@SuppressWarnings("unchecked")
	public RecipeSerializer<SmithingTransformRecipe> getSerializer() {
		return (RecipeSerializer<SmithingTransformRecipe>) (RecipeSerializer<?>) ModItems.SMITHING_BACKPACK_UPGRADE_RECIPE_SERIALIZER.get();
	}

	@Override
	public SmithingTransformRecipe getCompose() {
		return compose;
	}

	public static RecipeSerializer<SmithingBackpackUpgradeRecipe> createSerializer() {
		return RecipeWrapperSerializer.create(SmithingBackpackUpgradeRecipe::new, RecipeSerializer.SMITHING_TRANSFORM);
	}
}
