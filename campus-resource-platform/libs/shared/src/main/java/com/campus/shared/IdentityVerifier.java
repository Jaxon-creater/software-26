package com.campus.shared;

@FunctionalInterface
public interface IdentityVerifier {
  Identity verify(String token);
}
