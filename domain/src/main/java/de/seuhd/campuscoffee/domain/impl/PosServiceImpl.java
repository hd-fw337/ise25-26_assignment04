package de.seuhd.campuscoffee.domain.impl;

import de.seuhd.campuscoffee.domain.exceptions.DuplicatePosNameException;
import de.seuhd.campuscoffee.domain.exceptions.OsmNodeMissingFieldsException;
import de.seuhd.campuscoffee.domain.exceptions.OsmNodeNotFoundException;
import de.seuhd.campuscoffee.domain.model.CampusType;
import de.seuhd.campuscoffee.domain.model.OsmNode;
import de.seuhd.campuscoffee.domain.model.Pos;
import de.seuhd.campuscoffee.domain.exceptions.PosNotFoundException;
import de.seuhd.campuscoffee.domain.model.PosType;
import de.seuhd.campuscoffee.domain.ports.OsmDataService;
import de.seuhd.campuscoffee.domain.ports.PosDataService;
import de.seuhd.campuscoffee.domain.ports.PosService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Implementation of the POS service that handles business logic related to POS entities.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PosServiceImpl implements PosService {
    private final PosDataService posDataService;
    private final OsmDataService osmDataService;

    @Override
    public void clear() {
        log.warn("Clearing all POS data");
        posDataService.clear();
    }

    @Override
    public @NonNull List<Pos> getAll() {
        log.debug("Retrieving all POS");
        return posDataService.getAll();
    }

    @Override
    public @NonNull Pos getById(@NonNull Long id) throws PosNotFoundException {
        log.debug("Retrieving POS with ID: {}", id);
        return posDataService.getById(id);
    }

    @Override
    public @NonNull Pos upsert(@NonNull Pos pos) throws PosNotFoundException {
        if (pos.id() == null) {
            // Create new POS
            log.info("Creating new POS: {}", pos.name());
            return performUpsert(pos);
        } else {
            // Update existing POS
            log.info("Updating POS with ID: {}", pos.id());
            // POS ID must be set
            Objects.requireNonNull(pos.id());
            // POS must exist in the database before the update
            posDataService.getById(pos.id());
            return performUpsert(pos);
        }
    }

    @Override
    public @NonNull Pos importFromOsmNode(@NonNull Long nodeId) throws OsmNodeNotFoundException {
        log.info("Importing POS from OpenStreetMap node {}...", nodeId);

        // Fetch the OSM node data using the port
        OsmNode osmNode = osmDataService.fetchNode(nodeId);

        // Convert OSM node to POS domain object and upsert it
        // TODO: Implement the actual conversion (the response is currently hard-coded).
        Pos savedPos = upsert(convertOsmNodeToPos(osmNode));
        log.info("Successfully imported POS '{}' from OSM node {}", savedPos.name(), nodeId);

        return savedPos;
    }

    /**
     * Converts an OSM node to a POS domain object.
     */
    private @NonNull Pos convertOsmNodeToPos(@NonNull OsmNode osmNode) {
        Map<String, String> tags = osmNode.tags();

        // Extract required fields
        String name = tags.get("name");
        if (name == null || name.trim().isEmpty()) {
            throw new OsmNodeMissingFieldsException(osmNode.nodeId());
        }

        String street = tags.get("addr:street");
        String houseNumber = tags.get("addr:housenumber");
        String city = tags.get("addr:city");
        String postcodeStr = tags.get("addr:postcode");

        if (street == null || houseNumber == null || city == null || postcodeStr == null) {
            throw new OsmNodeMissingFieldsException(osmNode.nodeId());
        }

        Integer postalCode;
        try {
            postalCode = Integer.parseInt(postcodeStr);
        } catch (NumberFormatException e) {
            throw new OsmNodeMissingFieldsException(osmNode.nodeId());
        }

        // Determine type from amenity
        String amenity = tags.get("amenity");
        PosType type;
        if ("cafe".equals(amenity)) {
            type = PosType.CAFE;
        } else if ("vending_machine".equals(amenity)) {
            type = PosType.VENDING_MACHINE;
        } else if ("bakery".equals(amenity)) {
            type = PosType.BAKERY;
        } else {
            // Default or throw exception
            throw new OsmNodeMissingFieldsException(osmNode.nodeId());
        }

        // Determine campus - for now, hard-coded based on location, but could be improved
        CampusType campus = determineCampus(osmNode.lat(), osmNode.lon(), city, postalCode);

        // Description - use description tag or cuisine or default
        String description = tags.get("description");
        if (description == null || description.trim().isEmpty()) {
            description = tags.get("cuisine");
            if (description == null || description.trim().isEmpty()) {
                description = "Imported from OpenStreetMap";
            }
        }

        return Pos.builder()
                .name(name)
                .description(description)
                .type(type)
                .campus(campus)
                .street(street)
                .houseNumber(houseNumber)
                .postalCode(postalCode)
                .city(city)
                .build();
    }

    /**
     * Determines the campus based on location.
     * This is a simple implementation - could be enhanced with more precise geo-fencing.
     */
    private @NonNull CampusType determineCampus(double lat, double lon, String city, Integer postalCode) {
        // For Heidelberg, ALTSTADT is old town
        if ("Heidelberg".equals(city) && postalCode == 69117) {
            return CampusType.ALTSTADT;
        }
        // Default to ALTSTADT for now
        return CampusType.ALTSTADT;
    }

    /**
     * Performs the actual upsert operation with consistent error handling and logging.
     * Database constraint enforces name uniqueness - data layer will throw DuplicatePosNameException if violated.
     * JPA lifecycle callbacks (@PrePersist/@PreUpdate) set timestamps automatically.
     *
     * @param pos the POS to upsert
     * @return the persisted POS with updated ID and timestamps
     * @throws DuplicatePosNameException if a POS with the same name already exists
     */
    private @NonNull Pos performUpsert(@NonNull Pos pos) throws DuplicatePosNameException {
        try {
            Pos upsertedPos = posDataService.upsert(pos);
            log.info("Successfully upserted POS with ID: {}", upsertedPos.id());
            return upsertedPos;
        } catch (DuplicatePosNameException e) {
            log.error("Error upserting POS '{}': {}", pos.name(), e.getMessage());
            throw e;
        }
    }
}
