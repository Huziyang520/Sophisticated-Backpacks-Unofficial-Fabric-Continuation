package net.p3pp3rf1y.sophisticatedbackpacks.backpack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.SharedConstants;
import net.minecraft.world.level.storage.LevelResource;
import com.mojang.serialization.Codec;
import net.p3pp3rf1y.sophisticatedbackpacks.SophisticatedBackpacks;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackSettingsHandler;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.Files;
import java.nio.file.Path;

public class BackpackStorage extends SavedData {
	private static final Codec<BackpackStorage> CODEC = CompoundTag.CODEC.xmap(
			BackpackStorage::load,
			BackpackStorage::save);

	private static final SavedDataType<BackpackStorage> TYPE = new SavedDataType<>(
			SophisticatedBackpacks.MOD_ID,
			BackpackStorage::new,
			CODEC,
			DataFixTypes.LEVEL);

	private final Map<UUID, CompoundTag> backpackContents = new HashMap<>();
	private static final BackpackStorage clientStorageCopy = new BackpackStorage();
	private static final BackpackStorage unavailableServerStorage = new BackpackStorage();
	private final Map<UUID, AccessLogRecord> accessLogRecords = new HashMap<>();

	private BackpackStorage() {
	}

	public static BackpackStorage get() {
		if (SophisticatedCore.isLogicalServerThread()) {
			MinecraftServer server = SophisticatedCore.getCurrentServer();
			ServerLevel overworld = server == null ? null : server.getLevel(Level.OVERWORLD);
			if (overworld == null) {
				SophisticatedBackpacks.LOGGER.error("Backpack storage requested before the overworld is available");
				return unavailableServerStorage;
			}
			DimensionDataStorage storage = overworld.getDataStorage();
			BackpackStorage cached = storage.get(TYPE);
			if (cached != null) {
				return cached;
			}
			BackpackStorage migrated = readLegacyStorage(storage, server);
			if (migrated != null) {
				storage.set(TYPE, migrated);
				return migrated;
			}
			return storage.computeIfAbsent(TYPE);
		}
		return clientStorageCopy;
	}

	private static BackpackStorage readLegacyStorage(DimensionDataStorage storage, MinecraftServer server) {
		Path dataDir = server.getWorldPath(LevelResource.ROOT).resolve("data");
		Path currentFile = dataDir.resolve(SophisticatedBackpacks.MOD_ID).resolve("backpacks.dat");
		Path legacyFile = dataDir.resolve(SophisticatedBackpacks.MOD_ID + ".dat");
		if (Files.exists(currentFile) || !Files.exists(legacyFile)) {
			return null;
		}
		try {
			CompoundTag root = storage.readTagFromDisk(legacyFile.getFileName().toString(), DataFixTypes.LEVEL,
					SharedConstants.getCurrentVersion().dataVersion().version());
			CompoundTag payload = root.getCompoundOrEmpty("data");
			CompoundTag source = payload.isEmpty() ? root : payload;
			return CODEC.parse(NbtOps.INSTANCE, source).resultOrPartial(
					error -> SophisticatedBackpacks.LOGGER.error("Failed to migrate legacy backpack storage: {}", error)).orElse(null);
		} catch (Exception e) {
			SophisticatedBackpacks.LOGGER.error("Failed to migrate legacy backpack storage", e);
			return null;
		}
	}

	private static BackpackStorage load(CompoundTag nbt) {
		BackpackStorage storage = new BackpackStorage();
		readBackpackContents(nbt, storage);
		readAccessLogs(nbt, storage);
		return storage;
	}

	private static void readAccessLogs(CompoundTag nbt, BackpackStorage storage) {
		ListTag accessLogsTag = nbt.getListOrEmpty("accessLogRecords");
		for (int i = 0; i < accessLogsTag.size(); i++) {
			AccessLogRecord alr = AccessLogRecord.deserializeFromNBT(accessLogsTag.getCompoundOrEmpty(i));
			if (alr != null) {
				storage.accessLogRecords.put(alr.getBackpackUuid(), alr);
			}
		}
	}

