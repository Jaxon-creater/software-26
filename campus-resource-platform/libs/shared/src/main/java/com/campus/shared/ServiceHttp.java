package com.campus.shared;

import java.time.Duration;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class ServiceHttp {
  private final Environment env;
  private final RestClient client;

  public ServiceHttp(Environment env) {
    this.env = env;
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(3));
    factory.setReadTimeout(Duration.ofSeconds(5));
    client = RestClient.builder().requestFactory(factory).build();
  }

  public String name() {
    return env.getRequiredProperty("campus.name");
  }

  public String token(String name) {
    return env.getRequiredProperty("campus.tokens." + name);
  }

  public <T> T get(String target, String path, Class<T> type) {
    return exchange(target, "GET", path, null, type);
  }

  public <T> T post(String target, String path, Object body, Class<T> type) {
    return exchange(target, "POST", path, body, type);
  }

  public <T> T exchange(String target, String method, String path, Object body, Class<T> type) {
    try {
      var spec =
          client
              .method(org.springframework.http.HttpMethod.valueOf(method))
              .uri(env.getRequiredProperty("campus.urls." + target) + path)
              .header("X-Service-Name", name())
              .header("X-Service-Token", token(name()))
              .header(
                  "X-Request-Id",
                  Optional.ofNullable(org.slf4j.MDC.get("requestId"))
                      .orElse(UUID.randomUUID().toString()));
      if (body != null) spec.contentType(MediaType.APPLICATION_JSON).body(body);
      return spec.retrieve().body(type);
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() == 401) throw new DomainException(401, "登录已失效或服务凭据错误");
      if (e.getStatusCode().value() == 409) throw new DomainException(409, "资源已被占用或状态冲突，请刷新后重试");
      if (e.getStatusCode().value() == 403) throw new DomainException(403, "服务拒绝此操作");
      throw new DomainException(503, "依赖服务暂不可用，请稍后重试");
    } catch (org.springframework.web.client.RestClientException e) {
      throw new DomainException(503, "依赖服务连接失败，请稍后重试");
    }
  }

  public void notify(long userId, String key, String title, String message) {
    post(
        "d",
        "/internal/notifications",
        Map.of("userId", userId, "key", key, "title", title, "message", message),
        Map.class);
  }

  public void audit(String action, String objectId, String detail, long actor) {
    post(
        "d",
        "/internal/audits",
        Map.of("actorId", actor, "action", action, "objectId", objectId, "detail", detail),
        Map.class);
  }
}
