package de.seuhd.campuscoffee.data.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import de.seuhd.campuscoffee.domain.exceptions.OsmNodeNotFoundException;
import de.seuhd.campuscoffee.domain.model.OsmNode;
import de.seuhd.campuscoffee.domain.ports.OsmDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * OSM import service.
 */
@Service
@Slf4j
@RequiredArgsConstructor
class OsmDataServiceImpl implements OsmDataService {

    private final RestTemplate restTemplate;
    private static final String OSM_API_URL = "https://api.openstreetmap.org/api/0.6/node/{id}";

    @Override
    public @NonNull OsmNode fetchNode(@NonNull Long nodeId) throws OsmNodeNotFoundException {
        log.info("Fetching OSM node {} from API", nodeId);
        try {
            String xmlResponse = restTemplate.getForObject(OSM_API_URL, String.class, nodeId);
            if (xmlResponse == null) {
                throw new OsmNodeNotFoundException(nodeId);
            }
            return parseOsmNode(xmlResponse);
        } catch (HttpClientErrorException.NotFound e) {
            throw new OsmNodeNotFoundException(nodeId);
        } catch (IOException e) {
            log.error("Error parsing OSM node XML for node ID {}", nodeId, e);
            throw new RuntimeException("Error parsing OSM node XML", e);
        }
    }

    private OsmNode parseOsmNode(String xmlResponse) throws IOException {
        XmlMapper xmlMapper = new XmlMapper();
        JsonNode root = xmlMapper.readTree(xmlResponse);
        JsonNode node = root.get("node");
        if (node == null) {
            throw new IOException("Invalid OSM XML response: 'node' element not found.");
        }

        Long nodeId = node.get("id").asLong();
        Double lat = node.get("lat").asDouble();
        Double lon = node.get("lon").asDouble();

        Map<String, String> tags = new HashMap<>();
        if (node.has("tag")) {
            for (JsonNode tagNode : node.withArray("tag")) {
                tags.put(tagNode.get("k").asText(), tagNode.get("v").asText());
            }
        }

        return OsmNode.builder()
                .nodeId(nodeId)
                .lat(lat)
                .lon(lon)
                .tags(tags)
                .build();
    }
}
