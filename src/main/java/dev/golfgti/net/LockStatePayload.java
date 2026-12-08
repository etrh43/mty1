package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What the last pin pressed did (the codes of {@code Bank}), and the pins that are set now. */
public record LockStatePayload(int mask, int code) implements CustomPayload {
	public static final CustomPayload.Id<LockStatePayload> ID = new CustomPayload.Id<>(GolfGti.id("lock_state"));
	public static final PacketCodec<RegistryByteBuf, LockStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, LockStatePayload::mask, PacketCodecs.VAR_INT, LockStatePayload::code, LockStatePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
