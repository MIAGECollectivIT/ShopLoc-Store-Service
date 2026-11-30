package com.shoploc.store_service.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Generates and verifies stateless HMAC-SHA256 tokens for one-click stock-alert email
 * unsubscription links.
 */
@Service
public class StockAlertUnsubscribeTokenService {

  private static final String HMAC_ALGORITHM = "HmacSHA256";

  private final byte[] secretKeyBytes;
  private final String publicBaseUrl;

  public StockAlertUnsubscribeTokenService(
      @Value("${app.stock-alerts.unsubscribe-secret:}") String explicitSecret,
      @Value("${spring.datasource.password:}") String datasourcePassword,
      @Value("${app.public-base-url:https://shop-loc.fr}") String publicBaseUrl) {
    this.secretKeyBytes = resolveSecretKey(explicitSecret, datasourcePassword);
    this.publicBaseUrl = normalizeBaseUrl(publicBaseUrl);
  }

  public String generateToken(UUID storeUid) {
    if (storeUid == null) {
      throw new IllegalArgumentException("storeUid must not be null");
    }
    try {
      Mac mac = Mac.getInstance(HMAC_ALGORITHM);
      mac.init(new SecretKeySpec(secretKeyBytes, HMAC_ALGORITHM));
      byte[] digest = mac.doFinal(storeUid.toString().getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Failed to compute stock alert unsubscribe HMAC", ex);
    }
  }

  public boolean isValidToken(UUID storeUid, String token) {
    if (storeUid == null || token == null || token.isBlank()) {
      return false;
    }
    String expected = generateToken(storeUid);
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), token.trim().getBytes(StandardCharsets.UTF_8));
  }

  public String buildUnsubscribeUrl(UUID storeUid) {
    return publicBaseUrl
        + "/v1/stores/stock-alerts/unsubscribe?storeUid="
        + storeUid
        + "&token="
        + generateToken(storeUid);
  }

  public String getPublicBaseUrl() {
    return publicBaseUrl;
  }

  private static byte[] resolveSecretKey(String explicitSecret, String datasourcePassword) {
    if (explicitSecret != null && !explicitSecret.isBlank()) {
      return sha256(explicitSecret.getBytes(StandardCharsets.UTF_8));
    }
    if (datasourcePassword != null && !datasourcePassword.isBlank()) {
      return sha256(
          (datasourcePassword + ":shoploc-stock-alert-unsubscribe")
              .getBytes(StandardCharsets.UTF_8));
    }
    byte[] randomKey = new byte[32];
    new SecureRandom().nextBytes(randomKey);
    return randomKey;
  }

  private static byte[] sha256(byte[] input) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(input);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
    }
  }

  private static String normalizeBaseUrl(String baseUrl) {
    if (baseUrl == null || baseUrl.isBlank()) {
      return "https://shop-loc.fr";
    }
    String trimmed = baseUrl.trim();
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return trimmed;
  }
}

