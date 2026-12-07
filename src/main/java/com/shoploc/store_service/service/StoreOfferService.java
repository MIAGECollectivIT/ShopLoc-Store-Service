package com.shoploc.store_service.service;

import com.shoploc.store_service.dto.StoreOfferRequest;
import com.shoploc.store_service.dto.StoreOfferResponse;
import com.shoploc.store_service.entity.OfferTargetProfile;
import com.shoploc.store_service.entity.OfferType;
import com.shoploc.store_service.entity.Product;
import com.shoploc.store_service.entity.Store;
import com.shoploc.store_service.entity.StoreOffer;
import com.shoploc.store_service.exception.AccessDeniedException;
import com.shoploc.store_service.exception.ProductNotFoundException;
import com.shoploc.store_service.exception.RevokedStoreException;
import com.shoploc.store_service.exception.StoreNotFoundException;
import com.shoploc.store_service.exception.StoreOfferNotFoundException;
import com.shoploc.store_service.repository.ProductRepository;
import com.shoploc.store_service.repository.StoreOfferRepository;
import com.shoploc.store_service.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Service managing merchant promotional offers for Click & Collect (SLE-61). */
@Service
@RequiredArgsConstructor
@SuppressWarnings({"PMD.ExcessiveImports", "PMD.LawOfDemeter"})
public class StoreOfferService {

  private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

  private final StoreOfferRepository storeOfferRepository;
  private final StoreRepository storeRepository;
  private final ProductRepository productRepository;

  @Transactional(readOnly = true)
  public List<StoreOfferResponse> getOffersForStore(UUID storeUid, boolean includeInactive) {
    return getOffersForStore(storeUid, includeInactive, null, "ADMIN");
  }

  @Transactional(readOnly = true)
  public List<StoreOfferResponse> getOffersForStore(
      UUID storeUid, boolean includeInactive, UUID callerId, String callerRole) {
    Store store = findStoreOrThrow(storeUid);
    if (includeInactive) {
      validateOwnership(store, callerId, callerRole);
    } else if (store.isRevoked()) {
      return List.of();
    }
    List<StoreOffer> offers =
        includeInactive
            ? storeOfferRepository.findByStoreUidOrderByCreatedAtDesc(storeUid)
            : storeOfferRepository.findByStoreUidAndActiveTrueOrderByCreatedAtDesc(storeUid);

    Instant now = Instant.now();
    return offers.stream()
        .filter(offer -> includeInactive || isWithinSchedule(offer, now))
        .map(this::toResponse)
        .toList();
  }

  @Transactional
  public StoreOfferResponse createOffer(
      UUID storeUid, StoreOfferRequest request, UUID callerId, String callerRole) {
    Store store = findStoreOrThrow(storeUid);
    if (store.isRevoked()) {
      throw new RevokedStoreException(storeUid.toString());
    }
    validateOwnership(store, callerId, callerRole);
    validateRequest(request, store);

    StoreOffer offer =
        StoreOffer.builder()
            .storeId(store.getId())
            .storeUid(store.getUid())
            .title(request.title().trim())
            .description(trimToNull(request.description()))
            .offerType(request.offerType())
            .discountValue(resolveDiscountValue(request))
            .freeProductUid(
                request.offerType() == OfferType.FREE_PRODUCT ? request.freeProductUid() : null)
            .targetProductUid(
                request.offerType() == OfferType.FREE_PRODUCT ? null : request.targetProductUid())
            .minCartAmount(request.minCartAmount())
            .minItemsCount(request.minItemsCount())
            .targetProfile(
                request.targetProfile() != null ? request.targetProfile() : OfferTargetProfile.ALL)
            .active(request.active() == null || request.active())
            .startsAt(request.startsAt())
            .endsAt(request.endsAt())
            .build();

    StoreOffer saved = storeOfferRepository.save(offer);
    return toResponse(saved);
  }

  @Transactional
  public StoreOfferResponse updateOffer(
      UUID storeUid, UUID offerUid, StoreOfferRequest request, UUID callerId, String callerRole) {
    Store store = findStoreOrThrow(storeUid);
    if (store.isRevoked()) {
      throw new RevokedStoreException(storeUid.toString());
    }
    validateOwnership(store, callerId, callerRole);
    validateRequest(request, store);

    StoreOffer offer = findOfferOrThrow(storeUid, offerUid);
    offer.setTitle(request.title().trim());
    offer.setDescription(trimToNull(request.description()));
    offer.setOfferType(request.offerType());
    offer.setDiscountValue(resolveDiscountValue(request));
    offer.setFreeProductUid(
        request.offerType() == OfferType.FREE_PRODUCT ? request.freeProductUid() : null);
    offer.setTargetProductUid(
        request.offerType() == OfferType.FREE_PRODUCT ? null : request.targetProductUid());
    offer.setMinCartAmount(request.minCartAmount());
    offer.setMinItemsCount(request.minItemsCount());
    offer.setTargetProfile(
        request.targetProfile() != null ? request.targetProfile() : OfferTargetProfile.ALL);
    if (request.active() != null) {
      offer.setActive(request.active());
    }
    offer.setStartsAt(request.startsAt());
    offer.setEndsAt(request.endsAt());

    StoreOffer saved = storeOfferRepository.save(offer);
    return toResponse(saved);
  }

