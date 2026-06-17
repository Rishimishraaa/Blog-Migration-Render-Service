package com.blogmigration.service;

import com.blogmigration.config.RenderProperties;
import com.blogmigration.util.UrlSafetyValidator;
import com.blogmigration.web.dto.RenderResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;

@Service
public class PlaywrightRenderService {

    private static final Logger LOG = LoggerFactory.getLogger(PlaywrightRenderService.class);
    private static final Set<String> BLOCKED_RESOURCE_TYPES = Set.of("image", "media", "font", "stylesheet");

    private final RenderProperties properties;
    private final UrlSafetyValidator urlSafetyValidator;
    private final Semaphore renderSlots;
    private final Object browserLock = new Object();

    private Playwright playwright;
    private Browser browser;

    public PlaywrightRenderService(RenderProperties properties, UrlSafetyValidator urlSafetyValidator) {
        this.properties = properties;
        this.urlSafetyValidator = urlSafetyValidator;
        int slots = Math.max(1, properties.getPlaywright().getMaxConcurrentRenders());
        this.renderSlots = new Semaphore(slots);
    }

    public RenderResponse render(String rawUrl, Integer waitAfterLoadMsOverride, String waitUntilOverride) {
        URI uri = urlSafetyValidator.validate(rawUrl);
        String url = uri.toString();

        RenderProperties.Playwright cfg = properties.getPlaywright();
        int waitAfterLoadMs = waitAfterLoadMsOverride != null ? waitAfterLoadMsOverride : cfg.getWaitAfterLoadMs();
        String waitUntil = waitUntilOverride != null && !waitUntilOverride.isBlank()
                ? waitUntilOverride.trim().toLowerCase(Locale.ROOT)
                : cfg.getWaitUntil().trim().toLowerCase(Locale.ROOT);

        boolean acquired = false;
        try {
            renderSlots.acquire();
            acquired = true;
            return doRender(url, waitUntil, waitAfterLoadMs, cfg);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RenderException("Render queue interrupted for URL: " + url, ex);
        } finally {
            if (acquired) {
                renderSlots.release();
            }
        }
    }

    private RenderResponse doRender(String url, String waitUntil, int waitAfterLoadMs,
                                    RenderProperties.Playwright cfg) {
        long started = System.currentTimeMillis();
        ensureBrowser();

        BrowserContext context = null;
        Page page = null;
        try {
            context = browser.newContext(new Browser.NewContextOptions()
                    .setUserAgent(cfg.getUserAgent())
                    .setIgnoreHTTPSErrors(false));

            if (cfg.isBlockHeavyResources()) {
                context.route("**/*", route -> {
                    String type = route.request().resourceType();
                    if (type != null && BLOCKED_RESOURCE_TYPES.contains(type.toLowerCase(Locale.ROOT))) {
                        route.abort();
                    } else {
                        route.resume();
                    }
                });
            }

            page = context.newPage();
            page.setDefaultNavigationTimeout(cfg.getNavigationTimeoutMs());
            page.setDefaultTimeout(cfg.getNavigationTimeoutMs());

            LOG.info("Rendering URL with Playwright: {} (waitUntil={}, waitAfterLoadMs={}, timeoutMs={}, blockHeavy={})",
                    url, waitUntil, waitAfterLoadMs, cfg.getNavigationTimeoutMs(), cfg.isBlockHeavyResources());
            page.navigate(url, new Page.NavigateOptions()
                    .setWaitUntil(parseWaitUntil(waitUntil))
                    .setTimeout(cfg.getNavigationTimeoutMs()));

            if (waitAfterLoadMs > 0) {
                page.waitForTimeout(waitAfterLoadMs);
            }

            String html = page.content();
            String title = page.title();

            RenderResponse response = new RenderResponse();
            response.setUrl(url);
            response.setTitle(title);
            response.setHtml(html);
            response.setHtmlLength(html != null ? html.length() : 0);
            response.setWaitUntil(waitUntil);
            response.setWaitAfterLoadMs(waitAfterLoadMs);
            response.setRenderTimeMs(System.currentTimeMillis() - started);
            response.setRenderedAt(Instant.now());
            return response;
        } catch (RuntimeException ex) {
            throw new RenderException("Failed to render URL: " + url, ex);
        } finally {
            if (page != null) {
                try {
                    page.close();
                } catch (RuntimeException ignored) {
                    // no-op
                }
            }
            if (context != null) {
                try {
                    context.close();
                } catch (RuntimeException ignored) {
                    // no-op
                }
            }
        }
    }

    public boolean isReady() {
        synchronized (browserLock) {
            return browser != null && browser.isConnected();
        }
    }

    private void ensureBrowser() {
        if (browser != null && browser.isConnected()) {
            return;
        }
        synchronized (browserLock) {
            if (browser != null && browser.isConnected()) {
                return;
            }
            shutdownBrowser();
            LOG.info("Starting Playwright Chromium (headless={})", properties.getPlaywright().isHeadless());
            playwright = Playwright.create();
            browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                    .setHeadless(properties.getPlaywright().isHeadless()));
        }
    }

    @PreDestroy
    public void shutdown() {
        shutdownBrowser();
    }

    private void shutdownBrowser() {
        synchronized (browserLock) {
            if (browser != null) {
                try {
                    browser.close();
                } catch (RuntimeException ex) {
                    LOG.warn("Error closing Playwright browser: {}", ex.getMessage());
                }
                browser = null;
            }
            if (playwright != null) {
                try {
                    playwright.close();
                } catch (RuntimeException ex) {
                    LOG.warn("Error closing Playwright: {}", ex.getMessage());
                }
                playwright = null;
            }
        }
    }

    private static WaitUntilState parseWaitUntil(String waitUntil) {
        switch (waitUntil) {
            case "load":
                return WaitUntilState.LOAD;
            case "networkidle":
                return WaitUntilState.NETWORKIDLE;
            case "domcontentloaded":
            default:
                return WaitUntilState.DOMCONTENTLOADED;
        }
    }
}
