package com.trishank.assettracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Asset Maintenance Tracker: manage physical assets (HVAC units, generators,
 * elevators, IT equipment...) and the work orders that keep them running.
 *
 * @author Segu Gopi Trishank
 */
@SpringBootApplication
public class AssetTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssetTrackerApplication.class, args);
    }
}
