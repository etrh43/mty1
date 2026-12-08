package dev.golfgti.village;

import dev.golfgti.GolfGti;
import dev.golfgti.block.ClubSpeakerBlock;
import dev.golfgti.block.ClubSpeakerBlockEntity;
import dev.golfgti.block.StageLightBlock;
import dev.golfgti.block.StageLightBlockEntity;
import dev.golfgti.block.VillageDecorBlock;
import dev.golfgti.net.ChooseDancerPayload;
import dev.golfgti.net.OpenDancerChoicePayload;
import dev.golfgti.net.TouchDancerPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * What makes the Vanilla Unicorn a club besides its people: the lights over the stage, the curtain behind it,
 * the speakers and what is heard from them, and the choice of who dances in the VIP room.
 */
public final class Club {
	/** The music's beat, in ticks: the track is at 96 to the minute, and the dancers keep to it. */
	public static final float BEAT = 12.5f;
	/** The track is four sets of sixteen bars, one after another: how many, and how long each is in ticks. */
	public static final int SETS = 4;
	public static final float SET_TICKS = 16 * 4 * BEAT;

	public static final Block STAGE_LIGHT = Registry.register(Registries.BLOCK, GolfGti.id("stage_light"),
			new StageLightBlock(AbstractBlock.Settings.create().strength(1.5f, 6.0f).sounds(BlockSoundGroup.METAL).nonOpaque().luminance(state -> 9)));
	public static final Item STAGE_LIGHT_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stage_light"), new BlockItem(STAGE_LIGHT, new Item.Settings()));
	public static final Block SPEAKER = Registry.register(Registries.BLOCK, GolfGti.id("club_speaker"),
			new ClubSpeakerBlock(AbstractBlock.Settings.create().strength(1.5f, 6.0f).sounds(BlockSoundGroup.WOOD)));
	public static final Item SPEAKER_ITEM = Registry.register(Registries.ITEM, GolfGti.id("club_speaker"), new BlockItem(SPEAKER, new Item.Settings()));
	/** A velvet drop a few pixels thick, against the wall behind it. */
	public static final Block STAGE_CURTAIN = Registry.register(Registries.BLOCK, GolfGti.id("stage_curtain"),
			new VillageDecorBlock(AbstractBlock.Settings.create().strength(0.8f).sounds(BlockSoundGroup.WOOL).nonOpaque(), false,
					new double[][] {{0, 0, 14, 16, 16, 16}}));
	public static final Item STAGE_CURTAIN_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stage_curtain"), new BlockItem(STAGE_CURTAIN, new Item.Settings()));

	/** A wall panel with a hole at the height of the hips, for the stalls of the club. */
	public static final Block GLORYHOLE = Registry.register(Registries.BLOCK, GolfGti.id("gloryhole"),
			new dev.golfgti.block.GloryholeBlock(AbstractBlock.Settings.create().strength(1.0f).sounds(BlockSoundGroup.WOOD).nonOpaque(),
					new double[][] {{0, 0, 12, 16, 6, 16}, {0, 12, 12, 16, 16, 16}, {0, 6, 12, 5, 12, 16}, {11, 6, 12, 16, 12, 16}}));
	public static final Item GLORYHOLE_ITEM = Registry.register(Registries.ITEM, GolfGti.id("gloryhole"), new BlockItem(GLORYHOLE, new Item.Settings()));

