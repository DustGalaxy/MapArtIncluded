package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of schematic and image exporters keyed by format ID.
 */
public final class MapArtExportRegistry {
	private static final Map<String, MapArtExporter> BY_ID = new LinkedHashMap<>();

	static {
		register(new MapArtExporter() {
			@Override
			public String id() {
				return "litematic";
			}

			@Override
			public String extension() {
				return ".litematic";
			}

			@Override
			public Path export(ExportRequest request, Path outputFile) throws IOException {
				MapArtVoxelGrid grid = request.resolvedGrid();
				String desc = litematicDescription(request.conversion());
				return LitematicExporter.exportGrid(
					grid,
					outputFile,
					request.schematicName(),
					request.author(),
					desc,
					request.sourceName()
				);
			}

			@Override
			public void exportToStream(ExportRequest request, OutputStream output) throws IOException {
				MapArtVoxelGrid grid = request.resolvedGrid();
				LitematicExporter.exportGridToStream(
					grid,
					output,
					request.schematicName(),
					request.author(),
					litematicDescription(request.conversion()),
					request.sourceName()
				);
			}
		});

		register(new MapArtExporter() {
			@Override
			public String id() {
				return "nbt";
			}

			@Override
			public String extension() {
				return ".nbt";
			}

			@Override
			public Path export(ExportRequest request, Path outputFile) throws IOException {
				return VanillaStructureExporter.exportGrid(request.resolvedGrid(), outputFile);
			}

			@Override
			public void exportToStream(ExportRequest request, OutputStream output) throws IOException {
				VanillaStructureExporter.exportGridToStream(request.resolvedGrid(), output);
			}
		});

		register(new MapArtExporter() {
			@Override
			public String id() {
				return "png";
			}

			@Override
			public String extension() {
				return ".png";
			}

			@Override
			public Path export(ExportRequest request, Path outputFile) throws IOException {
				MapArtConversionResult effective = request.voxelGrid() != null
					? request.voxelGrid().effectiveConversion()
					: MapArtVoxelGrid.computeEffectiveConversion(request.conversion(), request.voxelOptions());
				return PngMapExporter.export(effective, outputFile);
			}

			@Override
			public void exportToStream(ExportRequest request, OutputStream output) throws IOException {
				MapArtConversionResult effective = request.voxelGrid() != null
					? request.voxelGrid().effectiveConversion()
					: MapArtVoxelGrid.computeEffectiveConversion(request.conversion(), request.voxelOptions());
				PngMapExporter.exportToStream(effective, output);
			}
		});
	}

	private static String litematicDescription(MapArtConversionResult conversion) {
		return String.format(
			"MapArt %dx%d maps (%s)",
			conversion.mapsWide(),
			conversion.mapsHigh(),
			conversion.staircaseMode() ? "Staircase 3D" : "Flat 2D"
		);
	}

	private MapArtExportRegistry() {
	}

	public static synchronized void register(MapArtExporter exporter) {
		Objects.requireNonNull(exporter, "exporter");
		String id = normalizeId(exporter.id());
		BY_ID.put(id, exporter);
	}

	public static synchronized MapArtExporter get(String id) {
		return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown export format: " + id));
	}

	public static synchronized Optional<MapArtExporter> find(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(BY_ID.get(normalizeId(id)));
	}

	public static synchronized Map<String, MapArtExporter> registeredExporters() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(BY_ID));
	}

	private static String normalizeId(String id) {
		if (id == null || id.isBlank()) {
			throw new IllegalArgumentException("Exporter id must not be blank");
		}
		return id.trim().toLowerCase(Locale.ROOT);
	}
}
