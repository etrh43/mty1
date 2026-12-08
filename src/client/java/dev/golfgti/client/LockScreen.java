package dev.golfgti.client;

import dev.golfgti.crime.Bank;
import dev.golfgti.crime.Lockwork;
import dev.golfgti.net.LockStatePayload;
import dev.golfgti.net.LockTryPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * The lock of a safe seen from the side: six pins in their chambers under the shear line. Press a pin to push it up; the one
 * that binds stays, any other lets them all drop. The server keeps the lock; this only shows what it says.
 */
public class LockScreen extends Screen {
	private static final int WIDTH = 236;
	private static final int HEIGHT = 150;
	private static final int PIN = 26;
	private static final int GAP = 6;
	private static final String[] SAID = {"set", "wrong", "snapped", "opened", "no_picks"};

	private final BlockPos pos;
	private int mask;
	private int left;
	private int top;
	/** The last answer and how long ago it came, for the line under the lock and the flash of a wrong pin. */
	private int said = -1;
	private int since;
	private int cool;
	private int pressed = -1;

	public LockScreen(BlockPos pos, int mask) {
		super(Text.translatable("golfgti.lock.title"));
		this.pos = pos;
		this.mask = mask;
	}

	/** The server's answer to the last pin. */
	public void answer(LockStatePayload payload) {
		this.mask = payload.mask();
		this.said = payload.code();
		this.since = 0;
		if (payload.code() == Bank.OPENED || payload.code() == Bank.NO_PICKS) {
			this.cool = 30;
		}
	}

	@Override
	protected void init() {
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - HEIGHT) / 2;
	}

	@Override
	public void tick() {
		this.since++;
		if (this.cool > 0 && --this.cool == 0 && (this.said == Bank.OPENED || this.said == Bank.NO_PICKS)) {
			close();
			return;
		}
		if (this.client != null && this.client.player != null && this.client.player.squaredDistanceTo(this.pos.toCenterPos()) > 36) {
			close();
		}
	}

	private int pinLeft(int pin) {
		return this.left + (WIDTH - Lockwork.PINS * PIN - (Lockwork.PINS - 1) * GAP) / 2 + pin * (PIN + GAP);
	}

	private int pinAt(double x, double y) {
		if (y < this.top + 40 || y > this.top + 112) {
			return -1;
		}
		for (int pin = 0; pin < Lockwork.PINS; pin++) {
			if (x >= pinLeft(pin) && x < pinLeft(pin) + PIN) {
				return pin;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int pin = pinAt(mouseX, mouseY);
		if (button == 0 && pin >= 0 && this.cool == 0 && (this.mask & 1 << pin) == 0) {
			ClientPlayNetworking.send(new LockTryPayload(this.pos, pin));
			this.pressed = pin;
			this.cool = 4;
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, WIDTH, HEIGHT);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, WIDTH - 12, 20);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.left + WIDTH / 2, this.top + 11, 0xFFE8D9A8);
		int shear = this.top + 66;
		boolean wrong = (this.said == Bank.WRONG || this.said == Bank.SNAPPED || this.said == Bank.NO_PICKS) && this.since < 8;
		// the body of the lock in brass, the plug below the shear line a shade darker
		int x0 = pinLeft(0) - 8;
		int x1 = pinLeft(Lockwork.PINS - 1) + PIN + 8;
		context.fill(x0, this.top + 36, x1, shear, 0xFF8A6A2C);
		context.fill(x0, shear, x1, this.top + 116, 0xFF6E5422);
		context.fill(x0, this.top + 36, x1, this.top + 38, 0xFFC9A455);
		context.fill(x0, this.top + 114, x1, this.top + 116, 0xFF3F3012);
		int hover = pinAt(mouseX, mouseY);
		for (int pin = 0; pin < Lockwork.PINS; pin++) {
			int x = pinLeft(pin);
			boolean set = (this.mask & 1 << pin) != 0;
			context.fill(x + 3, this.top + 42, x + PIN - 3, this.top + 110, 0xFF1B1610);
			// the spring and the driver above, the key pin below; a set pin's joint is on the shear line
			int lift = set ? 0 : this.pressed == pin && this.since < 3 ? 6 : 14;
			int joint = shear + lift;
			for (int y = this.top + 44; y < joint - 14; y += 3) {
				context.fill(x + 7, y, x + PIN - 7, y + 1, 0xFF8E9299);
			}
			context.fill(x + 5, joint - 14, x + PIN - 5, joint - 1, wrong && !set ? 0xFFB5483C : 0xFFA9AEB6);
			context.fill(x + 5, joint - 14, x + PIN - 5, joint - 12, 0xFFD9DCE2);
			int body = set ? 0xFFE2B84E : wrong ? 0xFFC2584A : hover == pin ? 0xFFD8CFA0 : 0xFFB89A52;
			context.fill(x + 5, joint, x + PIN - 5, joint + 30, body);
			context.fill(x + 5, joint, x + 7, joint + 30, 0x40FFFFFF);
			context.fill(x + PIN - 7, joint, x + PIN - 5, joint + 30, 0x40000000);
			context.fill(x + 8, joint + 30, x + PIN - 8, joint + 33, body);
			if (set) {
				context.fill(x + 3, this.top + 112, x + PIN - 3, this.top + 114, 0xFF62D98A);
			}
		}
		context.fill(x0, shear - 1, x1, shear, 0xFF2A2010);
		int set = Integer.bitCount(this.mask);
		context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.lock.pins", set, Lockwork.PINS), this.left + WIDTH / 2, this.top + 26, 0xFFB8B2A0);
		Text line = this.said >= 0 && this.said < SAID.length && this.since < 60 ? Text.translatable("golfgti.lock." + SAID[this.said])
				: Text.translatable("golfgti.lock.hint");
		context.drawCenteredTextWithShadow(this.textRenderer, line, this.left + WIDTH / 2, this.top + 124, wrong ? 0xFFE0786A : 0xFFD8D2C0);
		context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.lock.leave"), this.left + WIDTH / 2, this.top + 136, 0xFF8C8778);
	}
}
