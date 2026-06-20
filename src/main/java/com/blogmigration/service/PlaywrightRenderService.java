package com.blogmigration.service;

import com.blogmigration.config.RenderProperties;
import com.blogmigration.util.UrlSafetyValidator;
import com.blogmigration.web.dto.DomSummary;
import com.blogmigration.web.dto.ElementInfo;
import com.blogmigration.web.dto.InspectResponse;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Semaphore;

@Service
public class PlaywrightRenderService {

    private static final Logger LOG = LoggerFactory.getLogger(PlaywrightRenderService.class);
    private static final Set<String> BLOCKED_RESOURCE_TYPES = Set.of("image", "media", "font", "stylesheet");
    private static final int DEFAULT_MAX_DEPTH = 100;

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

    public RenderResponse render(String rawUrl, Integer waitAfterLoadMsOverride, String waitUntilOverride, Boolean blockHeavyResourcesOverride) {
        URI uri = urlSafetyValidator.validate(rawUrl);
        String url = uri.toString();

        RenderProperties.Playwright cfg = properties.getPlaywright();
        int waitAfterLoadMs = waitAfterLoadMsOverride != null ? waitAfterLoadMsOverride : cfg.getWaitAfterLoadMs();
        String waitUntil = waitUntilOverride != null && !waitUntilOverride.isBlank()
                ? waitUntilOverride.trim().toLowerCase(Locale.ROOT)
                : cfg.getWaitUntil().trim().toLowerCase(Locale.ROOT);
        boolean blockHeavy = blockHeavyResourcesOverride != null ? blockHeavyResourcesOverride : cfg.isBlockHeavyResources();

        boolean acquired = false;
        try {
            renderSlots.acquire();
            acquired = true;
            return doRender(url, waitUntil, waitAfterLoadMs, blockHeavy, cfg);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RenderException("Render queue interrupted for URL: " + url, ex);
        } finally {
            if (acquired) {
                renderSlots.release();
            }
        }
    }

    /**
     * Inspects a URL by navigating with Playwright, then walking the DOM tree
     * via in-page JavaScript to collect element metadata and summary statistics.
     *
     * @param rawUrl             the target URL to inspect
     * @param waitAfterLoadMs    optional extra wait after page load (ms)
     * @param waitUntil          Playwright load state override
     * @param maxDepth           maximum DOM depth to traverse (default 15, max 50)
     * @param includeTextPreview whether to capture the first 150 chars of visible text per element
     * @param filterTags         optional list of tag names to include; when non-empty only matching tags are returned
     * @return an {@link InspectResponse} containing collected elements and DOM summary
     */
    public InspectResponse inspect(String rawUrl, Integer waitAfterLoadMs, String waitUntil,
                                   Integer maxDepth, boolean includeTextPreview, List<String> filterTags, Boolean blockHeavyResourcesOverride) {
        URI uri = urlSafetyValidator.validate(rawUrl);
        String url = uri.toString();

        RenderProperties.Playwright cfg = properties.getPlaywright();
        int effectiveWaitMs = waitAfterLoadMs != null ? waitAfterLoadMs : cfg.getWaitAfterLoadMs();
        String effectiveWaitUntil = waitUntil != null && !waitUntil.isBlank()
                ? waitUntil.trim().toLowerCase(Locale.ROOT)
                : cfg.getWaitUntil().trim().toLowerCase(Locale.ROOT);
        int effectiveMaxDepth = maxDepth != null ? Math.min(maxDepth, 250) : DEFAULT_MAX_DEPTH;
        boolean blockHeavy = blockHeavyResourcesOverride != null ? blockHeavyResourcesOverride : cfg.isBlockHeavyResources();

        boolean acquired = false;
        try {
            renderSlots.acquire();
            acquired = true;
            return doInspect(url, effectiveWaitUntil, effectiveWaitMs, effectiveMaxDepth,
                    includeTextPreview, filterTags, blockHeavy, cfg);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RenderException("Inspect queue interrupted for URL: " + url, ex);
        } finally {
            if (acquired) {
                renderSlots.release();
            }
        }
    }

