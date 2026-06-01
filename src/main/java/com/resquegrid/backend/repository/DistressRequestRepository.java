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
}
