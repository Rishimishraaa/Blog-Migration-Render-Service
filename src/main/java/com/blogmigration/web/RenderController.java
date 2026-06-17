package com.blogmigration.web;

import com.blogmigration.service.PlaywrightRenderService;
import com.blogmigration.web.dto.RenderRequest;
import com.blogmigration.web.dto.RenderResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class RenderController {

    private final PlaywrightRenderService renderService;

    public RenderController(PlaywrightRenderService renderService) {
        this.renderService = renderService;
    }

    /**
     * Renders a URL in headless Chromium after JavaScript execution.
     * Used by the AEM blog migration tool to obtain fully hydrated HTML for class mapping.
     */
    @PostMapping(value = "/render", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public RenderResponse renderPost(@Valid @RequestBody RenderRequest request) {
        return renderService.render(request.getUrl(), request.getWaitAfterLoadMs(), request.getWaitUntil());
    }

    /**
     * Convenience GET endpoint for quick manual testing.
     */
    @GetMapping(value = "/render", produces = MediaType.APPLICATION_JSON_VALUE)
    public RenderResponse renderGet(@RequestParam("url") String url,
                                    @RequestParam(value = "waitAfterLoadMs", required = false) Integer waitAfterLoadMs,
                                    @RequestParam(value = "waitUntil", required = false) String waitUntil) {
        return renderService.render(url, waitAfterLoadMs, waitUntil);
    }

    @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("service", "Blog-Migration-Render-Service");
        body.put("playwrightReady", renderService.isReady());
        return body;
    }
}
