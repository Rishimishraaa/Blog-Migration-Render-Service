package com.blogmigration.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public class InspectRequest {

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

    /**
     * Maximum DOM depth to traverse. Default 15, max 50.
     */
    @Min(1)
    @Max(250)
    private Integer maxDepth;

    /**
     * Whether to include a text preview (first 150 chars of visible text) for each element.
     */
    private boolean includeTextPreview = true;

    /**
     * Optional list of tag names to include. When non-empty, only elements matching these tags are returned.
     */
    private List<String> filterTags;

    /**
     * Whether to block heavy resources (images, stylesheets, fonts, media).
     */
    private Boolean blockHeavyResources;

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

    public Integer getMaxDepth() {
        return maxDepth;
    }

    public void setMaxDepth(Integer maxDepth) {
        this.maxDepth = maxDepth;
    }

    public boolean isIncludeTextPreview() {
        return includeTextPreview;
    }

    public void setIncludeTextPreview(boolean includeTextPreview) {
        this.includeTextPreview = includeTextPreview;
    }

    public List<String> getFilterTags() {
        return filterTags;
    }

    public void setFilterTags(List<String> filterTags) {
        this.filterTags = filterTags;
    }

    public Boolean getBlockHeavyResources() {
        return blockHeavyResources;
    }

    public void setBlockHeavyResources(Boolean blockHeavyResources) {
        this.blockHeavyResources = blockHeavyResources;
    }
}
