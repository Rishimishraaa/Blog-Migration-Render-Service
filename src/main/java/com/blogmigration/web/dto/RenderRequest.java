package com.blogmigration.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class RenderRequest {

    @NotBlank(message = "url is required")
    private String url;

    /**
     * Extra wait after load state (ms). Useful for React/MUI pages that hydrate after network idle.
     */
    @Min(0)
    @Max(30000)
    private Integer waitAfterLoadMs;

    /**
     * Playwright load state: load | domcontentloaded | networkidle
     */
    private String waitUntil;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Integer getWaitAfterLoadMs() {
        return waitAfterLoadMs;
    }

    public void setWaitAfterLoadMs(Integer waitAfterLoadMs) {
        this.waitAfterLoadMs = waitAfterLoadMs;
    }

    public String getWaitUntil() {
        return waitUntil;
    }

    public void setWaitUntil(String waitUntil) {
        this.waitUntil = waitUntil;
    }
}
