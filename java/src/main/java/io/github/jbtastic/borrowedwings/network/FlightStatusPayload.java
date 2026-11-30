package io.github.jbtastic.borrowedwings.network;

import io.github.jbtastic.borrowedwings.BorrowedWings;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server → client: current flight phase and estimated remaining time for the HUD. */
public record FlightStatusPayload(FlightPhase phase, float remainingSeconds, float warnFirst, float warnSecond)
		implements CustomPacketPayload {
	public static final Type<FlightStatusPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(BorrowedWings.MOD_ID, "status"));

	public static final StreamCodec<RegistryFriendlyByteBuf, FlightStatusPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, p -> p.phase().ordinal(),
			ByteBufCodecs.FLOAT, FlightStatusPayload::remainingSeconds,
			ByteBufCodecs.FLOAT, FlightStatusPayload::warnFirst,
			ByteBufCodecs.FLOAT, FlightStatusPayload::warnSecond,
			(phase, remaining, first, second) -> new FlightStatusPayload(FlightPhase.values()[phase], remaining, first, second));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
