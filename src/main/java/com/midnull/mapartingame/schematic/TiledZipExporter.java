package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.ImageResizer;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.schematic.MapArtExporter.ExportRequest;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid.GridSlice;
import java.io.BufferedOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * Splits a multi-map conversion into 1x1 (128x128) tiles with 3-coordinate filenames
 * and packages them with a {@code materials.txt} summary into a {@code .zip} archive.
 */
public final class TiledZipExporter {
	public record TileEntryInfo(
		int row,
		int col,
		int originX,
		int originY,
		int originZ,
		int sizeX,
		int sizeY,
		int sizeZ,
		int blockCount,
		String fileName
	) {
	}

	public record TiledExportSummary(
		Path zipFile,
		int tileCount,
		int totalBlocks,
		List<TileEntryInfo> tiles
	) {
	}

	private TiledZipExporter() {
	}

	public static TiledExportSummary export(
		MapArtConversionResult conversion,
		MapArtVoxelGrid cachedFullGrid,
		VoxelBuildOptions voxelOptions,
		String formatId,
		TileHeightMode heightMode,
		Path outputZip,
		String stem,
		String author,
		String sourceName
	) throws IOException {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(voxelOptions, "voxelOptions");
		Objects.requireNonNull(heightMode, "heightMode");
		Objects.requireNonNull(outputZip, "outputZip");

		MapArtExporter exporter = MapArtExportRegistry.get(formatId);
		String safeStem = LitematicExporter.sanitizeFileName(stem);
		if (safeStem.isEmpty()) {
			safeStem = "mapart";
		}

		boolean isPng = "png".equals(exporter.id());
		int zOffset = voxelOptions.includeNoobLine() ? 1 : 0;
		boolean cacheValid = cachedFullGrid != null
			&& cachedFullGrid.sizeX() == conversion.width()
			&& cachedFullGrid.sizeZ() == conversion.height() + zOffset;
		MapArtVoxelGrid usableCache = cacheValid ? cachedFullGrid : null;

		MapArtVoxelGrid fullGrid = (!isPng && heightMode == TileHeightMode.CONNECTED_HEIGHT)
			? (usableCache != null ? usableCache : MapArtVoxelGrid.build(conversion, voxelOptions))
			: null;
		MapArtConversionResult pngEffectiveSource = isPng
			? (usableCache != null
				? usableCache.effectiveConversion()
				: MapArtVoxelGrid.computeEffectiveConversion(conversion, voxelOptions))
			: null;

		Path parent = outputZip.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}

		List<TileEntryInfo> tileInfos = new ArrayList<>(conversion.mapsWide() * conversion.mapsHigh());
		Map<Block, Integer> grandTotals = new LinkedHashMap<>();
		String displaySource = (sourceName != null && !sourceName.isBlank()) ? sourceName : safeStem;
		StringBuilder materialsReport = new StringBuilder();
		materialsReport.append("MapArt 1x1 Tiled Export\n");
		materialsReport.append("Source: ").append(displaySource).append('\n');
		materialsReport.append("Grid: ").append(conversion.mapsWide()).append('x').append(conversion.mapsHigh())
			.append(" maps (").append(conversion.width()).append('x').append(conversion.height()).append(" px)\n");
		materialsReport.append("Format: ").append(exporter.extension()).append('\n');
		if (!isPng) {
			materialsReport.append("Height Mode: ").append(heightMode == TileHeightMode.CONNECTED_HEIGHT
				? "Connected Height (Sync Y)"
				: "Independent (Base y=0)").append('\n');
		}
		materialsReport.append('\n');

		int totalPlacedBlocks = 0;

