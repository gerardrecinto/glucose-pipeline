package glucoselab.spring;

import glucoselab.Counters;
import glucoselab.InsightProvider;
import glucoselab.ReadingStore;
import glucoselab.RuleInsights;
import glucoselab.SyntheticData;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;

@SpringBootApplication
public class SpringMain {
    public static void main(String[] args) {
        SpringApplication.run(SpringMain.class, args);
    }

    @Bean
    ReadingStore store(@Value("${glucose.data-dir:}") String dir) throws Exception {
        if (dir.isBlank()) return new ReadingStore(null);
        Path d = Path.of(dir);
        Files.createDirectories(d);
        return new ReadingStore(d.resolve("readings.jsonl"));
    }

    @Bean
    InsightProvider insights() {
        return new RuleInsights();
    }

    @Bean
    Counters counters() {
        return new Counters();
    }

    @Bean
    CommandLineRunner demo(ReadingStore store, @Value("${glucose.demo:false}") boolean demo) {
        return args -> {
            if (!demo) return;
            long now = System.currentTimeMillis() / 1000;
            var r = store.ingest(SyntheticData.demo(now), now);
            System.out.println("demo data: " + r.accepted() + " readings for subject-001, subject-002, subject-003");
        };
    }
}
