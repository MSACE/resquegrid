package com.resquegrid.backend.repository;

import com.resquegrid.backend.model.Responder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing Responder entities.
 * Includes K-NN nearest neighbor spatial search using PostGIS distance index operators.
 */
@Repository
public interface ResponderRepository extends JpaRepository<Responder, Long> {

    /**
     * Finds the closest available responders to a specific latitude and longitude point.
     * Uses the PostGIS '<->' 2D distance operator which uses the spatial index to search
     * in O(log N) time complexity.
     *
     * @param latitude  The query latitude coordinate.
     * @param longitude The query longitude coordinate.
     * @param limit     The maximum number of nearest responders to return.
     * @return Ordered list of closest available responders.
     */
    @Query(value = "SELECT * FROM responders r WHERE r.status = 'AVAILABLE' " +
                   "ORDER BY r.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT :limit", nativeQuery = true)
    List<Responder> findNearestAvailableResponders(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("limit") int limit
    );

    /**
     * Finds the absolute closest available responder whose custom patrol coverage radius
     * (in kilometers, translated to degrees) covers the specific coordinate.
     * Utilizes logarithmic spatial index lookups.
     */
    @Query(value = "SELECT * FROM responders r WHERE r.status = 'AVAILABLE' " +
                   "AND ST_DWithin(r.location, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326), r.coverage_radius_km / 111.0) " +
                   "ORDER BY r.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT 1", nativeQuery = true)
    Responder findClosestCoveringResponder(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude
    );
}
