package com.campus.shared;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
  @Bean
  SecurityFilterChain chain(
      HttpSecurity http,
      ServiceHttp transport,
      ObjectProvider<IdentityVerifier> verifier,
      Environment env)
      throws Exception {
    if (Arrays.asList(env.getActiveProfiles()).contains("prod")) {
      for (String key :
          List.of(
              "campus.jwt-secret",
              "campus.tokens.d",
              "campus.tokens.m1",
              "campus.tokens.m2",
              "campus.tokens.m3"))
        DomainException.check(
            !env.getRequiredProperty(key).contains("development")
                && env.getRequiredProperty(key).length() >= 32,
            500,
            "生产环境必须配置独立强密钥：" + key);
    }
    var filter =
        new OncePerRequestFilter() {
          @Override
          protected void doFilterInternal(
              HttpServletRequest req, HttpServletResponse res, FilterChain chain)
              throws ServletException, IOException {
            String requestId = req.getHeader("X-Request-Id");
            if (requestId == null || !requestId.matches("[A-Za-z0-9_-]{1,80}"))
              requestId = UUID.randomUUID().toString();
            org.slf4j.MDC.put("requestId", requestId);
            res.setHeader("X-Request-Id", requestId);
            try {
              if (req.getRequestURI().startsWith("/internal/")) {
                String name = req.getHeader("X-Service-Name"),
                    supplied = req.getHeader("X-Service-Token");
                DomainException.check(
                    name != null
                        && Set.of("d", "m1", "m2", "m3").contains(name)
                        && supplied != null
                        && MessageDigest.isEqual(
                            transport.token(name).getBytes(StandardCharsets.UTF_8),
                            supplied.getBytes(StandardCharsets.UTF_8)),
                    401,
                    "无效服务凭据");
                SecurityContextHolder.getContext()
                    .setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                            "service:" + name, null, List.of()));
              } else if (req.getHeader("Authorization") != null) {
                String header = req.getHeader("Authorization");
                DomainException.check(header.startsWith("Bearer "), 401, "请使用 Bearer 令牌");
                String token = header.substring(7);
                Identity identity =
                    verifier.getIfAvailable() != null
                        ? verifier.getObject().verify(token)
                        : transport.post(
                            "d", "/internal/auth/verify", Map.of("token", token), Identity.class);
                SecurityContextHolder.getContext()
                    .setAuthentication(
                        new UsernamePasswordAuthenticationToken(identity, null, List.of()));
              }
              chain.doFilter(req, res);
            } catch (DomainException e) {
              res.setStatus(e.status);
              res.setContentType("application/json;charset=UTF-8");
              res.getWriter()
                  .write(
                      "{\"message\":\"登录验证失败或依赖服务不可用，请重新登录后重试\",\"requestId\":\""
                          + requestId
                          + "\"}");
            } finally {
              org.slf4j.MDC.remove("requestId");
              SecurityContextHolder.clearContext();
            }
          }
        };
    http.csrf(c -> c.disable())
        .cors(
            c ->
                c.configurationSource(
                    req -> {
                      var cors = new CorsConfiguration();
                      cors.setAllowedOrigins(
                          Arrays.asList(
                              env.getProperty(
                                      "campus.cors", "http://localhost:5173,http://127.0.0.1:5173")
                                  .split(",")));
                      cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
                      cors.setAllowedHeaders(
                          List.of("Authorization", "Content-Type", "X-Request-Id"));
                      return cors;
                    }))
        .sessionManagement(c -> c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            c ->
                c.requestMatchers("/health", "/version", "/actuator/health", "/api/auth/login")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            c ->
                c.authenticationEntryPoint(
                    (req, res, e) -> {
                      res.setStatus(401);
                      res.setContentType("application/json;charset=UTF-8");
                      res.getWriter().write("{\"message\":\"请先登录\"}");
                    }))
        .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
