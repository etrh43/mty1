package dev.golfgti.combat;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** A 12-bore shell for the {@link ShotgunItem}, or a round for the {@link RevolverItem}: what it throws is in {@link Shotgun.Shell}. */
public class ShellItem extends Item {
	public final Shotgun.Shell shell;

	public ShellItem(Shotgun.Shell shell) {
		this(shell, 25);
	}

	public ShellItem(Shotgun.Shell shell, int stack) {
		super(new Item.Settings().maxCount(stack));
		this.shell = shell;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.GRAY));
	}
}
