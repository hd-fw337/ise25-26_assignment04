package de.seuhd.campuscoffee.data.impl;

import de.seuhd.campuscoffee.domain.exceptions.OsmNodeNotFoundException;
import de.seuhd.campuscoffee.domain.model.OsmNode;
import de.seuhd.campuscoffee.domain.ports.OsmDataService;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

/**
 * OSM import service.
 */
@Service
@Slf4j
class OsmDataServiceImpl implements OsmDataService {

    private final RestTemplate restTemplate = new RestTemplate();

    static {
        // Add User-Agent to avoid 403 from OSM API
        System.setProperty("http.agent", "CampusCoffee/1.0");
    }

    @Override
    public @NonNull OsmNode fetchNode(@NonNull Long nodeId) throws OsmNodeNotFoundException {
        log.info("Fetching OSM node {} from OpenStreetMap API", nodeId);

        String url = "https://www.openstreetmap.org/api/0.6/node/" + nodeId;
        try {
            String xmlResponse = restTemplate.getForObject(url, String.class);
            if (xmlResponse == null) {
                throw new OsmNodeNotFoundException(nodeId);
            }

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xmlResponse)));

            Element nodeElement = (Element) doc.getElementsByTagName("node").item(0);
            if (nodeElement == null) {
                throw new OsmNodeNotFoundException(nodeId);
            }

            double lat = Double.parseDouble(nodeElement.getAttribute("lat"));
            double lon = Double.parseDouble(nodeElement.getAttribute("lon"));

            Map<String, String> tags = new HashMap<>();
            NodeList tagList = nodeElement.getElementsByTagName("tag");
            for (int i = 0; i < tagList.getLength(); i++) {
                Element tag = (Element) tagList.item(i);
                String key = tag.getAttribute("k");
                String value = tag.getAttribute("v");
                tags.put(key, value);
            }

            return OsmNode.builder()
                    .nodeId(nodeId)
                    .tags(tags)
                    .lat(lat)
                    .lon(lon)
                    .build();

        } catch (Exception e) {
            log.error("Error fetching OSM node {}: {}", nodeId, e.getMessage());
            throw new OsmNodeNotFoundException(nodeId);
        }
    }
}
