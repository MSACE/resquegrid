package com.resquegrid.backend.config;

import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class exposing spatial utilities.
 */
@Configuration
public class SpatialConfig {

    /**
     * Exposes a GeometryFactory initialized with the WGS84 coordinate reference system (SRID 4326).
     * Used to construct JTS Point geometries.
     */
    @Bean
    public GeometryFactory geometryFactory() {
        return new GeometryFactory(new PrecisionModel(), 4326);
    }
}
