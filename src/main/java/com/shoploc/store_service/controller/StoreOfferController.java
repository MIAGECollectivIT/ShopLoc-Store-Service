package com.shoploc.store_service.controller;

import com.shoploc.store_service.dto.StoreOfferRequest;
import com.shoploc.store_service.dto.StoreOfferResponse;
import com.shoploc.store_service.security.RequiresRole;
import com.shoploc.store_service.security.RoleInterceptor;
import com.shoploc.store_service.service.StoreOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/v1/stores/{storeUid}/offers", "/api/v1/stores/{storeUid}/offers"})
@RequiredArgsConstructor
@Tag(name = "Store Offers", description = "Gestion des offres promotionnelles Click & Collect")
public class StoreOfferController {

  private final StoreOfferService storeOfferService;

  @GetMapping
  @Operation(
      summary = "Liste les offres d'un commerce (offres actives par défaut, toutes pour le gérant)")
  public ResponseEntity<List<StoreOfferResponse>> getOffers(
      @PathVariable UUID storeUid,
      @RequestParam(defaultValue = "false") boolean includeInactive,
      HttpServletRequest servletRequest) {
    UUID callerId = extractAuthenticatedUserId(servletRequest);
    String callerRole = extractAuthenticatedUserRole(servletRequest);
    return ResponseEntity.ok(
        storeOfferService.getOffersForStore(storeUid, includeInactive, callerId, callerRole));
  }

  @PostMapping
  @RequiresRole({"MERCHANT", "ADMIN"})
  @Operation(summary = "Crée une offre promotionnelle pour un commerce")
  public ResponseEntity<StoreOfferResponse> createOffer(
      @PathVariable UUID storeUid,
      @Valid @RequestBody StoreOfferRequest request,
      HttpServletRequest servletRequest) {
    UUID callerId = extractAuthenticatedUserId(servletRequest);
    String callerRole = extractAuthenticatedUserRole(servletRequest);
    StoreOfferResponse created =
        storeOfferService.createOffer(storeUid, request, callerId, callerRole);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @PutMapping("/{offerUid}")
  @RequiresRole({"MERCHANT", "ADMIN"})
  @Operation(summary = "Met à jour une offre promotionnelle existante")
  public ResponseEntity<StoreOfferResponse> updateOffer(
      @PathVariable UUID storeUid,
      @PathVariable UUID offerUid,
      @Valid @RequestBody StoreOfferRequest request,
      HttpServletRequest servletRequest) {
    UUID callerId = extractAuthenticatedUserId(servletRequest);
    String callerRole = extractAuthenticatedUserRole(servletRequest);
    return ResponseEntity.ok(
        storeOfferService.updateOffer(storeUid, offerUid, request, callerId, callerRole));
  }

  @DeleteMapping("/{offerUid}")
  @RequiresRole({"MERCHANT", "ADMIN"})
  @Operation(summary = "Supprime une offre promotionnelle")
  public ResponseEntity<Void> deleteOffer(
      @PathVariable UUID storeUid,
      @PathVariable UUID offerUid,
      HttpServletRequest servletRequest) {
    UUID callerId = extractAuthenticatedUserId(servletRequest);
    String callerRole = extractAuthenticatedUserRole(servletRequest);
    storeOfferService.deleteOffer(storeUid, offerUid, callerId, callerRole);
    return ResponseEntity.noContent().build();
  }

  private UUID extractAuthenticatedUserId(HttpServletRequest servletRequest) {
    if (servletRequest == null) {
      return null;
    }
    Object userIdObj = servletRequest.getAttribute(RoleInterceptor.ATTR_USER_ID);
    if (userIdObj instanceof UUID uuid) {
      return uuid;
    }
    if (userIdObj instanceof String str && !str.isBlank()) {
      try {
        return UUID.fromString(str.trim());
      } catch (IllegalArgumentException ignored) {
        return null;
      }
    }
    return null;
  }

  private String extractAuthenticatedUserRole(HttpServletRequest servletRequest) {
    return servletRequest != null
        ? (String) servletRequest.getAttribute(RoleInterceptor.ATTR_USER_ROLE)
        : null;
  }
}

