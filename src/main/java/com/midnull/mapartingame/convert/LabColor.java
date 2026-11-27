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
	private static final double POW_25_7 = 6103515625.0; // 25^7 for CIEDE2000 G & Rc factors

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

	public double distanceSquared(LabColor other, ColorMetric metric) {
		return switch (metric) {
			case CIE76 -> distanceSquared(other);
			case CIEDE2000 -> ciede2000Squared(other);
		};
	}

	/**
	 * Computes squared CIEDE2000 color difference (kL = kC = kH = 1).
	 */
	public double ciede2000Squared(LabColor other) {
		double c1 = Math.hypot(this.a, this.b);
		double c2 = Math.hypot(other.a, other.b);
		double cBar = 0.5 * (c1 + c2);
		double cBar7 = pow7(cBar);
		double g = 0.5 * (1.0 - Math.sqrt(cBar7 / (cBar7 + POW_25_7)));

		double a1Prime = (1.0 + g) * this.a;
		double a2Prime = (1.0 + g) * other.a;
		double c1Prime = Math.hypot(a1Prime, this.b);
		double c2Prime = Math.hypot(a2Prime, other.b);

		double h1Prime = hueAngleDegrees(this.b, a1Prime);
		double h2Prime = hueAngleDegrees(other.b, a2Prime);

		double dLPrime = other.l - this.l;
		double dCPrime = c2Prime - c1Prime;

		double cPrimeProduct = c1Prime * c2Prime;
		double dhPrime;
		if (cPrimeProduct == 0.0) {
			dhPrime = 0.0;
		} else {
			double diff = h2Prime - h1Prime;
			if (Math.abs(diff) <= 180.0) {
				dhPrime = diff;
			} else if (diff > 180.0) {
				dhPrime = diff - 360.0;
			} else {
				dhPrime = diff + 360.0;
			}
		}

		double dHPrime = 2.0 * Math.sqrt(cPrimeProduct) * Math.sin(Math.toRadians(0.5 * dhPrime));

		double lBarPrime = 0.5 * (this.l + other.l);
		double cBarPrime = 0.5 * (c1Prime + c2Prime);
		double hBarPrime;
		if (cPrimeProduct == 0.0) {
			hBarPrime = h1Prime + h2Prime;
		} else if (Math.abs(h1Prime - h2Prime) <= 180.0) {
			hBarPrime = 0.5 * (h1Prime + h2Prime);
		} else if (h1Prime + h2Prime < 360.0) {
			hBarPrime = 0.5 * (h1Prime + h2Prime + 360.0);
		} else {
			hBarPrime = 0.5 * (h1Prime + h2Prime - 360.0);
		}

		double t = 1.0
			- 0.17 * Math.cos(Math.toRadians(hBarPrime - 30.0))
			+ 0.24 * Math.cos(Math.toRadians(2.0 * hBarPrime))
			+ 0.32 * Math.cos(Math.toRadians(3.0 * hBarPrime + 6.0))
			- 0.20 * Math.cos(Math.toRadians(4.0 * hBarPrime - 63.0));

		double dTheta = 30.0 * Math.exp(-Math.pow((hBarPrime - 275.0) / 25.0, 2));
		double cBarPrime7 = pow7(cBarPrime);
		double rc = 2.0 * Math.sqrt(cBarPrime7 / (cBarPrime7 + POW_25_7));

		double lMinus50Sq = (lBarPrime - 50.0) * (lBarPrime - 50.0);
		double sl = 1.0 + (0.015 * lMinus50Sq) / Math.sqrt(20.0 + lMinus50Sq);
		double sc = 1.0 + 0.045 * cBarPrime;
		double sh = 1.0 + 0.015 * cBarPrime * t;
		double rt = -Math.sin(Math.toRadians(2.0 * dTheta)) * rc;

		double termL = dLPrime / sl;
		double termC = dCPrime / sc;
		double termH = dHPrime / sh;
		return Math.max(0.0, termL * termL + termC * termC + termH * termH + rt * termC * termH);
	}

	/**
	 * Computes perceptual CIEDE2000 color difference (Delta E 2000).
	 */
	public double ciede2000(LabColor other) {
		return Math.sqrt(ciede2000Squared(other));
	}

	private static double hueAngleDegrees(double b, double aPrime) {
		if (b == 0.0 && aPrime == 0.0) {
			return 0.0;
		}
		double deg = Math.toDegrees(Math.atan2(b, aPrime));
		return deg < 0.0 ? deg + 360.0 : deg;
	}

	private static double pow7(double v) {
		double v2 = v * v;
		return v2 * v2 * v2 * v;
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
