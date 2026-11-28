package com.campus.shared;

public class DomainException extends RuntimeException {
  public final int status;

  public DomainException(int status, String message) {
    super(message);
    this.status = status;
  }

  public static void check(boolean condition, int status, String message) {
    if (!condition) throw new DomainException(status, message);
  }
}
