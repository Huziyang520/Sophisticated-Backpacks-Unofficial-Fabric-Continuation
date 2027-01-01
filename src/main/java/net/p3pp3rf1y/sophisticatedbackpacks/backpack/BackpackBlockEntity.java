package net.p3pp3rf1y.sophisticatedbackpacks.backpack;

import net.minecraft.core.HolderGetter;

import net.p3pp3rf1y.sophisticatedcore.platform.SlottedStackStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.controller.ControllerBlockEntityBase;
import net.p3pp3rf1y.sophisticatedcore.controller.IControllableStorage;
import net.p3pp3rf1y.sophisticatedcore.fluid.EmptyFluidHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.CachedFailedInsertInventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.renderdata.RenderInfo;
import net.p3pp3rf1y.sophisticatedcore.renderdata.TankPosition;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;
import net.p3pp3rf1y.sophisticatedcore.util.RegistryHelper;
import net.p3pp3rf1y.sophisticatedcore.util.WorldHelper;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.Optional;

import static net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlock.*;
import static net.p3pp3rf1y.sophisticatedbackpacks.init.ModBlocks.BACKPACK_TILE_TYPE;

public class BackpackBlockEntity extends BlockEntity implements IControllableStorage {
	@Nullable
	private BlockPos controllerPos = null;
	private IBackpackWrapper backpackWrapper = IBackpackWrapper.Noop.INSTANCE;
	private boolean updateBlockRender = true;

	private boolean chunkBeingUnloaded = false;
	private boolean triedUnpackingLoot = false;

	@Nullable
	private SlottedStackStorage externalItemHandler;
	@Nullable
	private IStorageFluidHandler externalFluidHandler;
	@Nullable
	private net.p3pp3rf1y.sophisticatedcore.api.energy.EnergyStorage externalEnergyStorage;
	@Nullable

	public BackpackBlockEntity(BlockPos pos, BlockState state) {
		super(BACKPACK_TILE_TYPE.get(), pos, state);
	}

	public void setBackpack(ItemStack backpack) {
		backpackWrapper = BackpackWrapper.fromStack(backpack);
		backpackWrapper.setContentsChangeHandler(() -> {
			setChanged();
			updateBlockRender = false;
			WorldHelper.notifyBlockUpdate(this);
		});
		backpackWrapper.setInventorySlotChangeHandler(this::setChanged);
		backpackWrapper.setUpgradeCachesInvalidatedHandler(this::invalidateHandlers);
		if (level != null && !level.isClientSide()) {
			setChanged();
		}
	}

	@Override
	public void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
		super.loadAdditional(input);
		CompoundTag tag = input.read("data", CompoundTag.CODEC).orElseGet(CompoundTag::new);
		setBackpackFromNbt(tag);

