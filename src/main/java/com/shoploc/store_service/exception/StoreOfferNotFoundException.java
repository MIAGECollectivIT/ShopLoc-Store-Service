package com.shoploc.store_service.exception;

import java.util.UUID;

public class StoreOfferNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public StoreOfferNotFoundException(UUID offerUid) {
    super("Offre introuvable pour ce commerce : " + offerUid);
  }
}

