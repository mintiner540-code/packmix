package com.packmix;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Картинка, уменьшенная до квадрата и рисуемая обычными прямоугольниками. */
final class Icon {
	final int res;
	final int[] pixels;

	Icon(int res, int[] pixels) {
		this.res = res;
		this.pixels = pixels;
	}

	static Icon read(byte[] png, int maxRes) {
		try {
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
			if (image == null) return null;
			// у анимированных текстур берём первый кадр
			int side = Math.min(image.getWidth(), image.getHeight());
			int res = Math.min(side, maxRes);
			int[] px = new int[res * res];
			for (int y = 0; y < res; y++) {
				for (int x = 0; x < res; x++) {
					px[y * res + x] = image.getRGB(x * side / res, y * side / res);
				}
			}
			return new Icon(res, px);
		} catch (IOException e) {
			return null;
		}
	}

	void draw(GuiGraphicsExtractor g, int x, int y, int size) {
		for (int row = 0; row < res; row++) {
			int y0 = y + row * size / res;
			int y1 = y + (row + 1) * size / res;
			if (y1 == y0) continue;
			int start = 0;
			for (int col = 1; col <= res; col++) {
				int color = pixels[row * res + start];
				if (col < res && pixels[row * res + col] == color) continue;
				if ((color >>> 24) > 8) g.fill(x + start * size / res, y0, x + col * size / res, y1, color);
				start = col;
			}
		}
	}
}
