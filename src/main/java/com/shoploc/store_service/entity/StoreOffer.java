package com.shoploc.store_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Promotional offer configured by a merchant for Click & Collect orders (SLE-61). */
@Entity
@Table(name = "store_offers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@SuppressWarnings("PMD.TooManyFields")
public class StoreOffer {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "uid", nullable = false, unique = true, updatable = false)
  private UUID uid;

  @Column(name = "store_id", nullable = false)
  private Long storeId;

  @Column(name = "store_uid", nullable = false)
  private UUID storeUid;

  @Column(nullable = false, length = 150)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(name = "offer_type", nullable = false, length = 32)
  private OfferType offerType;

  @Column(name = "discount_value", precision = 10, scale = 2)
  private BigDecimal discountValue;

  @Column(name = "free_product_uid")
  private UUID freeProductUid;

  @Column(name = "target_product_uid")
  private UUID targetProductUid;

  @Column(name = "min_cart_amount", precision = 10, scale = 2)
  private BigDecimal minCartAmount;

  @Column(name = "min_items_count")
  private Integer minItemsCount;

  @Enumerated(EnumType.STRING)
  @Column(name = "target_profile", nullable = false, length = 24)
  @Builder.Default
  private OfferTargetProfile targetProfile = OfferTargetProfile.ALL;

  @Column(nullable = false)
  @Builder.Default
  private boolean active = true;

  @Column(name = "starts_at")
  private Instant startsAt;

  @Column(name = "ends_at")
  private Instant endsAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    if (uid == null) {
      uid = UUID.randomUUID();
    }
    if (targetProfile == null) {
      targetProfile = OfferTargetProfile.ALL;
    }
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }
}

