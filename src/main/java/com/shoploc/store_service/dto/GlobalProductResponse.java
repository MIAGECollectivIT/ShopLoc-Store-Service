package com.shoploc.store_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Global Click & Collect product DTO enriched with store identity for paginated catalog views. */
public class GlobalProductResponse extends ProductResponse {

  private String storeName;
  private String storeAddress;

  public GlobalProductResponse() {
    super();
  }

  public GlobalProductResponse(
      UUID uid,
      UUID storeUid,
      String storeName,
      String storeAddress,
      String reference,
      String name,
      String description,
      BigDecimal price,
      String imageUrl,
      Integer stockQuantity,
      Integer alertThreshold,
      Instant createdAt,
      Instant updatedAt) {
    super(
        uid,
        storeUid,
        reference,
        name,
        description,
        price,
        imageUrl,
        stockQuantity,
        alertThreshold,
        stockQuantity != null && stockQuantity > 0,
        createdAt,
        updatedAt);
    this.storeName = storeName;
    this.storeAddress = storeAddress;
  }

  public String getStoreName() {
    return storeName;
  }

  public void setStoreName(String storeName) {
    this.storeName = storeName;
  }

  public String getStoreAddress() {
    return storeAddress;
  }

  public void setStoreAddress(String storeAddress) {
    this.storeAddress = storeAddress;
  }
}
