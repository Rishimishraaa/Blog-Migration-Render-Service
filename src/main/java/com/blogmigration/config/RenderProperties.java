package com.blogmigration.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "render")
public class RenderProperties {

    private Playwright playwright = new Playwright();
    private Security security = new Security();

    public Playwright getPlaywright() {
        return playwright;
    }

    public void setPlaywright(Playwright playwright) {
        this.playwright = playwright;
    }

    public Security getSecurity() {
        return security;
    }

    public void setSecurity(Security security) {
        this.security = security;
    }

    public static class Playwright {
        private boolean headless = true;
        private int navigationTimeoutMs = 90000;
        private int waitAfterLoadMs = 3000;
        private String waitUntil = "domcontentloaded";
        private boolean blockHeavyResources = true;
        private int maxConcurrentRenders = 4;
        private String userAgent =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 AEMBlogMigrationRender/1.0";

        public boolean isHeadless() {
            return headless;
        }

        public void setHeadless(boolean headless) {
            this.headless = headless;
        }

        public int getNavigationTimeoutMs() {
            return navigationTimeoutMs;
        }

        public void setNavigationTimeoutMs(int navigationTimeoutMs) {
            this.navigationTimeoutMs = navigationTimeoutMs;
        }

        public int getWaitAfterLoadMs() {
            return waitAfterLoadMs;
        }

        public void setWaitAfterLoadMs(int waitAfterLoadMs) {
            this.waitAfterLoadMs = waitAfterLoadMs;
        }

        public String getWaitUntil() {
            return waitUntil;
        }

        public void setWaitUntil(String waitUntil) {
            this.waitUntil = waitUntil;
        }

        public String getUserAgent() {
            return userAgent;
        }

        public void setUserAgent(String userAgent) {
            this.userAgent = userAgent;
        }

        public boolean isBlockHeavyResources() {
            return blockHeavyResources;
        }

        public void setBlockHeavyResources(boolean blockHeavyResources) {
            this.blockHeavyResources = blockHeavyResources;
        }

        public int getMaxConcurrentRenders() {
            return maxConcurrentRenders;
        }

        public void setMaxConcurrentRenders(int maxConcurrentRenders) {
            this.maxConcurrentRenders = maxConcurrentRenders;
        }
    }

    public static class Security {
        /** When true, blocks localhost and private-network targets (SSRF protection). */
        private boolean blockPrivateNetworks = true;

        public boolean isBlockPrivateNetworks() {
            return blockPrivateNetworks;
        }

        public void setBlockPrivateNetworks(boolean blockPrivateNetworks) {
            this.blockPrivateNetworks = blockPrivateNetworks;
        }
    }
}
