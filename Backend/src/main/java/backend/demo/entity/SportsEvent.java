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

    @Column(length = 60)
    private String tournamentId;

    @Column(length = 60)
    private String homeTeamId;

    @Column(length = 60)
    private String awayTeamId;

    @Column(length = 200)
    private String scoreSummary;

    @Column(length = 800)
    private String streamUrl;

    @Column(length = 500)
    private String highlightPlaylistPath;

    @Column(length = 30)
    private String highlightStatus;

    @Column(length = 80)
    private String externalMatchId;

    @Column(length = 60)
    private String sourceProvider;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean published = true;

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

    public String getTournamentId() {
        return tournamentId;
    }

    public void setTournamentId(String tournamentId) {
        this.tournamentId = tournamentId;
    }

    public String getHomeTeamId() {
        return homeTeamId;
    }

    public void setHomeTeamId(String homeTeamId) {
        this.homeTeamId = homeTeamId;
    }

    public String getAwayTeamId() {
        return awayTeamId;
    }

    public void setAwayTeamId(String awayTeamId) {
        this.awayTeamId = awayTeamId;
    }

    public String getScoreSummary() {
        return scoreSummary;
    }

    public void setScoreSummary(String scoreSummary) {
        this.scoreSummary = scoreSummary;
    }

    public String getStreamUrl() {
        return streamUrl;
    }

    public void setStreamUrl(String streamUrl) {
        this.streamUrl = streamUrl;
    }

    public String getHighlightPlaylistPath() {
        return highlightPlaylistPath;
    }

    public void setHighlightPlaylistPath(String highlightPlaylistPath) {
        this.highlightPlaylistPath = highlightPlaylistPath;
    }

    public String getHighlightStatus() {
        return highlightStatus;
    }

    public void setHighlightStatus(String highlightStatus) {
        this.highlightStatus = highlightStatus;
    }

    public String getExternalMatchId() {
        return externalMatchId;
    }

    public void setExternalMatchId(String externalMatchId) {
        this.externalMatchId = externalMatchId;
    }

    public String getSourceProvider() {
        return sourceProvider;
    }

    public void setSourceProvider(String sourceProvider) {
        this.sourceProvider = sourceProvider;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }
}
