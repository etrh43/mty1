package dev.golfgti.crime;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * The crime that is not sexual: tying people up and questioning them, kidnap and ransom, the protection racket, the fear a village
 * feels, what survivors keep, and bodies left as messages. The decisions are in {@link Resolve}, {@link Ransom}, {@link Racket},
 * {@link Fear}, {@link Injuries} and {@link Display}, which know nothing of the game; the rest of this package applies them.
 * It is kept apart from the mod's intimacy code on purpose: whoever is tied is never a partner ({@link Captive#held}).
 */
public final class Crime {
	public static final Item ROPE = Registry.register(Registries.ITEM, GolfGti.id("rope"), new Item(new Item.Settings().maxCount(16)));
	public static final Item RANSOM_NOTE = Registry.register(Registries.ITEM, GolfGti.id("ransom_note"), new Item(new Item.Settings().maxCount(1)));
	public static final Item LEDGER = Registry.register(Registries.ITEM, GolfGti.id("protection_ledger"), new LedgerItem(new Item.Settings().maxCount(1)));
	public static final Item PLACARD = Registry.register(Registries.ITEM, GolfGti.id("warning_placard"), new Item(new Item.Settings().maxCount(16)));

	public static final Block INTERROGATION_CHAIR = Registry.register(Registries.BLOCK, GolfGti.id("interrogation_chair"),
			new InterrogationChairBlock(AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).strength(1.5f, 4f).sounds(BlockSoundGroup.WOOD).nonOpaque()));
	public static final Item INTERROGATION_CHAIR_ITEM = Registry.register(Registries.ITEM, GolfGti.id("interrogation_chair"), new BlockItem(INTERROGATION_CHAIR, new Item.Settings()));
	public static final Block STASH = Registry.register(Registries.BLOCK, GolfGti.id("stash"),
			new StashBlock(AbstractBlock.Settings.create().mapColor(MapColor.DIRT_BROWN).strength(0.6f).sounds(BlockSoundGroup.GRAVEL).pistonBehavior(PistonBehavior.DESTROY)));

	private Crime() {
	}

	public static void init() {
		Captive.init();
		Interrogate.init();
		Hostage.init();
		Protection.init();
		Dread.init();
		Scars.init();
		Message.init();
		Bank.init();
		Law.init();
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (source.getAttacker() instanceof ServerPlayerEntity player && entity.getWorld() instanceof ServerWorld world) {
				Protection.struck(world, player, entity);
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && source.getAttacker() instanceof ServerPlayerEntity player && entity.getWorld() instanceof ServerWorld world && Dread.witness(entity) && !Captive.held(entity)) {
				Dread.witnessed(world, player, entity.getPos(), taken >= 6f ? Fear.Act.WOUNDING : Fear.Act.BEATING, entity);
			}
			Scars.afterDamage(entity, source, taken);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getAttacker() instanceof ServerPlayerEntity player && entity.getWorld() instanceof ServerWorld world && !(entity instanceof ServerPlayerEntity)
					&& (entity instanceof VillagerEntity || Protection.shopkeeper(entity)) && !entity.isBaby()) {
				Dread.witnessed(world, player, entity.getPos(), Fear.Act.KILLING, entity);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(CommandManager.literal("golfgti")
				.then(CommandManager.literal("standing").executes(context -> {
					ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
					context.getSource().sendFeedback(() -> Dread.standing(context.getSource().getServer(), player), false);
					return 1;
				}))
				.then(CommandManager.literal("ledger").executes(context -> {
					Protection.list(context.getSource().getPlayerOrThrow());
					return 1;
				}))));
	}

	/**
	 * A right-click on an entity, before the game's own handling (which would open a trade). Null to let it go on. Everything
	 * about tying, questioning, notes, the ledger and placards is decided here.
	 */
	public static ActionResult use(net.minecraft.entity.player.PlayerEntity user, World world, Hand hand, Entity entity) {
		if (hand != Hand.MAIN_HAND || user.isSpectator() || !(entity instanceof LivingEntity target)) {
			return entity instanceof CorpseEntity && hand == Hand.MAIN_HAND && !user.isSpectator() && user.getStackInHand(hand).isOf(PLACARD) ? place(user, world, entity) : null;
		}
		ItemStack stack = user.getStackInHand(hand);
		boolean captive = entity instanceof VillagerEntity && Captive.held(entity);
		boolean shop = Protection.shopkeeper(target);
		boolean special = captive || stack.isOf(ROPE) && entity instanceof VillagerEntity || stack.isOf(RANSOM_NOTE) && entity instanceof VillagerEntity
				|| stack.isOf(LEDGER) && (entity instanceof VillagerEntity || shop);
		if (!(user instanceof ServerPlayerEntity player)) {
			return special ? ActionResult.SUCCESS : null;
		}
		if (!special) {
			ActionResult shut = Protection.refuses(player, target);
			return shut != null ? shut : Dread.trade(player, target);
		}
		if (entity instanceof VillagerEntity villager) {
			if (stack.isOf(ROPE)) {
				Captive.rope(player, villager, stack);
			} else if (stack.isOf(RANSOM_NOTE)) {
				Hostage.note(player, villager, stack);
			} else if (captive) {
				if (player.isSneaking() && stack.isEmpty()) {
					Captive.release(villager, player);
					player.sendMessage(Text.translatable("golfgti.msg.untied"), true);
				} else if (!Captive.feed(player, villager, stack)) {
					if (Captive.state(villager) == Restraint.CHAIR) {
						Interrogate.open(player, villager);
					} else {
						player.sendMessage(Text.translatable("golfgti.msg.bound_hint"), true);
					}
				}
			} else {
				player.sendMessage(Text.translatable("golfgti.msg.ledger_villager"), true);
			}
		} else if (entity instanceof PathAwareEntity npc) {
			Protection.ledger(player, npc);
		}
		return ActionResult.SUCCESS;
	}

	private static ActionResult place(net.minecraft.entity.player.PlayerEntity user, World world, Entity entity) {
		if (user instanceof ServerPlayerEntity player && entity instanceof CorpseEntity corpse) {
			Message.place(player, corpse, user.getStackInHand(Hand.MAIN_HAND));
		}
		return ActionResult.SUCCESS;
	}
}
