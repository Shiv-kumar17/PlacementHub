package com.placementhub.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * The SESSION cookie's security attributes, fixed in code.
 *
 * <p>Why not only {@code server.servlet.session.cookie.*} in application.yml? Spring Boot
 * applies those properties only when running with an embedded server. In a WAR deployment
 * (and in MockMvc tests) it copies the servlet container's defaults instead, which can mean
 * no HttpOnly and no SameSite. A login cookie readable by JavaScript is an XSS-to-account-
 * takeover risk, so these settings must not depend on how the app is deployed.
 */
@Configuration(proxyBeanMethods = false)
public class SessionCookieConfig {

    public static final String COOKIE_NAME = "SESSION";

    @Bean
    CookieSerializer cookieSerializer(@Value("${server.servlet.session.cookie.secure:true}") boolean secure) {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName(COOKIE_NAME);
        serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true);   // not readable from JavaScript
        serializer.setSameSite("Lax");           // not sent on cross-site POSTs (CSRF defence in depth)
        serializer.setUseSecureCookie(secure);   // HTTPS-only outside local dev
        return serializer;
    }
}
