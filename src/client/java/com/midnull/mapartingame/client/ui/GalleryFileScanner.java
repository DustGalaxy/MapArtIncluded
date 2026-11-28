package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.convert.ImageResizer;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;

/**
 * Scans map_art_included/input and schematics/ directories and manages cached 48x48 DynamicTexture thumbnails.
 */
public final class GalleryFileScanner {
	private static final int THUMB_SIZE = 48;
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
		.withZone(ZoneId.systemDefault());

	public record InputImageEntry(
		Path path,
		String fileName,
		int sourceWidth,
		int sourceHeight,
		Identifier thumbnailId
	) {
	}

	public record SchematicFileEntry(
		Path path,
		String fileName,
		String displayName,
		int sizeX,
		int sizeY,
		int sizeZ,
		int mapsWide,
		int mapsHigh,
		String modifiedText
	) {
	}

	private final Map<Path, CachedThumb> thumbnailCache = new LinkedHashMap<>();
	private int thumbCounter = 0;

	public List<InputImageEntry> scanImages(Minecraft minecraft, Path inputDir) {
		List<InputImageEntry> results = new ArrayList<>();
		try {
			Files.createDirectories(inputDir);
			List<Path> files;
			try (Stream<Path> stream = Files.list(inputDir)) {
				files = stream
					.filter(Files::isRegularFile)
					.filter(GalleryFileScanner::isSupportedImageFile)
					.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
					.toList();
			}
			for (Path file : files) {
				try {
					FileTime mtime = Files.getLastModifiedTime(file);
					CachedThumb cached = this.thumbnailCache.get(file);
					if (cached == null || !cached.modified.equals(mtime)) {
						if (cached != null) {
							releaseThumb(minecraft, cached);
						}
						cached = loadThumbnail(minecraft, file, mtime);
						this.thumbnailCache.put(file, cached);
					}
					results.add(new InputImageEntry(
						file,
						file.getFileName().toString(),
						cached.sourceWidth,
						cached.sourceHeight,
						cached.textureId
					));
				} catch (IOException ex) {
					MapArtInGameMod.LOGGER.debug("Skipping unreadable gallery image {}", file, ex);
				}
			}
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to scan input directory {}", inputDir, ex);
		}
		return results;
	}

	public List<SchematicFileEntry> scanSchematics(Path schematicsDir) {
		List<SchematicFileEntry> results = new ArrayList<>();
		try {
			Files.createDirectories(schematicsDir);
			List<Path> files;
			try (Stream<Path> stream = Files.list(schematicsDir)) {
				files = stream
					.filter(Files::isRegularFile)
					.filter(GalleryFileScanner::isLitematicFile)
					.sorted(Comparator.comparing((Path p) -> {
						try {
							return Files.getLastModifiedTime(p).toMillis();
						} catch (IOException ignored) {
							return 0L;
						}
					}).reversed())
					.toList();
			}
			for (Path file : files) {
				try {
					results.add(readSchematicHeader(file));
				} catch (IOException ex) {
					MapArtInGameMod.LOGGER.debug("Skipping unreadable litematic {}", file, ex);
				}
			}
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to scan schematics directory {}", schematicsDir, ex);
		}
		return results;
	}

	public void releaseAll(Minecraft minecraft) {
		for (CachedThumb thumb : this.thumbnailCache.values()) {
			releaseThumb(minecraft, thumb);
		}
		this.thumbnailCache.clear();
	}

	public static boolean isSupportedImageFile(Path path) {
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		return name.endsWith(".png")
			|| name.endsWith(".jpg")
			|| name.endsWith(".jpeg")
			|| name.endsWith(".bmp")
			|| name.endsWith(".gif");
	}

	public static boolean isLitematicFile(Path path) {
		return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litematic");
	}

	private CachedThumb loadThumbnail(Minecraft minecraft, Path file, FileTime modified) throws IOException {
		PixelImage loaded = PixelImage.load(file);
		PixelImage scaled = ImageResizer.resize(loaded, THUMB_SIZE, THUMB_SIZE, ScaleMode.FIT_CONTAIN, 0xFF10141C);
		Identifier texId = MapArtInGameMod.id("textures/gui/thumb_" + (this.thumbCounter++) + ".png");
		DynamicTexture texture = new DynamicTexture(() -> "mapart_thumb_" + file.getFileName(), THUMB_SIZE, THUMB_SIZE, false);
		NativeImage pixels = texture.getPixels();
		if (pixels != null) {
			for (int y = 0; y < THUMB_SIZE; y++) {
				for (int x = 0; x < THUMB_SIZE; x++) {
					pixels.setPixel(x, y, scaled.getPixel(x, y));
				}
			}
			texture.upload();
		}
		minecraft.getTextureManager().register(texId, texture);
		return new CachedThumb(texId, texture, loaded.width(), loaded.height(), modified);
	}

	private static void releaseThumb(Minecraft minecraft, CachedThumb thumb) {
		if (minecraft != null) {
			minecraft.getTextureManager().release(thumb.textureId);
		}
		thumb.texture.close();
	}

	private static SchematicFileEntry readSchematicHeader(Path file) throws IOException {
		CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		CompoundTag meta = root.getCompound("Metadata").orElseGet(CompoundTag::new);
		String fileName = file.getFileName().toString();
		String name = meta.getStringOr("Name", fileName);
		CompoundTag enclosing = meta.getCompound("EnclosingSize").orElseGet(CompoundTag::new);
		int sx = Math.abs(enclosing.getIntOr("x", 0));
		int sy = Math.abs(enclosing.getIntOr("y", 0));
		int sz = Math.abs(enclosing.getIntOr("z", 0));
		if (sx == 0 || sz == 0) {
			CompoundTag regions = root.getCompound("Regions").orElseGet(CompoundTag::new);
			for (String key : regions.keySet()) {
				CompoundTag size = regions.getCompound(key).flatMap(r -> r.getCompound("Size")).orElse(null);
				if (size != null) {
					sx = Math.max(sx, Math.abs(size.getIntOr("x", 0)));
					sy = Math.max(sy, Math.abs(size.getIntOr("y", 0)));
					sz = Math.max(sz, Math.abs(size.getIntOr("z", 0)));
				}
			}
		}
		int zEffective = (sz > 1 && sz % 128 == 1) ? sz - 1 : sz;
		int mapsW = Math.max(1, Math.ceilDiv(Math.max(1, sx), 128));
		int mapsH = Math.max(1, Math.ceilDiv(Math.max(1, zEffective), 128));
		Instant mtime = Files.getLastModifiedTime(file).toInstant();
		return new SchematicFileEntry(file, fileName, name, sx, sy, sz, mapsW, mapsH, TIME_FORMAT.format(mtime));
	}

	private record CachedThumb(
		Identifier textureId,
		DynamicTexture texture,
		int sourceWidth,
		int sourceHeight,
		FileTime modified
	) {
	}
}
