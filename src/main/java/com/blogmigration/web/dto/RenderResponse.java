package com.blogmigration.web.dto;

import java.time.Instant;

public class RenderResponse {

    private String url;
    private String title;
    private String html;
    private int htmlLength;
    private String waitUntil;
    private int waitAfterLoadMs;
    private long renderTimeMs;
    private Instant renderedAt;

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

    public String getHtml() {
        return html;
    }

    public void setHtml(String html) {
        this.html = html;
    }

    public int getHtmlLength() {
        return htmlLength;
    }

    public void setHtmlLength(int htmlLength) {
        this.htmlLength = htmlLength;
    }

    public String getWaitUntil() {
        return waitUntil;
    }

    public void setWaitUntil(String waitUntil) {
        this.waitUntil = waitUntil;
    }

    public int getWaitAfterLoadMs() {
        return waitAfterLoadMs;
    }

    public void setWaitAfterLoadMs(int waitAfterLoadMs) {
        this.waitAfterLoadMs = waitAfterLoadMs;
    }

    public long getRenderTimeMs() {
        return renderTimeMs;
    }

    public void setRenderTimeMs(long renderTimeMs) {
        this.renderTimeMs = renderTimeMs;
    }

    public Instant getRenderedAt() {
        return renderedAt;
    }

    public void setRenderedAt(Instant renderedAt) {
        this.renderedAt = renderedAt;
    }
}
