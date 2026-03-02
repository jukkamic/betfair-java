package com.betfair.controller;

import com.betfair.dto.*;
import com.betfair.model.User;
import com.betfair.service.UserService;
import com.betfair.service.BetfairApiService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class MainController {

    @Autowired
    private BetfairApiService betfairApiService;

    @Autowired
    private UserService userService;

    @Autowired
    private Environment environment;

    private String getSessionToken() {
        // Check if we're using mock mode
        boolean mockEnabled = environment.getProperty("betfair.mock.enabled", Boolean.class, true);
        if (mockEnabled) {
            return "mock-session-token";
        } else {
            // In real mode, this would be obtained from Betfair login
            return "real-session-token";
        }
    }

    private String getApiKey() {
        // Check if we're using mock mode
        boolean mockEnabled = environment.getProperty("betfair.mock.enabled", Boolean.class, true);
        if (mockEnabled) {
            return "mock-api-key";
        } else {
            // In real mode, this would be from configuration
            return environment.getProperty("betfair.api-key", "");
        }
    }
    private static final String SESSION_TOKEN = "mock-session-token";
    private static final String API_KEY = "mock-api-key";

    @GetMapping("/")
    public String index(Model model, HttpSession session, Authentication authentication) {
        User user = (User) session.getAttribute("user");
        if (user == null && authentication != null && authentication.isAuthenticated()) {
            // Fallback to get user from authentication
            user = userService.findByUsername(authentication.getName()).orElse(null);
            if (user != null) {
                session.setAttribute("user", user);
            }
        }
        if (user != null) {
            model.addAttribute("name", user.getName());
        }

        model.addAttribute("testMode", environment.getProperty("betfair.mock.enabled", Boolean.class, true));
        
        List<EventType> eventTypes = betfairApiService.getEventTypes();
        System.out.println("Event types loaded: " + eventTypes.size() + " types");
        eventTypes.forEach(type -> System.out.println("  - " + type.getId() + ": " + type.getName()));
        model.addAttribute("eventTypes", eventTypes);
        
        String currentEventTypeId = (String) session.getAttribute("selectedEventTypeId");
        if (currentEventTypeId == null) {
            currentEventTypeId = "1"; // Default to Soccer
            session.setAttribute("selectedEventTypeId", currentEventTypeId);
        }
        model.addAttribute("currentEventTypeId", currentEventTypeId);

        return "index";
    }

    @PostMapping("/")
    public String search(@RequestParam String searchTerm,
                         @RequestParam(required = false) String eventTypeId,
                         Model model,
                         HttpSession session,
                         Authentication authentication) {
        User user = (User) session.getAttribute("user");
        if (user == null && authentication != null && authentication.isAuthenticated()) {
            user = userService.findByUsername(authentication.getName()).orElse(null);
            if (user != null) {
                session.setAttribute("user", user);
            }
        }
        if (user != null) {
            model.addAttribute("name", user.getName());
        }

        model.addAttribute("testMode", environment.getProperty("betfair.mock.enabled", Boolean.class, true));
        
        List<EventType> eventTypes = betfairApiService.getEventTypes();
        System.out.println("Event types loaded: " + eventTypes.size() + " types");
        eventTypes.forEach(type -> System.out.println("  - " + type.getId() + ": " + type.getName()));
        model.addAttribute("eventTypes", eventTypes);

        if (eventTypeId != null) {
            session.setAttribute("selectedEventTypeId", eventTypeId);
            model.addAttribute("currentEventTypeId", eventTypeId);
        } else {
            String currentEventTypeId = (String) session.getAttribute("selectedEventTypeId");
            model.addAttribute("currentEventTypeId", currentEventTypeId != null ? currentEventTypeId : "1");
        }

        List<BetfairEvent> results = betfairApiService.findEvents(
            getSessionToken(),
            getApiKey(),
            searchTerm,
            (String) session.getAttribute("selectedEventTypeId")
        );
        
        model.addAttribute("results", results);
        model.addAttribute("searchTerm", searchTerm);

        return "index";
    }

    @GetMapping("/event/{eventId}")
    public String eventDetails(@PathVariable String eventId,
                               Model model,
                               HttpSession session,
                               Authentication authentication) {
        User user = (User) session.getAttribute("user");
        if (user == null && authentication != null && authentication.isAuthenticated()) {
            user = userService.findByUsername(authentication.getName()).orElse(null);
            if (user != null) {
                session.setAttribute("user", user);
            }
        }
        if (user != null) {
            model.addAttribute("name", user.getName());
        }

        model.addAttribute("testMode", environment.getProperty("betfair.mock.enabled", Boolean.class, true));
        model.addAttribute("eventId", eventId);

        MarketData marketData = betfairApiService.getMarketData(
            getSessionToken(),
            getApiKey(),
            eventId
        );
        
        model.addAttribute("market", marketData);

        return "event_details";
    }
}