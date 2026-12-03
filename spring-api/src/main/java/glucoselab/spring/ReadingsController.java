package glucoselab.spring;

import glucoselab.Counters;
import glucoselab.InsightGuard;
import glucoselab.InsightProvider;
import glucoselab.Reading;
import glucoselab.ReadingStore;
import glucoselab.Stats;
import glucoselab.Summary;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReadingsController {
    static final int MAX_BATCH = 5000;
    static final String NOTICE = "Synthetic data. Not medical advice and not a medical device.";

    private final ReadingStore store;
    private final InsightProvider insights;
    private final Counters counters;

    public ReadingsController(ReadingStore store, InsightProvider insights, Counters counters) {
        this.store = store;
        this.insights = insights;
        this.counters = counters;
    }

    @PostMapping("/v1/readings")
    public ResponseEntity<?> ingest(@RequestBody List<Reading> rows) {
        if (rows.size() > MAX_BATCH) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("error", "batch_too_large", "max", MAX_BATCH));
        }
        return ResponseEntity.ok(store.ingest(rows, System.currentTimeMillis() / 1000));
    }

    @GetMapping("/v1/quality")
    public Map<String, Object> quality() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("accepted", store.acceptedTotal());
        m.put("duplicates", store.duplicatesTotal());
        m.put("rejectedByReason", store.rejectedTotals());
        return m;
    }

    @GetMapping("/v1/subjects/{id}/summary")
    public ResponseEntity<?> summary(@PathVariable String id, @RequestParam(defaultValue = "14") int days) {
        if (!store.knows(id)) return unknown();
        if (days < 1 || days > 90) return ResponseEntity.badRequest().body(Map.of("error", "days_must_be_1_to_90"));
        long end = store.latestTs(id);
        long from = end - days * 86400L + 1;
        Summary s = Stats.compute(id, store.range(id, from, end), days);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("summary", s);
        m.put("insights", InsightGuard.apply(s, insights.insights(s)));
        m.put("notice", NOTICE);
        return ResponseEntity.ok(m);
    }

    @GetMapping("/v1/subjects/{id}/readings")
    public ResponseEntity<?> readings(@PathVariable String id,
                                      @RequestParam(required = false) Long from,
                                      @RequestParam(required = false) Long to) {
        if (!store.knows(id)) return unknown();
        long end = to != null ? to : store.latestTs(id);
        long start = from != null ? from : end - 86400L;
        if (start > end) return ResponseEntity.badRequest().body(Map.of("error", "from_after_to"));
        return ResponseEntity.ok(store.range(id, start, end));
    }

    @GetMapping("/healthz")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping(value = "/metrics", produces = MediaType.TEXT_PLAIN_VALUE)
    public String metrics() {
        return counters.render(store);
    }

    private static ResponseEntity<Map<String, String>> unknown() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "unknown_subject"));
    }
}
