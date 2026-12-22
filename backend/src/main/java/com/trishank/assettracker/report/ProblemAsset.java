package com.trishank.assettracker.report;

/** An asset that needed many corrective repairs (a candidate for replacement). */
public record ProblemAsset(String assetTag, String assetName, long correctiveCount) {
}
