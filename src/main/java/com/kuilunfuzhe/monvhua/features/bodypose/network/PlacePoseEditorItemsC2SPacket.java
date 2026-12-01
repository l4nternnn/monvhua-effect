package com.kuilunfuzhe.monvhua.features.bodypose.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import java.util.ArrayList;
import java.util.List;

public record PlacePoseEditorItemsC2SPacket(List<ItemPlacement> items,
											boolean fixedBase, double baseX, double baseY, double baseZ) implements CustomPacketPayload {
	public static final Type<PlacePoseEditorItemsC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "place_pose_editor_items"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PlacePoseEditorItemsC2SPacket> CODEC = StreamCodec.ofMember(PlacePoseEditorItemsC2SPacket::write, PlacePoseEditorItemsC2SPacket::new);
	private static final int MAX_ITEMS = 64;

	private static boolean registered = false;

	public PlacePoseEditorItemsC2SPacket(List<ItemPlacement> items) {
		this(items, false, 0.0D, 0.0D, 0.0D);
	}

	public PlacePoseEditorItemsC2SPacket(List<ItemPlacement> items, double baseX, double baseY, double baseZ) {
		this(items, true, baseX, baseY, baseZ);
	}

	public PlacePoseEditorItemsC2SPacket {
		items = List.copyOf(items.size() > MAX_ITEMS ? items.subList(0, MAX_ITEMS) : items);
	}

	private PlacePoseEditorItemsC2SPacket(RegistryFriendlyByteBuf buf) {
		this(readItems(buf), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(Math.min(this.items.size(), MAX_ITEMS));
		for (int i = 0; i < Math.min(this.items.size(), MAX_ITEMS); i++) {
			ItemPlacement item = this.items.get(i);
			buf.writeResourceLocation(item.itemId());
			buf.writeFloat(item.offsetX());
			buf.writeFloat(item.offsetY());
			buf.writeFloat(item.offsetZ());
			buf.writeFloat(item.pitch());
			buf.writeFloat(item.yaw());
			buf.writeFloat(item.roll());
			buf.writeVarInt(item.displayContext().getId());
		}
		buf.writeBoolean(this.fixedBase);
		buf.writeDouble(this.baseX);
		buf.writeDouble(this.baseY);
		buf.writeDouble(this.baseZ);
	}

	private static List<ItemPlacement> readItems(RegistryFriendlyByteBuf buf) {
		int count = Math.min(buf.readVarInt(), MAX_ITEMS);
		List<ItemPlacement> items = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			items.add(new ItemPlacement(
					buf.readResourceLocation(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					buf.readFloat(),
					ItemDisplayContext.BY_ID.apply(buf.readVarInt())));
		}
		return items;
	}

	public static void register() {
		if (!registered) {
			PayloadTypeRegistry.playC2S().register(ID, CODEC);
			registered = true;
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return ID;
	}

	public record ItemPlacement(ResourceLocation itemId,
								float offsetX, float offsetY, float offsetZ,
								float pitch, float yaw, float roll,
								ItemDisplayContext displayContext) {
		public ItemPlacement(ResourceLocation itemId,
							 float offsetX, float offsetY, float offsetZ,
							 float pitch, float yaw, float roll) {
			this(itemId, offsetX, offsetY, offsetZ, pitch, yaw, roll, ItemDisplayContext.FIXED);
		}

		public ItemPlacement {
			if (displayContext == null) {
				displayContext = ItemDisplayContext.FIXED;
			}
		}
	}
}
