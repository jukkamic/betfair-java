package com.betfair.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.betfair.dto.EventType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class EventTypesLoader {
    
    private static final String EVENT_TYPES_FILE = "api-dicts/eventTypes.json";
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private List<EventType> cachedEventTypes;
    
    public List<EventType> getEventTypes() {
        if (cachedEventTypes != null) {
            return cachedEventTypes;
        }
        
        try {
            InputStream inputStream = new ClassPathResource(EVENT_TYPES_FILE).getInputStream();
            JsonNode rootNode = objectMapper.readTree(inputStream);
            
            List<EventType> eventTypes = new ArrayList<>();
            
            // Parse JSON structure
            if (rootNode.isArray() && rootNode.size() > 0) {
                JsonNode firstElement = rootNode.get(0);
                if (firstElement.has("result") && firstElement.get("result").isArray()) {
                    JsonNode resultArray = firstElement.get("result");
                    for (JsonNode resultItem : resultArray) {
                        if (resultItem.has("eventType")) {
                            JsonNode eventTypeNode = resultItem.get("eventType");
                            String id = eventTypeNode.get("id").asText();
                            String name = eventTypeNode.get("name").asText();
                            eventTypes.add(new EventType(id, name));
                        }
                    }
                }
            }
            
            cachedEventTypes = eventTypes;
            return eventTypes;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load event types from JSON", e);
        }
    }
}