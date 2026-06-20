package com.blogmigration.web.dto;

import java.time.Instant;
import java.util.List;

/**
 * Response returned by the inspect endpoint containing DOM element data and summary statistics.
 */
public class InspectResponse {

    private String url;
    private String title;
    private List<ElementInfo> elements;
    private DomSummary summary;
    private long renderTimeMs;
    private Instant inspectedAt;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<ElementInfo> getElements() {
        return elements;
    }

    public void setElements(List<ElementInfo> elements) {
        this.elements = elements;
    }

    public DomSummary getSummary() {
        return summary;
    }

    public void setSummary(DomSummary summary) {
        this.summary = summary;
    }

    public long getRenderTimeMs() {
        return renderTimeMs;
    }

    public void setRenderTimeMs(long renderTimeMs) {
        this.renderTimeMs = renderTimeMs;
    }

    public Instant getInspectedAt() {
        return inspectedAt;
    }

    public void setInspectedAt(Instant inspectedAt) {
        this.inspectedAt = inspectedAt;
    }
}
