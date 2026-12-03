package glucoselab.spring;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"glucose.demo=true", "API_TOKEN=secret"})
@AutoConfigureMockMvc
class ReadingsControllerTest {
    @Autowired MockMvc mvc;

    private static final String AUTH = "Bearer secret";

    @Test
    void healthNeedsNoToken() throws Exception {
        mvc.perform(get("/healthz")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void v1RequiresToken() throws Exception {
        mvc.perform(get("/v1/quality")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/quality").header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
    }

    @Test
    void summaryHasMetricsAndNotice() throws Exception {
        mvc.perform(get("/v1/subjects/subject-002/summary").header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.subjectId").value("subject-002"))
                .andExpect(jsonPath("$.summary.timeBelowPct").isNumber())
                .andExpect(jsonPath("$.notice").isString());
    }

    @Test
    void unknownSubjectIs404AndBadDaysIs400() throws Exception {
        mvc.perform(get("/v1/subjects/nope/summary").header("Authorization", AUTH)).andExpect(status().isNotFound());
        mvc.perform(get("/v1/subjects/subject-001/summary?days=0").header("Authorization", AUTH))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ingestRejectsBadRowsAndRetryIsIdempotent() throws Exception {
        long ts = System.currentTimeMillis() / 1000 - 3600;
        String body = "[{\"deviceId\":\"d1\",\"subjectId\":\"spring-test\",\"ts\":" + ts + ",\"mgdl\":110},"
                + "{\"deviceId\":\"d1\",\"subjectId\":\"spring-test\",\"ts\":" + (ts + 300) + ",\"mgdl\":5}]";
        mvc.perform(post("/v1/readings").header("Authorization", AUTH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.rejected.length()").value(1));
        mvc.perform(post("/v1/readings").header("Authorization", AUTH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.accepted").value(0))
                .andExpect(jsonPath("$.duplicates").value(1));
    }

    @Test
    void metricsRenderPrometheusText() throws Exception {
        mvc.perform(get("/metrics")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("glucose_readings_accepted_total")));
    }
}