  @Transactional
  public void deleteOffer(UUID storeUid, UUID offerUid, UUID callerId, String callerRole) {
    Store store = findStoreOrThrow(storeUid);
    if (store.isRevoked()) {
      throw new RevokedStoreException(storeUid.toString());
    }
    validateOwnership(store, callerId, callerRole);
    StoreOffer offer = findOfferOrThrow(storeUid, offerUid);
    storeOfferRepository.delete(offer);
  }

  private StoreOfferResponse toResponse(StoreOffer offer) {
    String freeProductName = null;
    Integer freeProductStock = null;
    if (offer.getFreeProductUid() != null) {
      Product product = productRepository.findByUid(offer.getFreeProductUid()).orElse(null);
      if (product != null) {
        freeProductName = product.getName();
        freeProductStock = product.getStockQuantity();
      }
    }
    String targetProductName = null;
    if (offer.getTargetProductUid() != null) {
      Product targetProduct = productRepository.findByUid(offer.getTargetProductUid()).orElse(null);
      if (targetProduct != null) {
        targetProductName = targetProduct.getName();
      }
    }
    return StoreOfferResponse.fromEntity(
        offer, freeProductName, freeProductStock, targetProductName);
  }

  private void validateRequest(StoreOfferRequest request, Store store) {
    if (request.startsAt() != null
        && request.endsAt() != null
        && request.endsAt().isBefore(request.startsAt())) {
      throw new IllegalArgumentException(
          "La date de fin doit être postérieure à la date de début.");
    }
    if (request.offerType() == OfferType.FREE_PRODUCT) {
      if (request.freeProductUid() == null) {
        throw new IllegalArgumentException(
            "Un produit offert doit être sélectionné pour ce type d'offre.");
      }
      Product product =
          productRepository
              .findByUid(request.freeProductUid())
              .orElseThrow(() -> new ProductNotFoundException(request.freeProductUid().toString()));
      if (!store.getId().equals(product.getStoreId())) {
        throw new IllegalArgumentException("Le produit offert doit appartenir au même commerce.");
      }
      return;
    }
    if (request.discountValue() == null
        || request.discountValue().compareTo(BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException("La valeur de la remise doit être strictement positive.");
    }
    if (request.offerType() == OfferType.PERCENTAGE_DISCOUNT
        && request.discountValue().compareTo(ONE_HUNDRED) > 0) {
      throw new IllegalArgumentException("Le pourcentage de remise ne peut pas dépasser 100 %.");
    }
    if (request.targetProductUid() != null) {
      Product targetProduct =
          productRepository
              .findByUid(request.targetProductUid())
              .orElseThrow(
                  () -> new ProductNotFoundException(request.targetProductUid().toString()));
      if (!store.getId().equals(targetProduct.getStoreId())) {
        throw new IllegalArgumentException(
            "Le produit ciblé par la remise doit appartenir au même commerce.");
      }
    }
  }

  private BigDecimal resolveDiscountValue(StoreOfferRequest request) {
    return request.offerType() == OfferType.FREE_PRODUCT ? null : request.discountValue();
  }

  private boolean isWithinSchedule(StoreOffer offer, Instant now) {
    if (offer.getStartsAt() != null && now.isBefore(offer.getStartsAt())) {
      return false;
    }
    return offer.getEndsAt() == null || !now.isAfter(offer.getEndsAt());
  }

  private Store findStoreOrThrow(UUID storeUid) {
    return storeRepository
        .findByUid(storeUid)
        .orElseThrow(() -> new StoreNotFoundException(storeUid));
  }

  private StoreOffer findOfferOrThrow(UUID storeUid, UUID offerUid) {
    return storeOfferRepository
        .findByUidAndStoreUid(offerUid, storeUid)
        .orElseThrow(() -> new StoreOfferNotFoundException(offerUid));
  }

  private void validateOwnership(Store store, UUID callerId, String callerRole) {
    if ("ADMIN".equalsIgnoreCase(callerRole)) {
      return;
    }
    if (callerId == null || !callerId.equals(store.getOwnerUid())) {
      throw new AccessDeniedException(
          "Accès refusé : vous n'êtes pas le commerçant gestionnaire de ce commerce");
    }
  }

  private String trimToNull(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}
