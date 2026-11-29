package com.resquegrid.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Service orchestrating spatial memory operations.
 * Bypasses primary relational PostGIS database for continuous tracking updates by writing coordinates to Redis.
 */
@Service
public class RescueUnitTrackingService {

    private static final Logger logger = LoggerFactory.getLogger(RescueUnitTrackingService.class);
    private static final String GEO_KEY = "resquegrid:responders:locations";

    private final StringRedisTemplate redisTemplate;

    @Autowired
    public RescueUnitTrackingService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Updates/inserts the responder's live coordinate streams straight into Redis memory.
     * Uses Redis GEOADD under the hood.
     * Note: Redis Geo uses (longitude, latitude) ordering.
     */
    public void updateRescueUnitLocation(String responderId, double latitude, double longitude) {
        logger.debug("Writing live tracking stream to Redis for unit ID: {} [lat: {}, lon: {}]", responderId, latitude, longitude);
        
        Point point = new Point(longitude, latitude);
        redisTemplate.opsForGeo().add(GEO_KEY, point, responderId);
    }

    /**
     * Queries the Redis spatial cache for active units within a given radius using GEOSEARCH.
     * Serves as an instant, high-performance fallback buffer before querying PostGIS database.
     */
    public List<String> findRescueUnitsWithinRadius(double latitude, double longitude, double radiusKm) {
        logger.info("Searching Redis Geohash spatial cache for units within {} km of [lat: {}, lon: {}]", radiusKm, latitude, longitude);

        Point center = new Point(longitude, latitude);
        Distance radius = new Distance(radiusKm, RedisGeoCommands.DistanceUnit.KILOMETERS);
        Circle circle = new Circle(center, radius);

        List<String> responderIds = new ArrayList<>();
        try {
            // Perform Redis spatial GEOSEARCH
            GeoResults<RedisGeoCommands.GeoLocation<String>> results = redisTemplate.opsForGeo()
                    .search(GEO_KEY, circle);

            if (results != null) {
                for (GeoResult<RedisGeoCommands.GeoLocation<String>> result : results) {
                    responderIds.add(result.getContent().getName());
                }
            }
        } catch (Exception e) {
            logger.error("Failed to query Redis GEOSEARCH cache, falling back: {}", e.getMessage());
            // Fallback: Return empty list so the application proceeds to PostGIS search
        }

        return responderIds;
    }

    /**
     * Clears tracking data for a specific responder from Redis memory.
     */
    public void removeRescueUnit(String responderId) {
        logger.info("Removing tracking data from Redis for unit ID: {}", responderId);
        redisTemplate.opsForGeo().remove(GEO_KEY, responderId);
    }
}
