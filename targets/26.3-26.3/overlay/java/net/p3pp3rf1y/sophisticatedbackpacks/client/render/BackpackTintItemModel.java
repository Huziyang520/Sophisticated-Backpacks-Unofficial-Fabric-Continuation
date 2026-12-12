package net.p3pp3rf1y.sophisticatedbackpacks.client.render;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.platform.Transparency;
import com.mojang.math.Quadrant;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.FluidSprites;
import net.p3pp3rf1y.sophisticatedcore.platform.FluidStack;
import net.p3pp3rf1y.sophisticatedcore.renderdata.RenderInfo;
import net.p3pp3rf1y.sophisticatedcore.renderdata.TankPosition;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IRenderedBatteryUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IRenderedTankUpgrade;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Applies a backpack's cloth and border colors and layers the tank fluid and battery charge on top.
 * <p>
 * 26.3 has no item color registry, so every baked model gets its colors from tint layers during
 * update. Fluid and charge use separate baked block models, one per quarter level, drawn as extra
 * layers so the icon follows the backpack's contents without rebaking.
 */
public class BackpackTintItemModel implements ItemModel {
	private static final int CLOTH_TINT_INDEX = 0;
	private static final int BORDER_TINT_INDEX = 1;
	private static final int OVERLAY_TINT_INDEX = 0;
	private static final int CHARGE_COLOR = 0xFF3CE03C;
	/** Tank fluid box in model pixels, mirrored from the block model's tank cavity. */
	private static final float LEFT_TANK_X = 12.85F;
	private static final float RIGHT_TANK_X = 0.65F;
	private static final float TANK_FLUID_WIDTH = 2.5F;
	private static final float TANK_FLUID_DEPTH = 2.5F;
	private static final float TANK_FLUID_Y = 1.5F;
	private static final float TANK_FLUID_HEIGHT = 6F;
	private static final float TANK_FLUID_Z = 6.75F;

	private final ItemModel fallback;
	private final Map<String, ItemModel> variants;
	private final ItemModel[] leftFluidModels;
	private final ItemModel[] rightFluidModels;
	private final ItemModel[] chargeModels;

	public BackpackTintItemModel(ItemModel fallback, Map<String, ItemModel> variants, ItemModel[] leftFluidModels,
			ItemModel[] rightFluidModels, ItemModel[] chargeModels) {
		this.fallback = fallback;
		this.variants = variants;
		this.leftFluidModels = leftFluidModels;
		this.rightFluidModels = rightFluidModels;
		this.chargeModels = chargeModels;
	}

