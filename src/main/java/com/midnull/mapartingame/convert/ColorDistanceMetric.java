package com.midnull.mapartingame.convert;

/**
 * Strategy contract for computing squared perceptual distance between two CIE L*a*b* colors.
 */
@FunctionalInterface
public interface ColorDistanceMetric {
	double distanceSquared(LabColor first, LabColor second);
}
