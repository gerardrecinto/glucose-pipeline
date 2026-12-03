package glucoselab.spring;

import glucoselab.Counters;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Optional bearer token on /v1/* and request counters, same behavior as the plain Java server. */
@Component
public class ApiFilter extends OncePerRequestFilter {
    private final Counters counters;
    private final String token;

    public ApiFilter(Counters counters, @Value("${API_TOKEN:}") String token) {
        this.counters = counters;
        this.token = token.isBlank() ? null : token;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long t0 = System.nanoTime();
        String path = req.getRequestURI();
        if (path.startsWith("/v1/") && token != null && !("Bearer " + token).equals(req.getHeader("Authorization"))) {
            res.setStatus(401);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"unauthorized\"}");
        } else {
            chain.doFilter(req, res);
        }
        counters.record(route(path), res.getStatus(), System.nanoTime() - t0);
    }

    private static String route(String p) {
        if (p.startsWith("/v1/subjects/") && p.endsWith("/summary")) return "/v1/subjects/{id}/summary";
        if (p.startsWith("/v1/subjects/") && p.endsWith("/readings")) return "/v1/subjects/{id}/readings";
        if (p.equals("/v1/readings") || p.equals("/v1/quality") || p.equals("/healthz") || p.equals("/metrics")) return p;
        return "other";
    }
}
