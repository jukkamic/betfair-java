package com.betfair.dto;

import java.time.LocalDateTime;

public class BetfairEvent {
    private String id;
    private String name;
    private LocalDateTime openDate;

    public BetfairEvent() {}

    public BetfairEvent(String id, String name, LocalDateTime openDate) {
        this.id = id;
        this.name = name;
        this.openDate = openDate;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDateTime getOpenDate() {
        return openDate;
    }

    public void setOpenDate(LocalDateTime openDate) {
        this.openDate = openDate;
    }
}