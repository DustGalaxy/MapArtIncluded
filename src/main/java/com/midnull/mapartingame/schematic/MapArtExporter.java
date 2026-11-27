package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Strategy contract for exporting a converted map-art or voxel grid to a file format.
 */
public interface MapArtExporter {
	record ExportRequest(
		MapArtConversionResult conversion,
		MapArtVoxelGrid voxelGrid,
		VoxelBuildOptions voxelOptions,
		String schematicName,
		String author,
		String sourceName
	) {
		public ExportRequest {
			Objects.requireNonNull(conversion, "conversion");
			voxelOptions = voxelOptions == null ? VoxelBuildOptions.defaults() : voxelOptions;
		}

		public MapArtVoxelGrid resolvedGrid() {
			return this.voxelGrid != null ? this.voxelGrid : MapArtVoxelGrid.build(this.conversion, this.voxelOptions);
		}
	}

	String id();

	String extension();

	Path export(ExportRequest request, Path outputFile) throws IOException;

	void exportToStream(ExportRequest request, OutputStream output) throws IOException;
}
