package com.packmix;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Колесо избранных мечей: держи клавишу, наведи мышь, отпусти. */
public class WheelScreen extends Screen {
	private final KeyMapping key;
	private final State state = new State();
	private final List<String> packs = new ArrayList<>();
	private final List<Icon> icons = new ArrayList<>();
	private int selected = -1;

	WheelScreen(KeyMapping key) {
		super(Component.literal("Колесо мечей"));
		this.key = key;
		for (String pack : state.favorites(PackMixer.Category.SWORD)) {
			var preview = PackMixer.preview(State.packsDir(), pack, PackMixer.Category.SWORD);
			Icon icon = preview == null ? null : Icon.read(preview.png(), 32);
			if (icon != null && packs.size() < 8) {
				packs.add(pack);
				icons.add(icon);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int cx = width / 2;
		int cy = height / 2;
		if (packs.isEmpty()) {
			String hint = "Добавь мечи в избранное: клавиша \\, потом ПКМ по мечу";
			g.text(font, hint, cx - font.width(hint) / 2, cy, 0xFFFFFFFF, true);
			return;
		}
		selected = -1;
		double dx = mouseX - cx;
		double dy = mouseY - cy;
		if (dx * dx + dy * dy > 400) {
			double turn = (Math.atan2(dx, -dy) / (Math.PI * 2) + 1) % 1;
			selected = (int) Math.round(turn * packs.size()) % packs.size();
		}
		for (int i = 0; i < packs.size(); i++) {
			double angle = Math.PI * 2 * i / packs.size();
			int x = cx + (int) (Math.sin(angle) * 70) - 18;
			int y = cy - (int) (Math.cos(angle) * 70) - 18;
			Ui.round(g, x, y, 36, 36, 12, i == selected ? state.accent() : 0xB40E1018);
			icons.get(i).draw(g, x + 2, y + 2, 32);
		}
		if (selected >= 0) {
			String name = packs.get(selected);
			g.text(font, name, cx - font.width(name) / 2, cy - 4, 0xFFFFFFFF, true);
		}
	}

	private void choose() {
		minecraft.gui.setScreen(null);
		if (selected >= 0 && !packs.get(selected).equals(state.chosen(PackMixer.Category.SWORD))) {
			state.data.put(PackMixer.Category.SWORD.name(), packs.get(selected));
			state.apply();
		}
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (key.matches(event)) {
			choose();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (key.matchesMouse(event)) {
			choose();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		choose();
		return true;
	}
}