	private static void readBackpackContents(CompoundTag nbt, BackpackStorage storage) {
		ListTag contentsTag = nbt.getListOrEmpty("backpackContents");
		for (int i = 0; i < contentsTag.size(); i++) {
			CompoundTag uuidContentsPair = contentsTag.getCompoundOrEmpty(i);
			Tag uuidTag = uuidContentsPair.get("uuid");
			if (uuidTag == null) {
				SophisticatedBackpacks.LOGGER.warn("Skipping backpack contents entry {} without uuid", i);
				continue;
			}
			Optional<UUID> uuid = net.minecraft.core.UUIDUtil.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, uuidTag).result();
			if (uuid.isEmpty()) {
				SophisticatedBackpacks.LOGGER.warn("Skipping backpack contents entry {} with invalid uuid", i);
				continue;
			}
			storage.backpackContents.put(uuid.get(), uuidContentsPair.getCompoundOrEmpty("contents"));
		}
	}

	private CompoundTag save() {
		CompoundTag ret = new CompoundTag();
		writeBackpackContents(ret);
		writeAccessLogs(ret);
		return ret;
	}

	private void writeBackpackContents(CompoundTag ret) {
		ListTag backpackContentsNbt = new ListTag();
		for (Map.Entry<UUID, CompoundTag> entry : backpackContents.entrySet()) {
			CompoundTag uuidContentsPair = new CompoundTag();
			uuidContentsPair.put("uuid", net.minecraft.core.UUIDUtil.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, entry.getKey()).getOrThrow());
			uuidContentsPair.put("contents", entry.getValue());
			backpackContentsNbt.add(uuidContentsPair);
		}
		ret.put("backpackContents", backpackContentsNbt);
	}

	private void writeAccessLogs(CompoundTag ret) {
		ListTag accessLogsNbt = new ListTag();
		for (AccessLogRecord alr : accessLogRecords.values()) {
			accessLogsNbt.add(alr.serializeToNBT());
		}
		ret.put("accessLogRecords", accessLogsNbt);
	}

	public CompoundTag getOrCreateBackpackContents(UUID backpackUuid) {
		return backpackContents.computeIfAbsent(backpackUuid, uuid -> {
			setDirty();
			return new CompoundTag();
		});
	}

	public void putAccessLog(AccessLogRecord alr) {
		accessLogRecords.put(alr.getBackpackUuid(), alr);
		setDirty();
	}

	public void removeBackpackContents(UUID backpackUuid) {
		backpackContents.remove(backpackUuid);
		setDirty();
	}

	public void setBackpackContents(UUID backpackUuid, CompoundTag contents) {
		if (!backpackContents.containsKey(backpackUuid)) {
			backpackContents.put(backpackUuid, contents);
			updatedBackpackSettingsFlags.add(backpackUuid);
			setDirty();
		} else {
			CompoundTag currentContents = backpackContents.get(backpackUuid);
			for (String key : contents.keySet()) {
				//noinspection ConstantConditions - the key is one of the tag keys so there's no reason it wouldn't exist here
				currentContents.put(key, contents.get(key));

				if (key.equals(BackpackSettingsHandler.SETTINGS_TAG)) {
					updatedBackpackSettingsFlags.add(backpackUuid);
				}
			}
			setDirty();
		}
	}

	public Map<UUID, AccessLogRecord> getAccessLogs() {
		return accessLogRecords;
	}

	public int removeNonPlayerBackpackContents(boolean onlyWithEmptyInventory) {
		AtomicInteger numberRemoved = new AtomicInteger(0);
		backpackContents.entrySet().removeIf(entry -> {
			if (!accessLogRecords.containsKey(entry.getKey()) && (!onlyWithEmptyInventory || !entry.getValue().contains("inventory"))) {
				numberRemoved.incrementAndGet();
				return true;
			}
			return false;
		});
		if (numberRemoved.get() > 0) {
			setDirty();
		}
		return numberRemoved.get();
	}

	private final Set<UUID> updatedBackpackSettingsFlags = new HashSet<>();

	public boolean removeUpdatedBackpackSettingsFlag(UUID backpackUuid) {
		return updatedBackpackSettingsFlags.remove(backpackUuid);
	}

	public static void onClientWorldLoad(Minecraft mc, ClientLevel level) {
		//if (evt.getLevel().isClientSide()) {
			clientStorageCopy.backpackContents.clear();
			clientStorageCopy.accessLogRecords.clear();
		//}
	}
}
