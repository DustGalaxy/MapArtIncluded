package com.midnull.mapartingame.convert;

/**
 * Perceptual CIE L*a*b* color (D65 illuminant) converted from sRGB.
 */
public record LabColor(double l, double a, double b) {
	private static final double REF_X = 0.95047;
	private static final double REF_Y = 1.00000;
	private static final double REF_Z = 1.08883;
	private static final double EPSILON = 216.0 / 24389.0;
	private static final double KAPPA = 24389.0 / 27.0;

	public static LabColor fromArgb(int argb) {
		int r = (argb >>> 16) & 0xFF;
		int g = (argb >>> 8) & 0xFF;
		int b = argb & 0xFF;
		return fromRgb(r, g, b);
	}

	public static LabColor fromRgb(int r, int g, int b) {
		double sr = srgbToLinear(clampChannel(r) / 255.0);
		double sg = srgbToLinear(clampChannel(g) / 255.0);
		double sb = srgbToLinear(clampChannel(b) / 255.0);

		double x = (sr * 0.4124564 + sg * 0.3575761 + sb * 0.1804375) / REF_X;
		double y = (sr * 0.2126729 + sg * 0.7151522 + sb * 0.0721750) / REF_Y;
		double z = (sr * 0.0193339 + sg * 0.1191920 + sb * 0.9503041) / REF_Z;

		double fx = xyzToLab(x);
		double fy = xyzToLab(y);
		double fz = xyzToLab(z);

		double l = 116.0 * fy - 16.0;
		double a = 500.0 * (fx - fy);
		double labB = 200.0 * (fy - fz);
		return new LabColor(l, a, labB);
	}

	public double distanceSquared(LabColor other) {
		double dl = this.l - other.l;
		double da = this.a - other.a;
		double db = this.b - other.b;
		return dl * dl + da * da + db * db;
	}

	private static int clampChannel(int value) {
		return Math.max(0, Math.min(255, value));
	}

	private static double srgbToLinear(double channel) {
		return channel <= 0.04045
			? channel / 12.92
			: Math.pow((channel + 0.055) / 1.055, 2.4);
	}

	private static double xyzToLab(double t) {
		return t > EPSILON
			? Math.cbrt(t)
			: (KAPPA * t + 16.0) / 116.0;
	}
}
