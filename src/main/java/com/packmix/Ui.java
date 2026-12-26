package com.packmix;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Ui {
	static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	static void button(GuiGraphicsExtractor g, Font font, String text, int x, int y, int w, int h, int color, int textColor) {
		g.fill(x, y, x + w, y + h, color);
		g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, textColor, false);
	}

	static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + 1, color);
		g.fill(x, y + h - 1, x + w, y + h, color);
		g.fill(x, y, x + 1, y + h, color);
		g.fill(x + w - 1, y, x + w, y + h, color);
	}
}
