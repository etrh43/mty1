package dev.golfgti.client;

import dev.golfgti.net.ScenePositionPayload;
import dev.golfgti.village.CarScene;
import dev.golfgti.village.HoleActs;
import dev.golfgti.village.Foreplay;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.Toybox;
import dev.golfgti.village.Rough;
import dev.golfgti.village.Taste;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * In a scene: how the two are to go on with it. The acts are in two columns, named for who the player is with, and the
 * panel is set to one side, so that the two are seen past it.
 */
public class PositionScreen extends Screen {
	private static final int HEADER = 34, FOOTER = 10, PAD = 8;

	private int left;
	private int top;
	private int wide;
	private int tall;

	public PositionScreen() {
		super(Text.translatable("golfgti.position.title"));
	}

	/** The width of the panel: two columns of buttons, as wide as the screen lets them be. */
	private int panelWidth() {
		return 2 * this.wide + 3 * PAD;
	}

	@Override
	protected void init() {
		if (this.client != null && this.client.player != null && HoleActs.his(Intimacy.pose(this.client.player))) {
			initHole();
			return;
		}
		int grid = (Intimacy.POSITIONS + 1) / 2;
		// Where a car is near there is one more, across the width of the panel
		boolean car = this.client != null && this.client.world != null && this.client.player != null && CarScene.near(this.client.world, this.client.player);
		int rows = grid + (car ? 1 : 0) + 5;
		this.wide = MathHelper.clamp((this.width - 16 - 3 * PAD) / 2, 80, 172);
		// Each row as tall as the screen has room for, down to a button that can still be read
		int step = MathHelper.clamp((this.height - 8 - HEADER - FOOTER) / (rows + 1), 14, 22);
		this.tall = HEADER + (rows + 1) * step + FOOTER;
		this.left = Math.max(4, this.width - panelWidth() - 16);
		this.top = Math.max(4, (this.height - this.tall) / 2);
		boolean woman = this.client != null && this.client.player != null && Intimacy.partnerIsWoman(this.client.player);
		for (int i = 0; i < Intimacy.POSITIONS; i++) {
			int position = i;
			int x = this.left + PAD + (i % 2) * (this.wide + PAD);
			int y = this.top + HEADER + (i / 2) * step;
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position." + i + (woman ? ".woman" : ".man")), pressed -> {
				ClientPlayNetworking.send(new ScenePositionPayload(position));
				close();
			}, x, y, this.wide, step - 2));
		}
		if (car) {
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position." + Intimacy.CAR_POSITION + (woman ? ".woman" : ".man")), pressed -> {
				ClientPlayNetworking.send(new ScenePositionPayload(Intimacy.CAR_POSITION));
				close();
			}, this.left + PAD, this.top + HEADER + grid * step, panelWidth() - 2 * PAD, step - 2));
		}
		addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position." + Intimacy.TIE_POSITION + (woman ? ".woman" : ".man")), pressed -> {
			ClientPlayNetworking.send(new ScenePositionPayload(Intimacy.TIE_POSITION));
			close();
		}, this.left + PAD, this.top + HEADER + (grid + (car ? 1 : 0)) * step, panelWidth() - 2 * PAD, step - 2));
		// Rough acts, one row of three: the server asks the villager's taste, bond and trust, and declines with a line
		int rough = (panelWidth() - 2 * PAD - 2 * PAD) / Taste.ROUGH_ACTS;
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			int position = Rough.FIRST_POSITION + kind;
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position.rough." + kind), pressed -> {
				ClientPlayNetworking.send(new ScenePositionPayload(position));
				close();
			}, this.left + PAD + kind * (rough + PAD), this.top + HEADER + (grid + (car ? 1 : 0) + 1) * step, rough, step - 2));
		}
		// What comes first, then the toys, each a row of three, and who leads across the width
		int third = (panelWidth() - 2 * PAD - 2 * PAD) / 3;
		int base = grid + (car ? 1 : 0) + 2;
		String[] extras = {"fore.0", "fore.1", "fore.2", "toy.on", "toy.along", "toy.plug"};
		int[] asked = {Foreplay.KISS, Foreplay.CARESS, Foreplay.MASSAGE, Toybox.TOY_ON, Toybox.TOY_ALONG, Toybox.PLUG};
		for (int i = 0; i < extras.length; i++) {
			int position = asked[i];
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position." + extras[i]), pressed -> {
				ClientPlayNetworking.send(new ScenePositionPayload(position));
				close();
			}, this.left + PAD + (i % 3) * (third + PAD), this.top + HEADER + (base + i / 3) * step, third, step - 2));
		}
		addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position.lead"), pressed -> {
			ClientPlayNetworking.send(new ScenePositionPayload(Toybox.REVERSE));
			close();
		}, this.left + PAD, this.top + HEADER + (base + 2) * step, panelWidth() - 2 * PAD, step - 2));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.position.keep"), pressed -> close(),
				this.left + PAD, this.top + HEADER + rows * step + 2, panelWidth() - 2 * PAD, step - 2));
	}

	/** At the window of a stall panel only what can be done through it is offered, one to a row. */
	private void initHole() {
		int rows = HoleActs.ACTS;
		this.wide = MathHelper.clamp((this.width - 16 - 3 * PAD) / 2, 80, 172);
		int step = MathHelper.clamp((this.height - 8 - HEADER - FOOTER) / (rows + 2), 14, 22);
		this.tall = HEADER + (rows + 1) * step + FOOTER;
		this.left = Math.max(4, this.width - panelWidth() - 16);
		this.top = Math.max(4, (this.height - this.tall) / 2);
		for (int act = 0; act < rows; act++) {
			int position = HoleActs.FIRST_POSITION + act;
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.position.glory." + act), pressed -> {
				ClientPlayNetworking.send(new ScenePositionPayload(position));
				close();
			}, this.left + PAD, this.top + HEADER + act * step, panelWidth() - 2 * PAD, step - 2));
		}
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.position.keep"), pressed -> close(),
				this.left + PAD, this.top + HEADER + rows * step + 2, panelWidth() - 2 * PAD, step - 2));
	}

	@Override
	public void tick() {
		if (this.client == null || this.client.player == null || !Intimacy.choosing(this.client.player)) {
			close();
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// The world is left clear behind it
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, panelWidth(), this.tall);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, panelWidth() - 12, 20);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.left + panelWidth() / 2, this.top + 11, 0xFFFFFF);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