	/**
	 * The stall panel of the clubs of 1.67.0: two pixels thick, flush with its front, a window 12.8 pixels across (the opening of HoleActs) from the floor to
	 * 15 pixels up, and at its back a ledge three quarters of a block high. The one on the far side shows through the window.
	 */
	public static final Block STALL_WINDOW = Registry.register(Registries.BLOCK, GolfGti.id("stall_window"),
			new dev.golfgti.block.StallWindowBlock(AbstractBlock.Settings.create().strength(1.0f).sounds(BlockSoundGroup.WOOD).nonOpaque(),
					new double[][] {{0, 15, 0, 16, 16, 2}, {0, 0, 0, 1.6, 15, 2}, {14.4, 0, 0, 16, 15, 2}, {0, 0, 10, 16, 12, 16}}));
	public static final Item STALL_WINDOW_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stall_window"), new BlockItem(STALL_WINDOW, new Item.Settings()));
	public static final Block STALL_LEDGE = Registry.register(Registries.BLOCK, GolfGti.id("stall_ledge"),
			new VillageDecorBlock(AbstractBlock.Settings.create().strength(1.0f).sounds(BlockSoundGroup.WOOD).nonOpaque(), false, new double[][] {{0, 0, 0, 16, 12, 16}}));
	public static final Item STALL_LEDGE_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stall_ledge"), new BlockItem(STALL_LEDGE, new Item.Settings()));
	/**
	 * The wall of the glory stall of 1.68.0: a panel two pixels thick flush with its front, with an opening 10 pixels across from the 9th pixel to the 15th
	 * (the opening of HoleActs); what is behind it is the closed space she is bent over into.
	 */
	public static final Block STALL_HOLE = Registry.register(Registries.BLOCK, GolfGti.id("stall_hole"),
			new dev.golfgti.block.StallHoleBlock(AbstractBlock.Settings.create().strength(1.0f).sounds(BlockSoundGroup.WOOD).nonOpaque(),
					new double[][] {{0, 0, 0, 16, 9, 2}, {0, 15, 0, 16, 16, 2}, {0, 9, 0, 3, 15, 2}, {13, 9, 0, 16, 15, 2}}));
	public static final Item STALL_HOLE_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stall_hole"), new BlockItem(STALL_HOLE, new Item.Settings()));
	/** A toilet: the bowl and its seat, the cistern behind. Facing north it has its back to the south. */
	public static final Block TOILET = Registry.register(Registries.BLOCK, GolfGti.id("toilet"),
			new VillageDecorBlock(AbstractBlock.Settings.create().strength(1.5f).sounds(BlockSoundGroup.STONE).nonOpaque(), false,
					new double[][] {{3.5, 0, 1.5, 12.5, 10, 12}, {3.5, 6, 11, 12.5, 16, 16}}));
	public static final Item TOILET_ITEM = Registry.register(Registries.ITEM, GolfGti.id("toilet"), new BlockItem(TOILET, new Item.Settings()));

	public static final BlockEntityType<StageLightBlockEntity> STAGE_LIGHT_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, GolfGti.id("stage_light"),
			BlockEntityType.Builder.<StageLightBlockEntity>create(StageLightBlockEntity::new, STAGE_LIGHT).build(null));
	public static final BlockEntityType<ClubSpeakerBlockEntity> SPEAKER_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, GolfGti.id("club_speaker"),
			BlockEntityType.Builder.<ClubSpeakerBlockEntity>create(ClubSpeakerBlockEntity::new, SPEAKER).build(null));

	/** The track as it is in the room, the same through a wall, the murmur of the house, and a tip taken. */
	public static final SoundEvent MUSIC = sound("club_music");
	public static final SoundEvent MUSIC_MUFFLED = sound("club_music_muffled");
	public static final SoundEvent CROWD = sound("club_crowd");
	public static final SoundEvent TIP = sound("club_tip");
	/** The house answering the stage: voices, a whistle, hands. */
	public static final SoundEvent CHEER = sound("club_cheer");
	public static final SoundEvent WHISTLE = sound("club_whistle");
	public static final SoundEvent APPLAUSE = sound("club_applause");

	private Club() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = GolfGti.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void init() {
		PayloadTypeRegistry.playS2C().register(OpenDancerChoicePayload.ID, OpenDancerChoicePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChooseDancerPayload.ID, ChooseDancerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseDancerPayload.ID, (payload, context) -> {
			if (context.player().getWorld().getEntityById(payload.dancer()) instanceof DancerEntity dancer) {
				dancer.choose(context.player(), payload.look(), payload.costume());
			}
		});
		PayloadTypeRegistry.playC2S().register(dev.golfgti.net.BedroomDancerPayload.ID, dev.golfgti.net.BedroomDancerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(dev.golfgti.net.BedroomDancerPayload.ID, (payload, context) -> {
			if (context.player().getWorld().getEntityById(payload.dancer()) instanceof DancerEntity dancer) {
				dancer.bedroom(context.player());
			}
		});
		PayloadTypeRegistry.playC2S().register(TouchDancerPayload.ID, TouchDancerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TouchDancerPayload.ID, (payload, context) -> {
			if (context.player().getWorld().getEntityById(payload.dancer()) instanceof DancerEntity dancer) {
				dancer.touch(context.player(), payload.more());
			}
		});
	}
}
