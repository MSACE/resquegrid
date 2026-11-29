package com.resquegrid.backend.repository;

import com.resquegrid.backend.model.Responder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing Responder entities.
 * Includes K-NN nearest neighbor spatial search using PostGIS distance index operators
 * and WGS84 geodesic coverage checks.
 */
@Repository
public interface ResponderRepository extends JpaRepository<Responder, Long> {

    /**
     * Finds the closest available responders to a specific latitude and longitude point.
     * Uses the PostGIS '&lt;-&gt;' 2D distance operator with the spatial index for O(log N) lookups.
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
     * Finds the closest available responder of a specific specialization whose patrol coverage
     * radius (in geodesic meters) covers the given coordinate.
     */
    @Query(value = "SELECT * FROM responders r WHERE r.status = 'AVAILABLE' " +
                   "AND r.responder_type = :responderType " +
                   "AND ST_DWithin(r.location::geography, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography, r.coverage_radius_km * 1000.0) " +
                   "ORDER BY r.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT 1", nativeQuery = true)
    Responder findClosestCoveringResponderByType(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("responderType") String responderType
    );

    /**
     * Finds the absolute closest available responder of any type whose custom patrol coverage
     * radius (in geodesic meters) covers the specific coordinate.
     */
    @Query(value = "SELECT * FROM responders r WHERE r.status = 'AVAILABLE' " +
                   "AND ST_DWithin(r.location::geography, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography, r.coverage_radius_km * 1000.0) " +
                   "ORDER BY r.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT 1", nativeQuery = true)
    Responder findClosestCoveringResponder(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude
    );
}
