package com.shoploc.store_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shoploc.store_service.entity.Store;
import com.shoploc.store_service.service.StockAlertUnsubscribeTokenService;
import com.shoploc.store_service.service.StoreService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class StoreControllerUnsubscribeTest {

  @Mock private StoreService storeService;

  @Test
  void shouldUnsubscribeWithValidTokenAndRejectInvalidToken() {
    StockAlertUnsubscribeTokenService tokenService =
        new StockAlertUnsubscribeTokenService("secret", "", "https://shop-loc.fr");
    StoreController controller = new StoreController(storeService, tokenService);

    UUID storeUid = UUID.randomUUID();
    String validToken = tokenService.generateToken(storeUid);

    Store store = new Store();
    store.setName("Boulangerie <Paul>");
    store.setStockAlertsEnabled(false);
    when(storeService.unsubscribeStockAlerts(storeUid)).thenReturn(store);

    ResponseEntity<String> okResponse = controller.unsubscribeStockAlerts(storeUid, validToken);
    assertThat(okResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(okResponse.getBody()).contains("Désabonnement confirmé");
    assertThat(okResponse.getBody()).contains("Boulangerie &lt;Paul&gt;");
    verify(storeService).unsubscribeStockAlerts(storeUid);

    ResponseEntity<String> badResponse = controller.unsubscribeStockAlerts(storeUid, "bad-token");
    assertThat(badResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(badResponse.getBody()).contains("Lien invalide");
    verify(storeService, never()).unsubscribeStockAlerts(UUID.randomUUID());
  }
}

