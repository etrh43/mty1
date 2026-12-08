package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** A player has set lock picks to a safe: the client shows its pins, those in the mask set already. */
public record OpenLockPayload(BlockPos pos, int mask) implements CustomPayload {
	public static final CustomPayload.Id<OpenLockPayload> ID = new CustomPayload.Id<>(GolfGti.id("open_lock"));
	public static final PacketCodec<RegistryByteBuf, OpenLockPayload> CODEC = PacketCodec.tuple(
			BlockPos.PACKET_CODEC, OpenLockPayload::pos, PacketCodecs.VAR_INT, OpenLockPayload::mask, OpenLockPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