    private RenderResponse doRender(String url, String waitUntil, int waitAfterLoadMs, boolean blockHeavy,
                                    RenderProperties.Playwright cfg) {
        long started = System.currentTimeMillis();
        ensureBrowser();

        BrowserContext context = null;
        Page page = null;
        try {
            context = browser.newContext(new Browser.NewContextOptions()
                    .setUserAgent(cfg.getUserAgent())
                    .setIgnoreHTTPSErrors(false));

            if (blockHeavy) {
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

            try {
                page.waitForSelector("h1, [class*='FAQ_'], [class*='faq_']",
                        new Page.WaitForSelectorOptions().setTimeout(Math.min(45000, cfg.getNavigationTimeoutMs())));
            } catch (RuntimeException waitEx) {
                LOG.warn("Optional FAQ/content selector wait timed out for {}: {}", url, waitEx.getMessage());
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

    @SuppressWarnings("unchecked")
    private InspectResponse doInspect(String url, String waitUntil, int waitAfterLoadMs,
                                      int maxDepth, boolean includeTextPreview,
                                      List<String> filterTags, boolean blockHeavy, RenderProperties.Playwright cfg) {
        long started = System.currentTimeMillis();
        ensureBrowser();

        BrowserContext context = null;
        Page page = null;
        try {
            context = browser.newContext(new Browser.NewContextOptions()
                    .setUserAgent(cfg.getUserAgent())
                    .setIgnoreHTTPSErrors(false));

            if (blockHeavy) {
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

            LOG.info("Inspecting URL with Playwright: {} (waitUntil={}, waitAfterLoadMs={}, maxDepth={}, includeText={}, filterTags={})",
                    url, waitUntil, waitAfterLoadMs, maxDepth, includeTextPreview,
                    filterTags != null ? filterTags : "[]");
            page.navigate(url, new Page.NavigateOptions()
                    .setWaitUntil(parseWaitUntil(waitUntil))
                    .setTimeout(cfg.getNavigationTimeoutMs()));

            if (waitAfterLoadMs > 0) {
                page.waitForTimeout(waitAfterLoadMs);
            }

            String title = page.title();

            // Build the filter-tags set for the JS function (lowercased)
            List<String> filterTagsLower = new ArrayList<>();
            if (filterTags != null) {
                for (String tag : filterTags) {
                    if (tag != null && !tag.isBlank()) {
                        filterTagsLower.add(tag.trim().toLowerCase(Locale.ROOT));
                    }
                }
            }

            Object jsResult = page.evaluate("([maxDepth, includeTextPreview, filterTags]) => {"
                    + "  const results = [];"
                    + "  const filterSet = new Set(filterTags.map(t => t.toLowerCase()));"
                    + "  function getXPath(el) {"
                    + "    if (el === document.body) return '/html/body';"
                    + "    let ix = 0;"
                    + "    const siblings = el.parentNode ? el.parentNode.childNodes : [];"
                    + "    for (let i = 0; i < siblings.length; i++) {"
                    + "      const sibling = siblings[i];"
                    + "      if (sibling === el) {"
                    + "        const parentPath = el.parentNode ? getXPath(el.parentNode) : '';"
                    + "        return parentPath + '/' + el.tagName.toLowerCase() + '[' + (ix + 1) + ']';"
                    + "      }"
                    + "      if (sibling.nodeType === 1 && sibling.tagName === el.tagName) ix++;"
                    + "    }"
                    + "    return '';"
                    + "  }"
                    + "  function getCssPath(el) {"
                    + "    if (el === document.body) return 'body';"
                    + "    const parts = [];"
                    + "    let current = el;"
                    + "    while (current && current !== document.documentElement) {"
                    + "      let selector = current.tagName.toLowerCase();"
                    + "      if (current.id) {"
                    + "        selector += '#' + current.id;"
                    + "        parts.unshift(selector);"
                    + "        break;"
                    + "      } else {"
                    + "        let nth = 1;"
                    + "        let sib = current.previousElementSibling;"
                    + "        while (sib) {"
                    + "          if (sib.tagName === current.tagName) nth++;"
                    + "          sib = sib.previousElementSibling;"
                    + "        }"
                    + "        let next = current.nextElementSibling;"
                    + "        let hasSameTagSibling = false;"
                    + "        while (next) {"
                    + "          if (next.tagName === current.tagName) { hasSameTagSibling = true; break; }"
                    + "          next = next.nextElementSibling;"
                    + "        }"
                    + "        if (hasSameTagSibling || nth > 1) {"
                    + "          selector += ':nth-of-type(' + nth + ')';"
                    + "        }"
                    + "        parts.unshift(selector);"
                    + "      }"
                    + "      current = current.parentElement;"
                    + "    }"
                    + "    return parts.join(' > ');"
                    + "  }"
                    + "  function walk(el, depth) {"
                    + "    if (depth > maxDepth) return;"
                    + "    const tagName = el.tagName.toLowerCase();"
                    + "    if (['script', 'style', 'noscript', 'iframe', 'template'].includes(tagName)) return;"
                    + "    if (tagName === 'svg') {"
                    + "      const attrs = {};"
                    + "      for (let i = 0; i < el.attributes.length; i++) {"
                    + "        attrs[el.attributes[i].name] = el.attributes[i].value;"
                    + "      }"
                    + "      const classList = [];"
                    + "      el.classList.forEach(c => classList.push(c));"
                    + "      results.push({"
                    + "        tagName: 'svg',"
                    + "        id: el.id || '',"
                    + "        classes: classList,"
                    + "        xpath: getXPath(el),"
                    + "        cssPath: getCssPath(el),"
                    + "        depth: depth,"
                    + "        childCount: 0,"
                    + "        textPreview: '',"
                    + "        attributes: attrs,"
                    + "        hasChildren: false"
                    + "      });"
                    + "      return;"
                    + "    }"
                    + "    const shouldInclude = filterSet.size === 0 || filterSet.has(tagName);"
                    + "    if (shouldInclude) {"
                    + "      const attrs = {};"
                    + "      for (let i = 0; i < el.attributes.length; i++) {"
                    + "        attrs[el.attributes[i].name] = el.attributes[i].value;"
                    + "      }"
                    + "      const classList = [];"
                    + "      el.classList.forEach(c => classList.push(c));"
                    + "      let textPreview = '';"
                    + "      if (includeTextPreview) {"
                    + "        const raw = (el.textContent || '').trim();"
                    + "        textPreview = raw.length > 150 ? raw.substring(0, 150) : raw;"
                    + "      }"
                    + "      results.push({"
                    + "        tagName: tagName,"
                    + "        id: el.id || '',"
                    + "        classes: classList,"
                    + "        xpath: getXPath(el),"
                    + "        cssPath: getCssPath(el),"
                    + "        depth: depth,"
                    + "        childCount: el.children.length,"
                    + "        textPreview: textPreview,"
                    + "        attributes: attrs,"
                    + "        hasChildren: el.children.length > 0"
                    + "      });"
                    + "    }"
                    + "    for (let i = 0; i < el.children.length; i++) {"
                    + "      walk(el.children[i], depth + 1);"
                    + "    }"
                    + "  }"
                    + "  if (document.body) walk(document.body, 0);"
                    + "  return results;"
                    + "}", List.of(maxDepth, includeTextPreview, filterTagsLower));

            // Parse JS result into ElementInfo list
            List<Map<String, Object>> rawElements = (List<Map<String, Object>>) jsResult;
            List<ElementInfo> elements = new ArrayList<>();
            if (rawElements != null) {
                for (Map<String, Object> raw : rawElements) {
                    elements.add(parseElementInfo(raw));
                }
            }

            // Build DomSummary
            DomSummary summary = buildDomSummary(elements);

            InspectResponse response = new InspectResponse();
            response.setUrl(url);
            response.setTitle(title);
            response.setElements(elements);
            response.setSummary(summary);
            response.setRenderTimeMs(System.currentTimeMillis() - started);
            response.setInspectedAt(Instant.now());
            return response;
        } catch (RuntimeException ex) {
            throw new RenderException("Failed to inspect URL: " + url, ex);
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

    @SuppressWarnings("unchecked")
    private ElementInfo parseElementInfo(Map<String, Object> raw) {
        ElementInfo info = new ElementInfo();
        info.setTagName((String) raw.getOrDefault("tagName", ""));
        info.setId((String) raw.getOrDefault("id", ""));
        info.setClasses(raw.get("classes") instanceof List
                ? (List<String>) raw.get("classes")
                : new ArrayList<>());
        info.setXpath((String) raw.getOrDefault("xpath", ""));
        info.setCssPath((String) raw.getOrDefault("cssPath", ""));
        info.setDepth(raw.get("depth") instanceof Number
                ? ((Number) raw.get("depth")).intValue() : 0);
        info.setChildCount(raw.get("childCount") instanceof Number
                ? ((Number) raw.get("childCount")).intValue() : 0);
        info.setTextPreview((String) raw.getOrDefault("textPreview", ""));
        info.setHasChildren(Boolean.TRUE.equals(raw.get("hasChildren")));

        Map<String, String> attributes = new LinkedHashMap<>();
        Object attrsRaw = raw.get("attributes");
        if (attrsRaw instanceof Map) {
            Map<String, Object> attrsMap = (Map<String, Object>) attrsRaw;
            for (Map.Entry<String, Object> entry : attrsMap.entrySet()) {
                attributes.put(entry.getKey(), entry.getValue() != null ? entry.getValue().toString() : "");
            }
        }
        info.setAttributes(attributes);

        return info;
    }

    private DomSummary buildDomSummary(List<ElementInfo> elements) {
        DomSummary summary = new DomSummary();
        summary.setTotalElements(elements.size());

        TreeSet<String> uniqueClasses = new TreeSet<>();
        TreeSet<String> uniqueIds = new TreeSet<>();
        Map<String, Integer> tagDistribution = new TreeMap<>();

        for (ElementInfo el : elements) {
            if (el.getClasses() != null) {
                uniqueClasses.addAll(el.getClasses());
            }
            if (el.getId() != null && !el.getId().isEmpty()) {
                uniqueIds.add(el.getId());
            }
            tagDistribution.merge(el.getTagName(), 1, Integer::sum);
        }

        summary.setUniqueClasses(new ArrayList<>(uniqueClasses));
        summary.setUniqueIds(new ArrayList<>(uniqueIds));
        summary.setTagDistribution(tagDistribution);
        return summary;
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