		try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(outputZip)), StandardCharsets.UTF_8)) {
			OutputStream entryStream = nonClosing(zip);
			for (int row = 0; row < conversion.mapsHigh(); row++) {
				for (int col = 0; col < conversion.mapsWide(); col++) {
					int originX = col * ImageResizer.MAP_SIZE;
					int originY;
					int originZ;
					int sizeX;
					int sizeY;
					int sizeZ;
					int tileBlockCount;
					Map<Block, Integer> tileMaterials;
					MapArtConversionResult tileConversion;
					MapArtVoxelGrid tileGrid;

					if (isPng) {
						tileConversion = pngEffectiveSource.sliceTile(col, row);
						tileGrid = null;
						originY = 0;
						originZ = row * ImageResizer.MAP_SIZE;
						sizeX = ImageResizer.MAP_SIZE;
						sizeY = 1;
						sizeZ = ImageResizer.MAP_SIZE;
						tileMaterials = tileConversion.blockCounts();
						tileBlockCount = tileMaterials.values().stream().mapToInt(Integer::intValue).sum();
					} else if (heightMode == TileHeightMode.CONNECTED_HEIGHT) {
						int zStart = (row == 0) ? 0 : (zOffset + row * ImageResizer.MAP_SIZE);
						int zLength = (row == 0) ? (ImageResizer.MAP_SIZE + zOffset) : ImageResizer.MAP_SIZE;
						tileConversion = fullGrid.effectiveConversion().sliceTile(col, row);
						GridSlice slice = fullGrid.sliceRegion(originX, zStart, ImageResizer.MAP_SIZE, zLength, tileConversion);
						tileGrid = slice.grid();
						originY = slice.originY();
						originZ = zStart;
						sizeX = tileGrid.sizeX();
						sizeY = tileGrid.sizeY();
						sizeZ = tileGrid.sizeZ();
						tileMaterials = tileGrid.materialCounts();
						tileBlockCount = tileGrid.nonAirCount();
					} else {
						tileConversion = conversion.sliceTile(col, row);
						tileGrid = MapArtVoxelGrid.build(tileConversion, voxelOptions);
						originY = 0;
						originZ = row * ImageResizer.MAP_SIZE;
						sizeX = tileGrid.sizeX();
						sizeY = tileGrid.sizeY();
						sizeZ = tileGrid.sizeZ();
						tileMaterials = tileGrid.materialCounts();
						tileBlockCount = tileGrid.nonAirCount();
					}

					String tileStem = safeStem
						+ "_row" + (row + 1)
						+ "_col" + (col + 1)
						+ "_x" + originX
						+ "_y" + originY
						+ "_z" + originZ;
					String entryName = tileStem + exporter.extension();

					zip.putNextEntry(new ZipEntry(entryName));
					exporter.exportToStream(
						new ExportRequest(tileConversion, tileGrid, voxelOptions, tileStem, author, sourceName),
						entryStream
					);
					zip.closeEntry();

					totalPlacedBlocks += tileBlockCount;
					tileMaterials.forEach((block, count) -> grandTotals.merge(block, count, Integer::sum));

					tileInfos.add(new TileEntryInfo(
						row + 1,
						col + 1,
						originX,
						originY,
						originZ,
						sizeX,
						sizeY,
						sizeZ,
						tileBlockCount,
						entryName
					));

					materialsReport.append(String.format(
						Locale.ROOT,
						"[row %d, col %d] %s | origin=(%d, %d, %d) | size=%dx%dx%d | blocks=%d%n",
						row + 1,
						col + 1,
						entryName,
						originX,
						originY,
						originZ,
						sizeX,
						sizeY,
						sizeZ,
						tileBlockCount
					));
					for (Map.Entry<Block, Integer> mat : tileMaterials.entrySet()) {
						materialsReport.append("  - ")
							.append(mat.getKey().getName().getString())
							.append(": ")
							.append(mat.getValue())
							.append(" (")
							.append(formatStackSummary(mat.getValue()))
							.append(")\n");
					}
				}
			}

			materialsReport.append("\n=== Total Materials (").append(totalPlacedBlocks).append(" blocks) ===\n");
			grandTotals.entrySet().stream()
				.sorted(
					Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder())
						.thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString())
				)
				.forEach(entry -> materialsReport.append("- ")
					.append(entry.getKey().getName().getString())
					.append(": ")
					.append(entry.getValue())
					.append(" (")
					.append(formatStackSummary(entry.getValue()))
					.append(")\n"));

			zip.putNextEntry(new ZipEntry("materials.txt"));
			zip.write(materialsReport.toString().getBytes(StandardCharsets.UTF_8));
			zip.closeEntry();
		}

		return new TiledExportSummary(outputZip, tileInfos.size(), totalPlacedBlocks, List.copyOf(tileInfos));
	}

	public static String formatStackSummary(int count) {
		if (count <= 0) {
			return "0";
		}
		int shulkers = count / (27 * 64);
		int remAfterSb = count % (27 * 64);
		int stacks = remAfterSb / 64;
		int items = remAfterSb % 64;
		if (shulkers > 0) {
			return shulkers + "sb " + stacks + "st " + items;
		}
		if (stacks > 0) {
			return stacks + "st+" + items;
		}
		return Integer.toString(items);
	}

	private static OutputStream nonClosing(OutputStream delegate) {
		return new FilterOutputStream(delegate) {
			@Override
			public void write(byte[] b, int off, int len) throws IOException {
				this.out.write(b, off, len);
			}

			@Override
			public void close() throws IOException {
				this.out.flush();
			}
		};
	}
}
