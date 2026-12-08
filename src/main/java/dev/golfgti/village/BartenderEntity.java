package dev.golfgti.village;

import net.minecraft.entity.EntityType;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.world.World;

/**
 * Whoever keeps the bar of the Vanilla Unicorn: a shopkeeper as the garage's mechanic is, with drinks for his
 * stock. The one put in the VIP room is its host, with a list of his own.
 */
public class BartenderEntity extends MechanicEntity {
	private static final String VIP = "Vip";
	private boolean vip;

	public BartenderEntity(EntityType<? extends BartenderEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void fillRecipes() {
		TradeOfferList offers = getOffers();
		for (Village.Drink drink : this.vip ? Village.vipStock() : Village.barStock()) {
			offers.add(new TradeOffer(new TradedItem(Items.EMERALD, drink.emeralds()), drink.stack().copy(), STOCK, 0, 0f));
		}
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		if (!this.vip && this.age % 300 == 40) {
			PatronEntity.keep(this);
		}
	}

	@Override
	protected Text getDefaultName() {
		return this.vip ? Text.translatable("entity.golfgti.vip_host") : super.getDefaultName();
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putBoolean(VIP, this.vip);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.vip = nbt.getBoolean(VIP);
	}
}
