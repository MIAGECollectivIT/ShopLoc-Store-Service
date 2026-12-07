package com.shoploc.store_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shoploc.store_service.dto.StoreOfferRequest;
import com.shoploc.store_service.dto.StoreOfferResponse;
import com.shoploc.store_service.entity.OfferTargetProfile;
import com.shoploc.store_service.entity.OfferType;
import com.shoploc.store_service.entity.Product;
import com.shoploc.store_service.entity.Store;
import com.shoploc.store_service.entity.StoreOffer;
import com.shoploc.store_service.exception.AccessDeniedException;
import com.shoploc.store_service.exception.StoreOfferNotFoundException;
import com.shoploc.store_service.repository.ProductRepository;
import com.shoploc.store_service.repository.StoreOfferRepository;
import com.shoploc.store_service.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StoreOfferServiceTest {

  @Mock private StoreOfferRepository storeOfferRepository;
  @Mock private StoreRepository storeRepository;
  @Mock private ProductRepository productRepository;

  @InjectMocks private StoreOfferService storeOfferService;

  private UUID storeUid;
  private UUID ownerUid;
  private Store store;

  @BeforeEach
  void setUp() {
    storeUid = UUID.randomUUID();
    ownerUid = UUID.randomUUID();
    store = new Store();
    store.setId(42L);
    store.setUid(storeUid);
    store.setOwnerUid(ownerUid);
    store.setName("Boulangerie Test");
  }

  @Test
  @DisplayName(
      "getOffersForStore(includeInactive=false) filters out expired offers and enriches free product")
  void getOffersForStoreFiltersScheduleAndEnrichesFreeProduct() {
    UUID freeProductUid = UUID.randomUUID();
    Instant now = Instant.now();

    StoreOffer validOffer =
        StoreOffer.builder()
            .uid(UUID.randomUUID())
            .storeId(42L)
            .storeUid(storeUid)
            .title("Croissant offert dès 3 articles")
            .offerType(OfferType.FREE_PRODUCT)
            .freeProductUid(freeProductUid)
            .minItemsCount(3)
            .targetProfile(OfferTargetProfile.VFP_ONLY)
            .active(true)
            .startsAt(now.minus(1, ChronoUnit.DAYS))
            .endsAt(now.plus(2, ChronoUnit.DAYS))
            .build();

    StoreOffer expiredOffer =
        StoreOffer.builder()
            .uid(UUID.randomUUID())
            .storeId(42L)
            .storeUid(storeUid)
            .title("Offre expirée")
            .offerType(OfferType.PERCENTAGE_DISCOUNT)
            .discountValue(new BigDecimal("10.00"))
            .active(true)
            .endsAt(now.minus(1, ChronoUnit.HOURS))
            .build();

    Product freeProduct = new Product();
    freeProduct.setUid(freeProductUid);
    freeProduct.setStoreId(42L);
    freeProduct.setName("Croissant Beurre");
    freeProduct.setStockQuantity(12);

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));
    when(storeOfferRepository.findByStoreUidAndActiveTrueOrderByCreatedAtDesc(storeUid))
        .thenReturn(List.of(validOffer, expiredOffer));
    when(productRepository.findByUid(freeProductUid)).thenReturn(Optional.of(freeProduct));

    List<StoreOfferResponse> result =
        storeOfferService.getOffersForStore(storeUid, false, null, null);

    assertThat(result).hasSize(1);
    StoreOfferResponse response = result.get(0);
    assertThat(response.title()).isEqualTo("Croissant offert dès 3 articles");
    assertThat(response.freeProductName()).isEqualTo("Croissant Beurre");
    assertThat(response.freeProductStock()).isEqualTo(12);
    assertThat(response.targetProfile()).isEqualTo(OfferTargetProfile.VFP_ONLY);
  }

  @Test
  @DisplayName("getOffersForStore(includeInactive=true) rejects non-owner")
  void getOffersIncludeInactiveRejectsNonOwner() {
    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));

    assertThatThrownBy(
            () ->
                storeOfferService.getOffersForStore(storeUid, true, UUID.randomUUID(), "MERCHANT"))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @DisplayName("createOffer creates percentage offer for store owner")
  void createPercentageOfferSuccess() {
    StoreOfferRequest request =
        new StoreOfferRequest(
            " -15% dès 25€ ",
            "Valable en Click & Collect",
            OfferType.PERCENTAGE_DISCOUNT,
            new BigDecimal("15.00"),
            null,
            null,
            new BigDecimal("25.00"),
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));
    when(storeOfferRepository.save(any(StoreOffer.class)))
        .thenAnswer(
            inv -> {
              StoreOffer saved = inv.getArgument(0);
              saved.setUid(UUID.randomUUID());
              return saved;
            });

    StoreOfferResponse response =
        storeOfferService.createOffer(storeUid, request, ownerUid, "MERCHANT");

    assertThat(response.title()).isEqualTo("-15% dès 25€");
    assertThat(response.offerType()).isEqualTo(OfferType.PERCENTAGE_DISCOUNT);
    assertThat(response.discountValue()).isEqualByComparingTo("15.00");
    assertThat(response.minCartAmount()).isEqualByComparingTo("25.00");
    assertThat(response.targetProfile()).isEqualTo(OfferTargetProfile.ALL);
    assertThat(response.active()).isTrue();
  }

  @Test
  @DisplayName("createOffer rejects percentage > 100")
  void createOfferRejectsPercentageOver100() {
    StoreOfferRequest request =
        new StoreOfferRequest(
            "Promo invalide",
            null,
            OfferType.PERCENTAGE_DISCOUNT,
            new BigDecimal("120.00"),
            null,
            null,
            null,
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));

    assertThatThrownBy(() -> storeOfferService.createOffer(storeUid, request, ownerUid, "MERCHANT"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("100 %");
  }

  @Test
  @DisplayName("createOffer rejects FREE_PRODUCT belonging to another store")
  void createOfferRejectsForeignFreeProduct() {
    UUID otherProductUid = UUID.randomUUID();
    Product foreignProduct = new Product();
    foreignProduct.setUid(otherProductUid);
    foreignProduct.setStoreId(999L);

    StoreOfferRequest request =
        new StoreOfferRequest(
            "Produit offert",
            null,
            OfferType.FREE_PRODUCT,
            null,
            otherProductUid,
            null,
            null,
            2,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));
    when(productRepository.findByUid(otherProductUid)).thenReturn(Optional.of(foreignProduct));

    assertThatThrownBy(() -> storeOfferService.createOffer(storeUid, request, ownerUid, "MERCHANT"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("même commerce");
  }

  @Test
  @DisplayName("updateOffer throws StoreOfferNotFoundException when offer does not exist")
  void updateOfferNotFoundThrows() {
    UUID unknownOfferUid = UUID.randomUUID();
    StoreOfferRequest request =
        new StoreOfferRequest(
            "Offre",
            null,
            OfferType.FIXED_DISCOUNT,
            new BigDecimal("5.00"),
            null,
            null,
            null,
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));
    when(storeOfferRepository.findByUidAndStoreUid(unknownOfferUid, storeUid))
        .thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                storeOfferService.updateOffer(
                    storeUid, unknownOfferUid, request, ownerUid, "MERCHANT"))
        .isInstanceOf(StoreOfferNotFoundException.class);
  }

  @Test
  @DisplayName("deleteOffer allows ADMIN even if not store owner")
  void deleteOfferAllowsAdmin() {
    UUID offerUid = UUID.randomUUID();
    StoreOffer existing =
        StoreOffer.builder().uid(offerUid).storeId(42L).storeUid(storeUid).build();

    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));
    when(storeOfferRepository.findByUidAndStoreUid(offerUid, storeUid))
        .thenReturn(Optional.of(existing));

    storeOfferService.deleteOffer(storeUid, offerUid, UUID.randomUUID(), "ADMIN");

    verify(storeOfferRepository).delete(existing);
  }

  @Test
  @DisplayName("getOffersForStore returns empty list publicly when store is REVOKED")
  void getOffersForRevokedStoreReturnsEmptyPublicly() {
    store.setStatus(com.shoploc.store_service.entity.StoreStatus.REVOKED);
    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));

    List<StoreOfferResponse> result =
        storeOfferService.getOffersForStore(storeUid, false, null, null);

    assertThat(result).isEmpty();
    org.mockito.Mockito.verifyNoInteractions(storeOfferRepository);
  }

  @Test
  @DisplayName("createOffer throws RevokedStoreException when store is REVOKED")
  void createOfferOnRevokedStoreThrows() {
    store.setStatus(com.shoploc.store_service.entity.StoreStatus.REVOKED);
    when(storeRepository.findByUid(storeUid)).thenReturn(Optional.of(store));

    StoreOfferRequest request =
        new StoreOfferRequest(
            "Promo",
            null,
            OfferType.FIXED_DISCOUNT,
            new BigDecimal("5.00"),
            null,
            null,
            null,
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    assertThatThrownBy(() -> storeOfferService.createOffer(storeUid, request, ownerUid, "MERCHANT"))
        .isInstanceOf(com.shoploc.store_service.exception.RevokedStoreException.class);
  }
}
