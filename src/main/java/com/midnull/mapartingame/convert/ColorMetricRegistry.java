package com.midnull.mapartingame.convert;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of perceptual color distance metrics keyed by canonical ID and {@link ColorMetric}.
 */
public final class ColorMetricRegistry {
	private static final Map<String, ColorDistanceMetric> BY_ID = new LinkedHashMap<>();

	static {
		register(ColorMetric.CIE76.getId(), LabColor::distanceSquared);
		register(ColorMetric.CIEDE2000.getId(), LabColor::ciede2000Squared);
	}

	private ColorMetricRegistry() {
	}

	public static synchronized void register(String id, ColorDistanceMetric metric) {
		String normalized = normalizeId(id);
		Objects.requireNonNull(metric, "metric");
		BY_ID.put(normalized, metric);
	}

	public static synchronized ColorDistanceMetric get(ColorMetric metric) {
		Objects.requireNonNull(metric, "metric");
		ColorDistanceMetric resolved = BY_ID.get(metric.getId());
		if (resolved == null) {
			throw new IllegalStateException("Unregistered color metric: " + metric.getId());
		}
		return resolved;
	}

	public static synchronized Optional<ColorDistanceMetric> find(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(BY_ID.get(normalizeId(id)));
	}

	public static synchronized Map<String, ColorDistanceMetric> registeredMetrics() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(BY_ID));
	}

	private static String normalizeId(String id) {
		if (id == null || id.isBlank()) {
			throw new IllegalArgumentException("Metric id must not be blank");
		}
		return id.trim().toLowerCase(Locale.ROOT);
	}
}
