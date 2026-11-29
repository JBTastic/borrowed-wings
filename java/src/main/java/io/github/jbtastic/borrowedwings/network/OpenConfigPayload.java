package io.github.jbtastic.borrowedwings.network;

import io.github.jbtastic.borrowedwings.BorrowedWings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server → Client: Config-Oberflaeche oeffnen (fuer /borrowedwings menu). */
public record OpenConfigPayload() implements CustomPacketPayload {
	public static final OpenConfigPayload INSTANCE = new OpenConfigPayload();
	public static final Type<OpenConfigPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(BorrowedWings.MOD_ID, "open_config"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenConfigPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
