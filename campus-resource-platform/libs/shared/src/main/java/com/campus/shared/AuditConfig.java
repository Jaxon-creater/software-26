package com.campus.shared;

import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;

/** 成功写操作统一留痕，只记录动作/路径/操作者，绝不采集密码或完整请求体。 */
@Configuration
public class AuditConfig implements WebMvcConfigurer {
  private final Outbox outbox;

  public AuditConfig(Outbox outbox) {
    this.outbox = outbox;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(
        new HandlerInterceptor() {
          @Override
          public void afterCompletion(
              HttpServletRequest req, HttpServletResponse res, Object handler, Exception error) {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (req.getRequestURI().startsWith("/api/")
                && Set.of("POST", "PUT", "DELETE").contains(req.getMethod())
                && res.getStatus() < 300
                && authentication != null
                && authentication.getPrincipal() instanceof Identity user) {
              try {
                outbox.audit(
                    "http-" + UUID.randomUUID(),
                    "HTTP_" + req.getMethod(),
                    req.getRequestURI(),
                    req.getMethod() + " " + req.getRequestURI() + " status=" + res.getStatus(),
                    user.id());
              } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(AuditConfig.class)
                    .error("Audit enqueue failed for {}", req.getRequestURI(), e);
              }
            }
          }
        });
  }
}
