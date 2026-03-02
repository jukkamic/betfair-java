package com.betfair.controller;

import com.betfair.dto.*;
import com.betfair.model.User;
import com.betfair.service.UserService;
import com.betfair.service.BetfairApiService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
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

    private static final String TEST_MODE = "true";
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

        model.addAttribute("testMode", TEST_MODE);
        model.addAttribute("eventTypes", betfairApiService.getEventTypes());
        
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

        model.addAttribute("testMode", TEST_MODE);
        model.addAttribute("eventTypes", betfairApiService.getEventTypes());

        if (eventTypeId != null) {
            session.setAttribute("selectedEventTypeId", eventTypeId);
            model.addAttribute("currentEventTypeId", eventTypeId);
        } else {
            String currentEventTypeId = (String) session.getAttribute("selectedEventTypeId");
            model.addAttribute("currentEventTypeId", currentEventTypeId != null ? currentEventTypeId : "1");
        }

        List<BetfairEvent> results = betfairApiService.findEvents(
            SESSION_TOKEN, 
            API_KEY, 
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

        model.addAttribute("testMode", TEST_MODE);
        model.addAttribute("eventId", eventId);

        MarketData marketData = betfairApiService.getMarketData(
            SESSION_TOKEN, 
            API_KEY, 
            eventId
        );
        
        model.addAttribute("market", marketData);

        return "event_details";
    }
}