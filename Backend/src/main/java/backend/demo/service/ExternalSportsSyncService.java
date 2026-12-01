package backend.demo.service;

import backend.demo.dto.CatalogDtos.ExternalSportsStatusResponse;
import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.SportsEventResponse;
import backend.demo.entity.SportsEvent;
import backend.demo.exception.ApiException;
import backend.demo.repository.SportsEventRepository;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ExternalSportsSyncService {

    private final SportsEventRepository sportsRepo;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String cricketUrl;
    private final String cricketKey;
    private final String footballUrl;
    private final String footballKey;

    public ExternalSportsSyncService(
            SportsEventRepository sportsRepo,
            ObjectMapper objectMapper,
            @Value("${app.sports.cricapi.url:https://api.cricapi.com/v1/currentMatches}") String cricketUrl,
            @Value("${app.sports.cricapi.key:}") String cricketKey,
            @Value("${app.sports.football.url:https://api.football-data.org/v4/matches}") String footballUrl,
            @Value("${app.sports.football.key:}") String footballKey,
            @Value("${app.sports.sync-timeout-ms:8000}") int timeoutMs) {
        this.sportsRepo = sportsRepo;
        this.objectMapper = objectMapper;
        this.cricketUrl = cricketUrl != null ? cricketUrl.trim() : "";
        this.cricketKey = cricketKey != null ? cricketKey.trim() : "";
        this.footballUrl = footballUrl != null ? footballUrl.trim() : "";
        this.footballKey = footballKey != null ? footballKey.trim() : "";

        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofMillis(Math.max(1000, timeoutMs)));
        rf.setReadTimeout(Duration.ofMillis(Math.max(1000, timeoutMs)));
        this.restClient = RestClient.builder().requestFactory(rf).build();
    }

    public ExternalSportsStatusResponse getStatus() {
        boolean cricketOk = !cricketKey.isBlank();
        boolean footballOk = !footballKey.isBlank();
        String msg;
        if (!cricketOk && !footballOk) {
            msg = "No external sports API keys configured (SPORTS_CRICKET_API_KEY / SPORTS_FOOTBALL_API_KEY). Using admin-managed matches only.";
        } else {
            List<String> enabled = new ArrayList<>();
            if (cricketOk) enabled.add("Cricket");
            if (footballOk) enabled.add("Football");
            msg = "External live sync enabled for: " + String.join(", ", enabled);
        }
        return new ExternalSportsStatusResponse(cricketOk, footballOk, msg);
    }

    public List<SportsEventResponse> syncExternalMatches() {
        boolean cricketOk = !cricketKey.isBlank();
        boolean footballOk = !footballKey.isBlank();
        if (!cricketOk && !footballOk) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "External sports API keys are not configured. Set SPORTS_CRICKET_API_KEY or SPORTS_FOOTBALL_API_KEY.");
        }

        List<SportsEvent> synced = new ArrayList<>();
        if (cricketOk) {
            synced.addAll(syncCricketMatches());
        }
        if (footballOk) {
            synced.addAll(syncFootballMatches());
        }
        return synced.stream().map(DtoMapper::toSportsEventResponse).toList();
    }

    private List<SportsEvent> syncCricketMatches() {
        String separator = cricketUrl.contains("?") ? "&" : "?";
        String fullUrl = cricketUrl + separator + "apikey=" + cricketKey + "&offset=0";
        String body = restClient.get().uri(fullUrl).retrieve().body(String.class);
        JsonNode root = objectMapper.readTree(body);
        JsonNode data = root.path("data");
        if (!data.isArray()) {
            return List.of();
        }
        List<SportsEvent> saved = new ArrayList<>();
        int idx = 0;
        for (JsonNode node : data) {
            String extId = node.path("id").asText("").trim();
            if (extId.isEmpty()) continue;
            String id = "ext-cric-" + extId;
            SportsEvent ev = sportsRepo.findById(id).orElseGet(SportsEvent::new);
            ev.setId(id);
            ev.setExternalMatchId(extId);
            ev.setSourceProvider("cricapi");
            ev.setSport("Cricket");
            ev.setTitle(node.path("name").asText("Cricket Match"));
            ev.setLeague(node.path("matchType").asText("International").toUpperCase());
            JsonNode teamsArr = node.path("teams");
            if (teamsArr.isArray() && teamsArr.size() >= 2) {
                ev.setTeams(teamsArr.get(0).asText("") + " vs " + teamsArr.get(1).asText(""));
            } else {
                ev.setTeams(ev.getTitle());
            }
            boolean ended = node.path("matchEnded").asBoolean(false);
            boolean started = node.path("matchStarted").asBoolean(false);
            ev.setStatus(ended ? "Completed" : (started ? "Live" : "Upcoming"));
            ev.setScheduleTime(node.path("dateTimeGMT").asText("Scheduled"));
            ev.setVenue(node.path("venue").asText("TBD"));
            ev.setScoreSummary(node.path("status").asText(""));
            ev.setViewers(started && !ended ? "Live Feed" : "Scheduled");
            ev.setColor("from-blue-900/60 to-slate-900");
            ev.setSortOrder(100 + idx++);
            ev.setPublished(true);
            saved.add(sportsRepo.save(ev));
        }
        return saved;
    }

    private List<SportsEvent> syncFootballMatches() {
        String body = restClient.get()
                .uri(footballUrl)
                .header("X-Auth-Token", footballKey)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(body);
        JsonNode matches = root.path("matches");
        if (!matches.isArray()) {
            return List.of();
        }
        List<SportsEvent> saved = new ArrayList<>();
        int idx = 0;
        for (JsonNode node : matches) {
            String extId = node.path("id").asText("").trim();
            if (extId.isEmpty()) continue;
            String id = "ext-foot-" + extId;
            SportsEvent ev = sportsRepo.findById(id).orElseGet(SportsEvent::new);
            ev.setId(id);
            ev.setExternalMatchId(extId);
            ev.setSourceProvider("football-data");
            ev.setSport("Football");
            String home = node.path("homeTeam").path("name").asText("Home");
            String away = node.path("awayTeam").path("name").asText("Away");
            ev.setTitle(home + " vs " + away);
            ev.setTeams(home + " vs " + away);
            ev.setLeague(node.path("competition").path("name").asText("League"));
            String rawStatus = node.path("status").asText("SCHEDULED");
            ev.setStatus(("IN_PLAY".equals(rawStatus) || "PAUSED".equals(rawStatus) || "LIVE".equals(rawStatus))
                    ? "Live"
                    : ("FINISHED".equals(rawStatus) ? "Completed" : "Upcoming"));
            ev.setScheduleTime(node.path("utcDate").asText("Scheduled"));
            ev.setVenue(node.path("area").path("name").asText("Stadium"));
            JsonNode ft = node.path("score").path("fullTime");
            if (!ft.path("home").isMissingNode() && !ft.path("home").isNull()) {
                ev.setScoreSummary(home + " " + ft.path("home").asInt(0) + " - " + ft.path("away").asInt(0) + " " + away);
            }
            ev.setViewers("Live".equals(ev.getStatus()) ? "Live Feed" : "Scheduled");
            ev.setColor("from-emerald-900/60 to-slate-900");
            ev.setSortOrder(200 + idx++);
            ev.setPublished(true);
            saved.add(sportsRepo.save(ev));
        }
        return saved;
    }
}