		// If updateBlockRender exists we are in an update packet load
		if (tag.contains("updateBlockRender")) {
			if (tag.getBoolean("updateBlockRender").orElse(false)) {
				WorldHelper.notifyBlockUpdate(this);
			}
		} else {
			loadControllerPos(tag);

			if (level != null && !level.isClientSide()) {
				removeControllerPos();
				tryToAddToController();
			}

			WorldHelper.notifyBlockUpdate(this);
		}
	}

	@Override
	public void sophisticatedCore_onLoad() {
		super.sophisticatedCore_onLoad();
		registerWithControllerOnLoad();
	}

	private void setBackpackFromNbt(CompoundTag nbt) {
		RegistryHelper.getRegistryAccess().ifPresent(registryAccess -> net.p3pp3rf1y.sophisticatedcore.util.CodecHelper.OVERSIZED_ITEM_STACK_CODEC
				.parse(registryAccess.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), nbt.getCompoundOrEmpty("backpackData"))
				.result()
				.ifPresent(this::setBackpack));
	}

	@Override
	protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
		super.saveAdditional(output);
		CompoundTag tag = new CompoundTag();
		writeBackpack(tag);
		saveControllerPos(tag);
		output.store("data", CompoundTag.CODEC, tag);
	}

	private void writeBackpack(CompoundTag ret) {
		ItemStack backpackCopy = backpackWrapper.getBackpack().copy();
		net.p3pp3rf1y.sophisticatedcore.util.RegistryHelper.getRegistryAccess().ifPresent(access ->
				ret.put("backpackData", net.p3pp3rf1y.sophisticatedcore.util.CodecHelper.OVERSIZED_ITEM_STACK_CODEC
						.encode(backpackCopy, access.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), new CompoundTag())
						.getOrThrow()));
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		CompoundTag ret = super.getUpdateTag(registries);
		CompoundTag data = new CompoundTag();
		writeBackpack(data);
		data.putBoolean("updateBlockRender", updateBlockRender);
		ret.store("data", CompoundTag.CODEC, data);
		updateBlockRender = true;
		return ret;
	}

	@Nullable
	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** This is inside {@link #loadAdditional} **/
	/*@Override
	public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
		CompoundTag tag = pkt.getTag();
		if (tag == null) {
			return;
		}

		setBackpackFromNbt(tag);
		if (tag.getBoolean("updateBlockRender").orElse(false)) {
			WorldHelper.notifyBlockUpdate(this);
		}
	}*/

	public IBackpackWrapper getBackpackWrapper() {
		return backpackWrapper;
	}

	private void invalidateHandlers() {
		sophisticatedCore_invalidateCapabilities();
		externalItemHandler = null;
		externalFluidHandler = null;
		externalEnergyStorage = null;
	}

	private boolean isBlockConnectionDisallowed(@Nullable Direction direction) {
		return direction != null && level != null && Config.SERVER.noConnectionBlocks.isBlockConnectionDisallowed(level.getBlockState(getBlockPos().relative(direction)).getBlock());
	}

	@Nullable
	public SlottedStackStorage getExternalItemHandler(@Nullable Direction direction) {
		if (isBlockConnectionDisallowed(direction)) {
			return null;
		}
		if (externalItemHandler == null) {
			if (!triedUnpackingLoot && level != null && !level.isClientSide()) {
				getBackpackWrapper().fillWithLootAndExtraItems(level, getBlockPos());
				triedUnpackingLoot = true;
			}
			externalItemHandler = new CachedFailedInsertInventoryHandler(() -> getBackpackWrapper().getInventoryForInputOutput(), () -> level != null ? level.getGameTime() : 0);
		}
		return externalItemHandler;
	}

	@Nullable
	public IStorageFluidHandler getExternalFluidHandler(@Nullable Direction direction) {
		if (isBlockConnectionDisallowed(direction)) {
			return null;
		}
		if (externalFluidHandler == null) {
			externalFluidHandler = getBackpackWrapper().getFluidHandler().map(IStorageFluidHandler.class::cast).orElse(EmptyFluidHandler.INSTANCE);
		}
		return externalFluidHandler;
	}

	@Nullable
	public net.p3pp3rf1y.sophisticatedcore.api.energy.EnergyStorage getExternalEnergyStorage(@Nullable Direction direction) {
		if (isBlockConnectionDisallowed(direction)) {
			return null;
		}
		if (externalEnergyStorage == null) {
			externalEnergyStorage = getBackpackWrapper().getEnergyStorage().orElse(net.p3pp3rf1y.sophisticatedcore.api.energy.EnergyStorage.EMPTY);
		}
		return externalEnergyStorage;
	}


	public void refreshRenderState() {
		BlockState state = getBlockState();
		state = state.setValue(LEFT_TANK, false);
		state = state.setValue(RIGHT_TANK, false);
		RenderInfo renderInfo = backpackWrapper.getRenderInfo();
		for (TankPosition pos : renderInfo.getTankRenderInfos().keySet()) {
			if (pos == TankPosition.LEFT) {
				state = state.setValue(LEFT_TANK, true);
			} else if (pos == TankPosition.RIGHT) {
				state = state.setValue(RIGHT_TANK, true);
			}
		}
		state = state.setValue(BATTERY, renderInfo.getBatteryRenderInfo().isPresent());
		Level l = Objects.requireNonNull(level);
		l.setBlockAndUpdate(worldPosition, state);
		l.updateNeighborsAt(worldPosition, state.getBlock());
		WorldHelper.notifyBlockUpdate(this);
	}

	public static void serverTick(Level level, BlockPos blockPos, BackpackBlockEntity backpackBlockEntity) {
		if (level.isClientSide()) {
			return;
		}
		backpackBlockEntity.backpackWrapper.getUpgradeHandler().getWrappersThatImplement(ITickableUpgrade.class).forEach(upgrade -> upgrade.tick(null, level, blockPos));
	}

	@Override
	public IStorageWrapper getStorageWrapper() {
		return backpackWrapper;
	}

	@Override
	public void setControllerPos(BlockPos controllerPos) {
		this.controllerPos = controllerPos;
		setChanged();
	}

	@Override
	public Optional<BlockPos> getControllerPos() {
		return Optional.ofNullable(controllerPos);
	}

	@Override
	public void removeControllerPos() {
		controllerPos = null;
	}

	@Override
	public BlockPos getStorageBlockPos() {
		return getBlockPos();
	}

	@Override
	public Level getStorageBlockLevel() {
		return Objects.requireNonNull(getLevel());
	}

	@Override
	public boolean canConnectStorages() {
		return false;
	}

	@Override
	public void unregisterController() {
		IControllableStorage.super.unregisterController();
		backpackWrapper.unregisterOnSlotsChangeListener();
		backpackWrapper.unregisterOnInventoryHandlerRefreshListener();
	}

	@Override
	public void registerController(ControllerBlockEntityBase controllerBlockEntity) {
		IControllableStorage.super.registerController(controllerBlockEntity);
		if (level != null && !level.isClientSide()) {
			backpackWrapper.registerOnSlotsChangeListener(this::changeSlots);
			backpackWrapper.registerOnInventoryHandlerRefreshListener(this::registerInventoryStackListeners);
		}
	}

	@Override
	public void sophisticatedCore_onChunkUnloaded() {
		super.sophisticatedCore_onChunkUnloaded();
		chunkBeingUnloaded = true;
	}

	@Override
	public void setRemoved() {
		if (!chunkBeingUnloaded && level != null) {
			removeFromController();
		}
		super.setRemoved();
	}
}
