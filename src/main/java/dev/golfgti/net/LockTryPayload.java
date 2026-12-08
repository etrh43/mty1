package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** The player presses one pin of the lock they are picking. */
public record LockTryPayload(BlockPos pos, int pin) implements CustomPayload {
	public static final CustomPayload.Id<LockTryPayload> ID = new CustomPayload.Id<>(GolfGti.id("lock_try"));
	public static final PacketCodec<RegistryByteBuf, LockTryPayload> CODEC = PacketCodec.tuple(
			BlockPos.PACKET_CODEC, LockTryPayload::pos, PacketCodecs.VAR_INT, LockTryPayload::pin, LockTryPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
