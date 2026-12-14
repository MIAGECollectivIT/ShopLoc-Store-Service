package com.shoploc.store_service.controller;

import com.shoploc.store_service.dto.GlobalProductResponse;
import com.shoploc.store_service.dto.PageResponse;
import com.shoploc.store_service.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/v1/stores/products", "/api/v1/stores/products"})
@Tag(
    name = "Global Product Catalog",
    description = "Consultation publique paginée du catalogue global Click & Collect")
public class GlobalProductController {

  private final ProductService productService;

  public GlobalProductController(ProductService productService) {
    this.productService = productService;
  }

  @GetMapping("/page")
  @Operation(
      summary =
          "Récupère le catalogue global paginé des produits des commerces actifs (accès public)")
  public ResponseEntity<PageResponse<GlobalProductResponse>> getGlobalCatalogPage(
      @RequestParam(required = false) UUID storeUid,
      @RequestParam(required = false) String query,
      @RequestParam(defaultValue = "false") boolean inStockOnly,
      @RequestParam(defaultValue = "default") String sort,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "9") int size) {
    return ResponseEntity.ok(
        productService.getGlobalCatalogPage(storeUid, query, inStockOnly, sort, page, size));
  }
}
