package com.shoploc.store_service.dto;

import com.shoploc.store_service.entity.OfferTargetProfile;
import com.shoploc.store_service.entity.OfferType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoreOfferRequest(
    @NotBlank(message = "Offer title is mandatory") @Size(max = 150) String title,
    @Size(max = 1000) String description,
    @NotNull(message = "Offer type is mandatory") OfferType offerType,
    @DecimalMin(value = "0.01", message = "Discount value must be strictly positive")
        BigDecimal discountValue,
    UUID freeProductUid,
    UUID targetProductUid,
    @DecimalMin(value = "0.00", message = "Minimum cart amount cannot be negative")
        BigDecimal minCartAmount,
    @Min(value = 1, message = "Minimum items count must be at least 1") Integer minItemsCount,
    OfferTargetProfile targetProfile,
    Boolean active,
    Instant startsAt,
    Instant endsAt) {}

