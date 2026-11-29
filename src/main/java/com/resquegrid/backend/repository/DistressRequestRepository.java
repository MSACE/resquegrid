package com.resquegrid.backend.repository;

import com.resquegrid.backend.model.DistressRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for managing DistressRequest entities.
 * Features native spatial querying using PostGIS commands.
 */
@Repository
public interface DistressRequestRepository extends JpaRepository<DistressRequest, Long> {

    /**
     * Finds all distress requests within a given degree radius from a central latitude and longitude.
     * Uses the PostGIS native ST_DWithin function.
     *
     * @param latitude      The central latitude coordinate.
     * @param longitude     The central longitude coordinate.
     * @param radiusDegrees The search radius in degrees (1 degree ≈ 111 km).
     * @return List of distress requests within the radius.
     */
    @Query(value = "SELECT * FROM distress_requests d WHERE ST_DWithin(d.location, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326), :radiusDegrees)", nativeQuery = true)
    List<DistressRequest> findNearbyRequests(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("radiusDegrees") double radiusDegrees
    );

    /**
     * Finds the closest active, unassigned distress request whose coordinate falls within
     * a responder's patrol coverage sector (measured accurately in geodesic meters).
     */
    @Query(value = "SELECT * FROM distress_requests d " +
                   "WHERE d.id NOT IN (SELECT r.active_distress_id FROM responders r WHERE r.active_distress_id IS NOT NULL) " +
                   "AND ST_DWithin(d.location::geography, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography, :coverageRadiusMeters) " +
                   "ORDER BY d.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT 1", nativeQuery = true)
    DistressRequest findClosestUnassignedDistressCovered(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("coverageRadiusMeters") double coverageRadiusMeters
    );

    /**
     * Finds the closest active, unassigned distress request of a specific category
     * within a responder's patrol coverage sector (for specialized unit prioritization).
     */
    @Query(value = "SELECT * FROM distress_requests d " +
                   "WHERE d.incident_category = :category " +
                   "AND d.id NOT IN (SELECT r.active_distress_id FROM responders r WHERE r.active_distress_id IS NOT NULL) " +
                   "AND ST_DWithin(d.location::geography, ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography, :coverageRadiusMeters) " +
                   "ORDER BY d.location <-> ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) " +
                   "LIMIT 1", nativeQuery = true)
    DistressRequest findClosestUnassignedDistressCoveredByCategory(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("coverageRadiusMeters") double coverageRadiusMeters,
            @Param("category") String category
    );
}
