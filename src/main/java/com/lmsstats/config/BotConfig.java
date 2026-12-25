package com.lmsstats.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.telegram.telegrambots.bots.DefaultBotOptions;

import java.net.Authenticator;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.Proxy;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Slf4j
@Configuration
public class BotConfig {

    @Value("${bot.proxy.url:}")
    private String botProxyUrl;

    @Value("${lms.proxy.url:}")
    private String lmsProxyUrl;

    @Bean
    public DefaultBotOptions defaultBotOptions() {
        DefaultBotOptions options = new DefaultBotOptions();

        ParsedProxy parsed = parseProxyUrl(botProxyUrl);
        if (parsed != null) {
            options.setProxyType(parsed.telegramType);
            options.setProxyHost(parsed.host);
            options.setProxyPort(parsed.port);

            if (StringUtils.hasText(parsed.username)) {
                Authenticator.setDefault(new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(
                            parsed.username,
                            parsed.password != null ? parsed.password.toCharArray() : new char[0]
                        );
                    }
                });
                log.info("Telegram proxy enabled: {} {}:{} (with auth)", parsed.telegramType, parsed.host, parsed.port);
            } else {
                log.info("Telegram proxy enabled: {} {}:{}", parsed.telegramType, parsed.host, parsed.port);
            }
        } else {
            log.info("Telegram proxy disabled (direct connection)");
        }

        return options;
    }

    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(15_000);
        requestFactory.setReadTimeout(60_000);

        ParsedProxy parsed = parseProxyUrl(lmsProxyUrl);
        if (parsed != null) {
            requestFactory.setProxy(new Proxy(parsed.javaType, new InetSocketAddress(parsed.host, parsed.port)));
            log.info("LMS API proxy enabled: {} {}:{}", parsed.javaType, parsed.host, parsed.port);
        }

        return new RestTemplate(requestFactory);
    }

    private ParsedProxy parseProxyUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            return null;
        }

        String trimmed = rawUrl.trim();
        if (!trimmed.contains("://")) {
            trimmed = "socks5://" + trimmed;
        }

        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "socks5";
        String host = uri.getHost();
        int port = uri.getPort();

        if (!StringUtils.hasText(host) || port <= 0) {
            throw new IllegalArgumentException(
                "Invalid proxy URL (expected format socks5://[user:pass@]host:port or http://[user:pass@]host:port): "
                    + maskCredentials(rawUrl));
        }

        DefaultBotOptions.ProxyType telegramType;
        Proxy.Type javaType;
        switch (scheme) {
            case "http", "https" -> {
                telegramType = DefaultBotOptions.ProxyType.HTTP;
                javaType = Proxy.Type.HTTP;
            }
            case "socks4", "socks4a" -> {
                telegramType = DefaultBotOptions.ProxyType.SOCKS4;
                javaType = Proxy.Type.SOCKS;
            }
            case "socks", "socks5", "socks5h" -> {
                telegramType = DefaultBotOptions.ProxyType.SOCKS5;
                javaType = Proxy.Type.SOCKS;
            }
            default -> throw new IllegalArgumentException("Unsupported proxy scheme: " + scheme);
        }

        String username = null;
        String password = null;
        String rawUserInfo = uri.getRawUserInfo();
        if (StringUtils.hasText(rawUserInfo)) {
            int colonIdx = rawUserInfo.indexOf(':');
            if (colonIdx >= 0) {
                username = URLDecoder.decode(rawUserInfo.substring(0, colonIdx), StandardCharsets.UTF_8);
                password = URLDecoder.decode(rawUserInfo.substring(colonIdx + 1), StandardCharsets.UTF_8);
            } else {
                username = URLDecoder.decode(rawUserInfo, StandardCharsets.UTF_8);
            }
        }

        return new ParsedProxy(telegramType, javaType, host, port, username, password);
    }

    private String maskCredentials(String rawUrl) {
        return rawUrl.replaceAll("://[^@/]+@", "://***:***@");
    }

    private static final class ParsedProxy {
        final DefaultBotOptions.ProxyType telegramType;
        final Proxy.Type javaType;
        final String host;
        final int port;
        final String username;
        final String password;

        ParsedProxy(DefaultBotOptions.ProxyType telegramType,
                    Proxy.Type javaType,
                    String host,
                    int port,
                    String username,
                    String password) {
            this.telegramType = telegramType;
            this.javaType = javaType;
            this.host = host;
            this.port = port;
            this.username = username;
            this.password = password;
        }
    }
}
