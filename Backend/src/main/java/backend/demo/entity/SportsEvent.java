package backend.demo.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "sports_events")
public class SportsEvent {

    @Id
    @Column(length = 60)
    private String id;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 40)
    private String sport;

    @Column(nullable = false, length = 80)
    private String league;

    @Column(nullable = false, length = 120)
    private String teams;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, length = 60)
    private String scheduleTime;

    @Column(nullable = false, length = 30)
    private String viewers;

    @Column(nullable = false, length = 100)
    private String venue;

    @Column(nullable = false, length = 80)
    private String color;

    @Column(nullable = false)
    private int sortOrder = 0;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSport() {
        return sport;
    }

    public void setSport(String sport) {
        this.sport = sport;
    }

    public String getLeague() {
        return league;
    }

    public void setLeague(String league) {
        this.league = league;
    }

    public String getTeams() {
        return teams;
    }

    public void setTeams(String teams) {
        this.teams = teams;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getScheduleTime() {
        return scheduleTime;
    }

    public void setScheduleTime(String scheduleTime) {
        this.scheduleTime = scheduleTime;
    }

    public String getViewers() {
        return viewers;
    }

    public void setViewers(String viewers) {
        this.viewers = viewers;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
