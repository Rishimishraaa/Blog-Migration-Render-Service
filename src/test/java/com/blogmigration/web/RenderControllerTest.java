package com.blogmigration.web;

import com.blogmigration.service.PlaywrightRenderService;
import com.blogmigration.service.RenderException;
import com.blogmigration.web.dto.RenderResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RenderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlaywrightRenderService renderService;

    @Test
    void renderPost_returnsHtmlPayload() throws Exception {
        RenderResponse response = new RenderResponse();
        response.setUrl("https://example.com/page");
        response.setTitle("Example");
        response.setHtml("<html><body>Hello</body></html>");
        response.setHtmlLength(33);
        response.setWaitUntil("networkidle");
        response.setWaitAfterLoadMs(2000);
        response.setRenderTimeMs(1200);
        response.setRenderedAt(Instant.parse("2026-01-01T00:00:00Z"));

        when(renderService.render(eq("https://example.com/page"), eq(2000), eq("networkidle"), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/render")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/page\",\"waitAfterLoadMs\":2000,\"waitUntil\":\"networkidle\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://example.com/page"))
                .andExpect(jsonPath("$.title").value("Example"))
                .andExpect(jsonPath("$.html").value("<html><body>Hello</body></html>"));
    }

    @Test
    void renderPost_rejectsMissingUrl() throws Exception {
        mockMvc.perform(post("/api/render")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void renderGet_worksForQuickTest() throws Exception {
        RenderResponse response = new RenderResponse();
        response.setUrl("https://example.com");
        response.setHtml("<html></html>");
        when(renderService.render(eq("https://example.com"), eq(null), eq(null), any())).thenReturn(response);

        mockMvc.perform(get("/api/render").param("url", "https://example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://example.com"));
    }

    @Test
    void health_reportsServiceUp() throws Exception {
        when(renderService.isReady()).thenReturn(false);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.playwrightReady").value(false));
    }

    @Test
    void renderFailure_returns502() throws Exception {
        when(renderService.render(any(), any(), any(), any()))
                .thenThrow(new RenderException("Failed to render URL: https://example.com/broken"));

        mockMvc.perform(get("/api/render").param("url", "https://example.com/broken"))
                .andExpect(status().isBadGateway());
    }
}
