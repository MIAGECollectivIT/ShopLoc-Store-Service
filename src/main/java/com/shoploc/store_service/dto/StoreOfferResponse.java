package com.shoploc.store_service.dto;

import com.shoploc.store_service.entity.OfferTargetProfile;
import com.shoploc.store_service.entity.OfferType;
import com.shoploc.store_service.entity.StoreOffer;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoreOfferResponse(
    UUID uid,
    UUID storeUid,
    String title,
    String description,
    OfferType offerType,
    BigDecimal discountValue,
    UUID freeProductUid,
    String freeProductName,
    Integer freeProductStock,
    UUID targetProductUid,
    String targetProductName,
    BigDecimal minCartAmount,
    Integer minItemsCount,
    OfferTargetProfile targetProfile,
    boolean active,
    Instant startsAt,
    Instant endsAt,
    Instant createdAt,
    Instant updatedAt) {

  public static StoreOfferResponse fromEntity(
      StoreOffer offer,
      String freeProductName,
      Integer freeProductStock,
      String targetProductName) {
    return new StoreOfferResponse(
        offer.getUid(),
        offer.getStoreUid(),
        offer.getTitle(),
        offer.getDescription(),
        offer.getOfferType(),
        offer.getDiscountValue(),
        offer.getFreeProductUid(),
        freeProductName,
        freeProductStock,
        offer.getTargetProductUid(),
        targetProductName,
        offer.getMinCartAmount(),
        offer.getMinItemsCount(),
        offer.getTargetProfile(),
        offer.isActive(),
        offer.getStartsAt(),
        offer.getEndsAt(),
        offer.getCreatedAt(),
        offer.getUpdatedAt());
  }
}

