package dev.golfgti.village;

import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.world.World;

/** Whoever keeps the gun shop: a shopkeeper as the garage's mechanic is, with guns, ammunition and armour for his stock. */
public class GunsmithEntity extends MechanicEntity {
	public GunsmithEntity(EntityType<? extends GunsmithEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void fillRecipes() {
		TradeOfferList offers = getOffers();
		for (GunShop.Offer offer : GunShop.stock()) {
			offers.add(new TradeOffer(new TradedItem(Items.EMERALD, offer.emeralds()), new ItemStack(offer.item(), offer.count()), STOCK, 0, 0f));
		}
	}
}
