package dev.golfgti.village;

import dev.golfgti.GolfGti;
import dev.golfgti.block.VillageDecorBlock;
import dev.golfgti.combat.BodyArmor;
import dev.golfgti.combat.Firearm;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;

/**
 * The gun shop of the villages: its sign, the racks of long guns on its walls, the glass case of pistols on its
 * counter, the shelves of ammunition, the targets of the range behind, and the gunsmith who sells what is shown.
 * The building is a template of {@code tools/gen_village.py}; the fittings are drawn by {@code tools/gen_guns.py}.
 */
public final class GunShop {
	private static AbstractBlock.Settings metal() {
		return AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(3f, 8f).sounds(BlockSoundGroup.METAL).nonOpaque();
	}

	private static AbstractBlock.Settings wood() {
		return AbstractBlock.Settings.create().mapColor(MapColor.SPRUCE_BROWN).strength(2.5f, 6f).sounds(BlockSoundGroup.WOOD).nonOpaque();
	}

	// Boxes as VillageDecorBlock takes them: facing north, the wall the thing hangs on to the south
	public static final Block SIGN = Registry.register(Registries.BLOCK, GolfGti.id("gun_shop_sign"),
			new VillageDecorBlock(metal().luminance(state -> 10), false, new double[][] {{0, 3, 13, 16, 14, 16}}));
	public static final Item SIGN_ITEM = Registry.register(Registries.ITEM, GolfGti.id("gun_shop_sign"), new BlockItem(SIGN, new Item.Settings()));
	public static final Block RACK = Registry.register(Registries.BLOCK, GolfGti.id("gun_rack"),
			new VillageDecorBlock(wood(), false, new double[][] {{0, 0, 11, 16, 16, 16}}));
	public static final Item RACK_ITEM = Registry.register(Registries.ITEM, GolfGti.id("gun_rack"), new BlockItem(RACK, new Item.Settings()));
	public static final Block CASE = Registry.register(Registries.BLOCK, GolfGti.id("gun_display_case"),
			new VillageDecorBlock(wood(), false, new double[][] {{0, 0, 2, 16, 15, 14}}));
	public static final Item CASE_ITEM = Registry.register(Registries.ITEM, GolfGti.id("gun_display_case"), new BlockItem(CASE, new Item.Settings()));
	public static final Block SHELF = Registry.register(Registries.BLOCK, GolfGti.id("ammo_shelf"),
			new VillageDecorBlock(metal(), false, new double[][] {{0, 0, 8, 16, 16, 16}}));
	public static final Item SHELF_ITEM = Registry.register(Registries.ITEM, GolfGti.id("ammo_shelf"), new BlockItem(SHELF, new Item.Settings()));
	public static final Block TARGET = Registry.register(Registries.BLOCK, GolfGti.id("range_target"),
			new VillageDecorBlock(metal(), false, new double[][] {{2, 0, 7, 14, 16, 9}}));
	public static final Item TARGET_ITEM = Registry.register(Registries.ITEM, GolfGti.id("range_target"), new BlockItem(TARGET, new Item.Settings()));
	public static final List<Block> BLOCKS = List.of(SIGN, RACK, CASE, SHELF, TARGET);
	public static final List<Item> ITEMS = List.of(SIGN_ITEM, RACK_ITEM, CASE_ITEM, SHELF_ITEM, TARGET_ITEM);

	public static final EntityType<GunsmithEntity> GUNSMITH = Registry.register(Registries.ENTITY_TYPE, GolfGti.id("gunsmith"),
			EntityType.Builder.<GunsmithEntity>create(GunsmithEntity::new, SpawnGroup.MISC).dimensions(0.6f, 1.9f).eyeHeight(1.62f).maxTrackingRange(10).build("gunsmith"));
	public static final Item GUNSMITH_SPAWN_EGG = Registry.register(Registries.ITEM, GolfGti.id("gunsmith_spawn_egg"),
			new SpawnEggItem(GUNSMITH, 0x4A5236, 0xC8A24A, new Item.Settings()));

	private GunShop() {
	}

	static void init() {
		FabricDefaultAttributeRegistry.register(GUNSMITH, ShopNpc.attributes());
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main"))).register(entries -> {
			ITEMS.forEach(entries::add);
			entries.add(GUNSMITH_SPAWN_EGG);
		});
	}

	/** What the gunsmith sells: so many of a thing for so many emeralds. Nothing of it runs out. */
	public record Offer(int emeralds, Item item, int count) {
	}

	/** The guns from the least to the most, then what each is fed with, then what is worn against them. */
	public static List<Offer> stock() {
		return List.of(
				new Offer(16, GolfGti.FIREARMS.get(Firearm.Kind.PISTOL), 1),
				new Offer(20, GolfGti.REVOLVER, 1),
				new Offer(20, GolfGti.FIREARMS.get(Firearm.Kind.SAWN_OFF), 1),
				new Offer(28, GolfGti.SHOTGUN, 1),
				new Offer(30, GolfGti.FIREARMS.get(Firearm.Kind.SMG), 1),
				new Offer(44, GolfGti.FIREARMS.get(Firearm.Kind.CARBINE), 1),
				new Offer(52, GolfGti.FIREARMS.get(Firearm.Kind.ASSAULT_RIFLE), 1),
				new Offer(64, GolfGti.FIREARMS.get(Firearm.Kind.SNIPER_RIFLE), 1),
				new Offer(3, GolfGti.ROUND_9MM, 30),
				new Offer(4, GolfGti.REVOLVER_ROUND, 12),
				new Offer(4, GolfGti.BUCKSHOT_SHELL, 10),
				new Offer(4, GolfGti.SLUG_SHELL, 5),
				new Offer(5, GolfGti.ROUND_556, 30),
				new Offer(6, GolfGti.ROUND_762, 30),
				new Offer(6, GolfGti.ROUND_308, 10),
				new Offer(24, BodyArmor.PLATE_CARRIER, 1),
				new Offer(16, BodyArmor.BALLISTIC_HELMET, 1),
				new Offer(8, GolfGti.MACHETE, 1),
				new Offer(5, GolfGti.BRASS_KNUCKLES, 1));
	}
}
