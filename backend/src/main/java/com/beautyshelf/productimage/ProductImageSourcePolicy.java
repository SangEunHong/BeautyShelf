package com.beautyshelf.productimage;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ProductImageSourcePolicy {

    private static final Set<String> BLOCKED_COLLECTIONS = Set.of("blog", "cafe", "news", "community");

    private final Set<String> trustedDomains;
    private final Set<String> blockedDomains;
    private final Set<String> blockedSourceSignals;

    public ProductImageSourcePolicy(
        @Value("${app.kakao.image-search-trusted-domains:oliveyoung.co.kr,amoremall.com}") String trustedDomains,
        @Value("${app.kakao.image-search-blocked-domains:blog.naver.com,cafe.naver.com,post.naver.com,tistory.com,cafe.daum.net,news.daum.net,n.news.naver.com,wkorea.com,vogue.co.kr,elle.co.kr,cosmopolitan.co.kr,marieclairekorea.com,allurekorea.com,gqkorea.co.kr}") String blockedDomains,
        @Value("${app.kakao.image-search-blocked-sources:네이버블로그,네이버카페,네이버포스트,티스토리,다음카페,디시인사이드,더쿠,인스티즈,뽐뿌,클리앙,wkorea,wkorea매거진,vogue,voguekorea,elle,ellekorea,cosmopolitan,cosmopolitankorea,marieclaire,marieclairekorea,allure,allurekorea,gq,gqkorea,뉴스,연예,패션화보,매거진}") String blockedSourceSignals
    ) {
        this.trustedDomains = parseValues(trustedDomains, true);
        this.blockedDomains = parseValues(blockedDomains, true);
        this.blockedSourceSignals = parseValues(blockedSourceSignals, false);
    }

    public boolean isBlocked(KakaoImageSearchDocument document) {
        if (BLOCKED_COLLECTIONS.contains(normalize(document.collection()))) {
            return true;
        }
        String siteName = normalize(document.displaySiteName());
        if (blockedSourceSignals.stream().anyMatch(signal -> matchesSourceSignal(siteName, signal))) {
            return true;
        }
        String sourceHost = hostOf(document.docUrl());
        return blockedDomains.stream().anyMatch(domain -> matchesDomain(sourceHost, domain));
    }

    public boolean isTrusted(KakaoImageSearchDocument document, String imageUrl) {
        String sourceHost = hostOf(document.docUrl());
        String imageHost = hostOf(imageUrl);
        return trustedDomains.stream().anyMatch(domain ->
            matchesDomain(sourceHost, domain) || matchesDomain(imageHost, domain)
        );
    }

    public boolean hasOfficialOrCommerceSignal(KakaoImageSearchDocument document) {
        String siteName = normalize(document.displaySiteName());
        String docUrl = document.docUrl() == null ? "" : document.docUrl().toLowerCase(Locale.ROOT);
        return siteName.contains("공식")
            || siteName.contains("official")
            || siteName.contains("공식몰")
            || siteName.contains("온라인몰")
            || siteName.contains("쇼핑몰")
            || siteName.contains("스토어")
            || siteName.contains("올리브영")
            || siteName.contains("shop")
            || siteName.contains("store")
            || docUrl.contains("/product")
            || docUrl.contains("/products")
            || docUrl.contains("/item")
            || docUrl.contains("/goods");
    }

    private boolean matchesSourceSignal(String siteName, String signal) {
        if (!StringUtils.hasText(siteName) || !StringUtils.hasText(signal)) {
            return false;
        }
        return siteName.equals(signal) || siteName.startsWith(signal) || (signal.length() >= 6 && siteName.contains(signal));
    }

    private Set<String> parseValues(String values, boolean domainValues) {
        Set<String> parsed = new LinkedHashSet<>();
        if (!StringUtils.hasText(values)) {
            return parsed;
        }
        for (String value : values.split(",")) {
            String normalized = domainValues
                ? value.trim().toLowerCase(Locale.ROOT)
                : normalize(value);
            if (StringUtils.hasText(normalized)) {
                parsed.add(normalized);
            }
        }
        return Set.copyOf(parsed);
    }

    private String hostOf(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        try {
            URI uri = URI.create(value.trim());
            return uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            return "";
        }
    }

    private boolean matchesDomain(String host, String domain) {
        return StringUtils.hasText(host) && (host.equals(domain) || host.endsWith("." + domain));
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[\\s._-]+", "");
    }
}
