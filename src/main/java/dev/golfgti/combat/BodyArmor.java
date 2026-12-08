package dev.golfgti.combat;

import java.util.EnumMap;
import java.util.List;

import dev.golfgti.GolfGti;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;

/**
 * The plate carrier and the ballistic helmet: ordinary armour to the game (chest and head, as stout as diamond there), and
 * against the mod's own guns the plates and the shell stop most of what strikes them ({@link Ballistic}).
 */
public final class BodyArmor {
	public static final RegistryEntry<ArmorMaterial> MATERIAL = Registry.registerReference(Registries.ARMOR_MATERIAL, GolfGti.id("tactical"),
			new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
				map.put(ArmorItem.Type.BOOTS, 2);
				map.put(ArmorItem.Type.LEGGINGS, 5);
				map.put(ArmorItem.Type.CHESTPLATE, 8);
				map.put(ArmorItem.Type.HELMET, 3);
				map.put(ArmorItem.Type.BODY, 8);
			}), 9, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, () -> Ingredient.ofItems(Items.IRON_INGOT),
					List.of(new ArmorMaterial.Layer(GolfGti.id("tactical"))), 2f, 0.05f));

	public static final Item PLATE_CARRIER = Registry.register(Registries.ITEM, GolfGti.id("plate_carrier"),
			new ArmorItem(MATERIAL, ArmorItem.Type.CHESTPLATE, new Item.Settings().maxDamage(ArmorItem.Type.CHESTPLATE.getMaxDamage(30))));
	public static final Item BALLISTIC_HELMET = Registry.register(Registries.ITEM, GolfGti.id("ballistic_helmet"),
			new ArmorItem(MATERIAL, ArmorItem.Type.HELMET, new Item.Settings().maxDamage(ArmorItem.Type.HELMET.getMaxDamage(30))));

	private BodyArmor() {
	}

	/** Touches the class, so that the items are registered with the rest. */
	public static void init() {
	}

	public static boolean vest(LivingEntity body) {
		return body.getEquippedStack(EquipmentSlot.CHEST).isOf(PLATE_CARRIER);
	}

	public static boolean helmet(LivingEntity body) {
		return body.getEquippedStack(EquipmentSlot.HEAD).isOf(BALLISTIC_HELMET);
	}

	/**
	 * A shot's harm in a zone after the armour worn there, which is worn down by what it stopped.
	 */
	public static float stop(LivingEntity body, Melee.Zone zone, Shotgun.Shell shell, float harm) {
		float through = Ballistic.through(zone, shell, vest(body), helmet(body));
		if (through >= 1f) {
			return harm;
		}
		EquipmentSlot slot = zone == Melee.Zone.HEAD ? EquipmentSlot.HEAD : EquipmentSlot.CHEST;
		ItemStack worn = body.getEquippedStack(slot);
		worn.damage(Ballistic.wear(harm * (1f - through)), body, slot);
		return harm * through;
	}
}
