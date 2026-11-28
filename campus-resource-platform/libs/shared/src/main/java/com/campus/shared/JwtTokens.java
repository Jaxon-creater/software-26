package com.campus.shared;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokens {
  private final byte[] secret;
  private final Clock clock;

  public JwtTokens(@Value("${campus.jwt-secret}") String secret, Clock clock) {
    this.secret = secret.getBytes(StandardCharsets.UTF_8);
    this.clock = clock;
    DomainException.check(this.secret.length >= 32, 500, "JWT 密钥至少 32 字节");
  }

  public String issue(Identity identity) {
    try {
      var now = clock.instant();
      var claims =
          new JWTClaimsSet.Builder()
              .issuer("campus-d")
              .audience("campus")
              .subject(Long.toString(identity.id()))
              .claim("version", identity.version())
              .issueTime(Date.from(now))
              .expirationTime(Date.from(now.plus(Duration.ofHours(8))))
              .build();
      var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
      jwt.sign(new MACSigner(secret));
      return jwt.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException("签发令牌失败", e);
    }
  }

  public JWTClaimsSet parse(String token) {
    try {
      var jwt = SignedJWT.parse(token);
      DomainException.check(
          JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
              && jwt.verify(new MACVerifier(secret)),
          401,
          "登录已失效");
      var c = jwt.getJWTClaimsSet();
      DomainException.check(
          "campus-d".equals(c.getIssuer())
              && c.getAudience().contains("campus")
              && c.getExpirationTime() != null
              && c.getExpirationTime().toInstant().isAfter(clock.instant()),
          401,
          "登录已过期");
      return c;
    } catch (DomainException e) {
      throw e;
    } catch (Exception e) {
      throw new DomainException(401, "无效登录令牌");
    }
  }
}
