package net.p3pp3rf1y.sophisticatedbackpacks.compat.trinkets;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.Trinket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 让背部饰品槽里的背包按胸甲槽处理，使升级的 tick 照常运行。
 */
public class BackpackTrinket implements Trinket {
	@Override
	public void tick(ItemStack stack, SlotReference slot, LivingEntity entity) {
		stack.inventoryTick(entity.level(), entity, EquipmentSlot.CHEST);
	}
}
