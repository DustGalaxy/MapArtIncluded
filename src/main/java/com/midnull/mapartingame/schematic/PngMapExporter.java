package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PixelImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Exports quantized Minecraft map-art colors as a lossless 128N x 128M PNG image.
 */
public final class PngMapExporter {
	private PngMapExporter() {
	}

	public static Path export(MapArtConversionResult conversion, Path outputFile) throws IOException {
		Objects.requireNonNull(conversion, "conversion");
		return exportPixels(conversion.width(), conversion.height(), conversion.copyPreviewArgb(), outputFile);
	}

	public static Path export(PixelImage image, Path outputFile) throws IOException {
		Objects.requireNonNull(image, "image");
		return exportPixels(image.width(), image.height(), image.copyPixels(), outputFile);
	}

	public static void exportToStream(MapArtConversionResult conversion, OutputStream output) throws IOException {
		Objects.requireNonNull(conversion, "conversion");
		exportPixelsToStream(conversion.width(), conversion.height(), conversion.copyPreviewArgb(), output);
	}

	private static Path exportPixels(int width, int height, int[] argb, Path outputFile) throws IOException {
		Objects.requireNonNull(outputFile, "outputFile");
		Path parent = outputFile.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		try (OutputStream out = Files.newOutputStream(outputFile)) {
			exportPixelsToStream(width, height, argb, out);
		}
		return outputFile;
	}

	private static void exportPixelsToStream(int width, int height, int[] argb, OutputStream output) throws IOException {
		Objects.requireNonNull(output, "output");
		BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		buffered.setRGB(0, 0, width, height, argb, 0, width);
		if (!ImageIO.write(buffered, "png", output)) {
			throw new IOException("No PNG ImageIO writer available");
		}
	}
}