	@Override
	public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext context,
			ClientLevel level, ItemOwner owner, int seed) {
		IBackpackWrapper wrapper = BackpackWrapper.fromStack(stack);
		RenderInfo renderInfo = wrapper.getRenderInfo();
		ItemModel selected = variants.getOrDefault(getVariantKey(renderInfo), fallback);
		int baseLayer = state.activeLayerCount;
		selected.update(state, stack, resolver, context, level, owner, seed);
		if (state.isEmpty() || state.layers == null || state.activeLayerCount <= baseLayer || state.layers[baseLayer] == null) {
			return;
		}

		IntList baseTints = state.layers[baseLayer].tintLayers();
		baseTints.clear();
		int mainColor = wrapper.getMainColor();
		int accentColor = wrapper.getAccentColor();
		setTint(baseTints, CLOTH_TINT_INDEX, mainColor);
		setTint(baseTints, BORDER_TINT_INDEX, accentColor);
		// GUI item states are cached by model identity; colours must be part of it.
		state.appendModelIdentityElement(mainColor);
		state.appendModelIdentityElement(accentColor);
		addFluidLayer(state, stack, resolver, context, level, owner, seed, renderInfo, TankPosition.LEFT, leftFluidModels);
		addFluidLayer(state, stack, resolver, context, level, owner, seed, renderInfo, TankPosition.RIGHT, rightFluidModels);
		addChargeLayer(state, stack, resolver, context, level, owner, seed, renderInfo, chargeModels);
	}

	private static void addFluidLayer(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver,
			ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed, RenderInfo renderInfo,
			TankPosition position, ItemModel[] models) {
		IRenderedTankUpgrade.TankRenderInfo tankInfo = renderInfo.getTankRenderInfos().get(position);
		if (tankInfo == null) {
			return;
		}
		Optional<FluidStack> fluid = tankInfo.getFluid();
		if (fluid.isEmpty() || tankInfo.getFillRatio() <= 0) {
			return;
		}
		TextureAtlasSprite still = FluidSprites.getStillSprite(fluid.get().getFluid());
		if (still == null) {
			return;
		}
		int modelIndex = getLevelIndex(tankInfo.getFillRatio());
		if (modelIndex < 0 || modelIndex >= models.length) {
			return;
		}
		int layer = state.activeLayerCount;
		// The level model only supplies the layer's item transform, light flag and particle; its white
		// placeholder quads are swapped for the fluid's own still texture so the icon shows the fluid
		// instead of a white block (a fluid without a render handler has no tint to hide that).
		models[modelIndex].update(state, stack, resolver, context, level, owner, seed);
		if (state.activeLayerCount <= layer || state.layers[layer] == null) {
			return;
		}
		List<BakedQuad> quads = buildFluidQuads(still, tankInfo.getFillRatio(), position == TankPosition.LEFT);
		ItemStackRenderState.LayerRenderState layerState = state.layers[layer];
		layerState.setExtents(Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(quads)));
		layerState.setQuads(ItemQuads.split(quads));
		int color = FluidVariantRendering.getColor(fluid.get().getVariant());
		setTint(layerState.tintLayers(), OVERLAY_TINT_INDEX, color | 0xFF000000);
		state.appendModelIdentityElement(color);
	}

	private static List<BakedQuad> buildFluidQuads(TextureAtlasSprite sprite, float fillRatio, boolean left) {
		float x0 = (left ? LEFT_TANK_X : RIGHT_TANK_X) / 16F;
		float x1 = x0 + TANK_FLUID_WIDTH / 16F;
		float y0 = TANK_FLUID_Y / 16F;
		float y1 = y0 + fillRatio * TANK_FLUID_HEIGHT / 16F;
		float z0 = TANK_FLUID_Z / 16F;
		float z1 = z0 + TANK_FLUID_DEPTH / 16F;
		BakedQuad.MaterialInfo materialInfo = BakedQuad.MaterialInfo.of(
				new Material.Baked(sprite, false), Transparency.TRANSLUCENT, OVERLAY_TINT_INDEX, null, 0);
		// Side faces stretch the top of the still texture over the filled height, the same slice the
		// in-world tank draws, so both views of the same tank look alike.
		float sideV = 16F * fillRatio;
		List<BakedQuad> quads = new ArrayList<>(5);
		quads.add(fluidQuad(x0, y0, z0, x1, y1, z1, Direction.UP, sprite, materialInfo, 0F, 0F, 16F, 16F));
		quads.add(fluidQuad(x0, y0, z0, x1, y1, z1, Direction.NORTH, sprite, materialInfo, 0F, 0F, 16F, sideV));
		quads.add(fluidQuad(x0, y0, z0, x1, y1, z1, Direction.SOUTH, sprite, materialInfo, 0F, 0F, 16F, sideV));
		quads.add(fluidQuad(x0, y0, z0, x1, y1, z1, Direction.WEST, sprite, materialInfo, 0F, 0F, 16F, sideV));
		quads.add(fluidQuad(x0, y0, z0, x1, y1, z1, Direction.EAST, sprite, materialInfo, 0F, 0F, 16F, sideV));
		return quads;
	}

	private static BakedQuad fluidQuad(float x0, float y0, float z0, float x1, float y1, float z1, Direction direction,
			TextureAtlasSprite sprite, BakedQuad.MaterialInfo materialInfo, float minU, float minV, float maxU, float maxV) {
		Vector3fc from = new Vector3f(x0 * 16F, y0 * 16F, z0 * 16F);
		Vector3fc to = new Vector3f(x1 * 16F, y1 * 16F, z1 * 16F);
		CuboidFace.UVs uvs = new CuboidFace.UVs(minU, minV, maxU, maxV);
		FaceInfo faceInfo = FaceInfo.fromFacing(direction);
		Vector3fc[] positions = new Vector3fc[4];
		long[] packedUvs = new long[4];
		for (int vertex = 0; vertex < 4; vertex++) {
			positions[vertex] = faceInfo.getVertexInfo(vertex).select(from, to).div(16F);
			packedUvs[vertex] = UVPair.pack(sprite.getU(CuboidFace.getU(uvs, Quadrant.R0, vertex)),
					sprite.getV(CuboidFace.getV(uvs, Quadrant.R0, vertex)));
		}
		return new BakedQuad(positions[0], positions[1], positions[2], positions[3],
				packedUvs[0], packedUvs[1], packedUvs[2], packedUvs[3], direction, materialInfo);
	}

	private static void addChargeLayer(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver,
			ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed, RenderInfo renderInfo, ItemModel[] models) {
		Optional<IRenderedBatteryUpgrade.BatteryRenderInfo> battery = renderInfo.getBatteryRenderInfo();
		if (battery.isEmpty() || battery.get().getChargeRatio() <= 0) {
			return;
		}
		int modelIndex = getLevelIndex(battery.get().getChargeRatio());
		if (modelIndex < 0 || modelIndex >= models.length) {
			return;
		}
		int layer = state.activeLayerCount;
		models[modelIndex].update(state, stack, resolver, context, level, owner, seed);
		if (state.activeLayerCount > layer && state.layers[layer] != null) {
			setTint(state.layers[layer].tintLayers(), OVERLAY_TINT_INDEX, CHARGE_COLOR);
			state.appendModelIdentityElement(modelIndex);
		}
	}

	private static int getLevelIndex(float ratio) {
		return Math.max(1, Math.min(4, Mth.ceil(ratio * 4))) - 1;
	}

	private static String getVariantKey(RenderInfo renderInfo) {
		boolean leftTank = renderInfo.getTankRenderInfos().containsKey(TankPosition.LEFT);
		boolean rightTank = renderInfo.getTankRenderInfos().containsKey(TankPosition.RIGHT);
		boolean battery = renderInfo.getBatteryRenderInfo().isPresent();
		return (leftTank ? "tank" : "pouch") + "_" + (rightTank ? "tank" : "pouch") + "_" + (battery ? "battery" : "none");
	}

	private static void setTint(IntList tints, int tintIndex, int color) {
		while (tints.size() <= tintIndex) {
			tints.add(-1);
		}
		tints.set(tintIndex, color);
	}
}
