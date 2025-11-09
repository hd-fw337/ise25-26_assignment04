package de.seuhd.campuscoffee.domain.model;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import lombok.Builder;
import org.jspecify.annotations.NonNull;

import java.util.Map;

/**
 * Represents an OpenStreetMap node with relevant Point of Sale information.
 * This is the domain model for OSM data before it is converted to a POS object.
 *
 * @param nodeId The OpenStreetMap node ID.
 * @param lat The latitude of the node.
 * @param lon The longitude of the node.
 * @param tags The tags associated with the node.
 */
@Builder
public record OsmNode(
    @JacksonXmlProperty(isAttribute = true) @NonNull Long nodeId,
    @JacksonXmlProperty(isAttribute = true) @NonNull Double lat,
    @JacksonXmlProperty(isAttribute = true) @NonNull Double lon,
    @NonNull Map<String, String> tags
) {
}
