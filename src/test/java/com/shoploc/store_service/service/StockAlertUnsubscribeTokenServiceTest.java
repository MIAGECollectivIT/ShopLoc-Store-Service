package com.shoploc.store_service.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StockAlertUnsubscribeTokenServiceTest {

  @Test
  @DisplayName("Should generate and validate HMAC token for a given userId")
  void shouldGenerateAndValidateToken() {
    StockAlertUnsubscribeTokenService service =
        new StockAlertUnsubscribeTokenService("test-secret-key", "", "https://dev.shop-loc.fr/");
    UUID userId = UUID.randomUUID();

    String token = service.generateToken(userId);
    assertThat(token).isNotBlank();
    assertThat(service.isValidToken(userId, token)).isTrue();
    assertThat(service.isValidToken(UUID.randomUUID(), token)).isFalse();
    assertThat(service.isValidToken(userId, token + "x")).isFalse();
    assertThat(service.isValidToken(userId, "")).isFalse();

    String url = service.buildUnsubscribeUrl(userId);
    assertThat(url)
        .isEqualTo(
            "https://dev.shop-loc.fr/v1/users/stock-alerts/unsubscribe?userId="
                + userId
                + "&token="
                + token);
  }
}
