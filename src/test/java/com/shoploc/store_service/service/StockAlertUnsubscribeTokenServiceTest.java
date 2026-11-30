package com.shoploc.store_service.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class StockAlertUnsubscribeTokenServiceTest {

  @Test
  @DisplayName("Should generate and validate HMAC token for a given storeUid")
  void shouldGenerateAndValidateToken() {
    StockAlertUnsubscribeTokenService service =
        new StockAlertUnsubscribeTokenService(
            "test-secret-key", "", "https://dev.shop-loc.fr/");
    UUID storeUid = UUID.randomUUID();

    String token = service.generateToken(storeUid);
    assertThat(token).isNotBlank();
    assertThat(service.isValidToken(storeUid, token)).isTrue();
    assertThat(service.isValidToken(UUID.randomUUID(), token)).isFalse();
    assertThat(service.isValidToken(storeUid, token + "x")).isFalse();
    assertThat(service.isValidToken(storeUid, "")).isFalse();

    String url = service.buildUnsubscribeUrl(storeUid);
    assertThat(url)
        .isEqualTo(
            "https://dev.shop-loc.fr/v1/stores/stock-alerts/unsubscribe?storeUid="
                + storeUid
                + "&token="
                + token);
  }
}

