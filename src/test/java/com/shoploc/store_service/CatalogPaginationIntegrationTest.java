package com.shoploc.store_service;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shoploc.store_service.client.UserClient;
import com.shoploc.store_service.controller.StoreController;
import com.shoploc.store_service.dto.PageResponse;
import com.shoploc.store_service.dto.StoreResponse;
import com.shoploc.store_service.entity.Product;
import com.shoploc.store_service.entity.Store;
import com.shoploc.store_service.entity.StoreStatus;
import com.shoploc.store_service.repository.ProductRepository;
import com.shoploc.store_service.repository.StoreRepository;
import com.shoploc.store_service.security.RoleInterceptor;
import com.shoploc.store_service.storage.ImageStorageService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@Transactional
@DisplayName("US 323 - Store & Global Product Catalog Pagination Integration Tests")
class CatalogPaginationIntegrationTest {

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private StoreController storeController;
  @Autowired private StoreRepository storeRepository;
  @Autowired private ProductRepository productRepository;
  @Autowired private CacheManager cacheManager;

  @MockitoBean private UserClient userClient;
  @MockitoBean private ImageStorageService imageStorageService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    productRepository.deleteAll();
    storeRepository.deleteAll();
    if (cacheManager.getCache("stores") != null) {
      cacheManager.getCache("stores").clear();
    }
    if (cacheManager.getCache("products") != null) {
      cacheManager.getCache("products").clear();
    }
  }

  private Store saveStore(String name, String address, String category, StoreStatus status) {
    Store store =
        new Store(name, address, null, category, "FR7630006000011234567890189", UUID.randomUUID());
    store.setStatus(status);
    return storeRepository.save(store);
  }

  @Test
  @DisplayName("GET /v1/stores/page -> paginates 9 by 9 with query, category and sort filters")
  void shouldPaginateStoresWithFiltersAndSort() throws Exception {
    for (int i = 1; i <= 11; i++) {
      String label = String.format("Commerce %02d", i);
      String category = (i % 2 == 0) ? "Mode" : "Alimentation";
      saveStore(label, i + " rue Centrale", category, StoreStatus.ACTIVE);
    }
    saveStore("Commerce Revoque", "99 rue Fermee", "Mode", StoreStatus.REVOKED);

    mockMvc
        .perform(
            get("/v1/stores/page").param("page", "0").param("size", "9").param("sort", "name-asc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(9)))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(9))
        .andExpect(jsonPath("$.totalElements").value(11))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.first").value(true))
        .andExpect(jsonPath("$.last").value(false))
        .andExpect(jsonPath("$.content[0].name").value("Commerce 01"));

    mockMvc
        .perform(
            get("/v1/stores/page").param("page", "1").param("size", "9").param("sort", "name-asc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.last").value(true))
        .andExpect(jsonPath("$.content[0].name").value("Commerce 10"))
        .andExpect(jsonPath("$.content[1].name").value("Commerce 11"));

    mockMvc
        .perform(
            get("/v1/stores/page")
                .param("category", "Mode")
                .param("query", "Centrale")
                .param("sort", "name-desc")
                .param("page", "0")
                .param("size", "9"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(5))
        .andExpect(jsonPath("$.content[0].name").value("Commerce 10"));
  }

  @Test
  @DisplayName("GET /v1/stores/categories -> returns sorted distinct active categories")
  void shouldReturnActiveDistinctCategories() throws Exception {
    saveStore("Boulangerie", "1 rue A", "Alimentation", StoreStatus.ACTIVE);
    saveStore("Boutique Chic", "2 rue B", "Mode", StoreStatus.ACTIVE);
    saveStore("Epicerie", "3 rue C", "Alimentation", StoreStatus.ACTIVE);
    saveStore("Fermé", "4 rue D", "Sport", StoreStatus.REVOKED);

    mockMvc
        .perform(get("/v1/stores/categories"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", contains("Alimentation", "Mode")));
  }

  @Test
  @DisplayName(
      "GET /v1/stores/products/page -> paginates global active store products 9 by 9 with filters and sort")
  void shouldPaginateGlobalCatalogProducts() throws Exception {
    Store activeStoreA =
        saveStore("Boulangerie Paul", "1 rue A", "Alimentation", StoreStatus.ACTIVE);
    Store activeStoreB = saveStore("Librairie Nord", "2 rue B", "Culture", StoreStatus.ACTIVE);
    Store revokedStore = saveStore("Magasin Revoque", "3 rue C", "Mode", StoreStatus.REVOKED);

    for (int i = 1; i <= 6; i++) {
      productRepository.save(
          new Product(
              activeStoreA.getId(),
              "REF-A-" + i,
              "Produit A" + i,
              "Artisanal",
              BigDecimal.valueOf(i * 2L),
              null,
              i == 1 ? 0 : 10));
    }
    for (int i = 1; i <= 5; i++) {
      productRepository.save(
          new Product(
              activeStoreB.getId(),
              "REF-B-" + i,
              "Livre B" + i,
              "Edition poche",
              BigDecimal.valueOf(10 + i),
              null,
              5));
    }
    productRepository.save(
        new Product(
            revokedStore.getId(),
            "REF-REV",
            "Produit Revoque",
            "Ne doit pas apparaitre",
            BigDecimal.valueOf(1),
            null,
            50));

    // Page 0 (9 items) + Page 1 (2 items)
    mockMvc
        .perform(get("/v1/stores/products/page").param("page", "0").param("size", "9"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(9)))
        .andExpect(jsonPath("$.totalElements").value(11))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.first").value(true))
        .andExpect(jsonPath("$.last").value(false))
        .andExpect(jsonPath("$.content[0].storeName").exists());

    mockMvc
        .perform(get("/v1/stores/products/page").param("page", "1").param("size", "9"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.last").value(true));

    // Filter by storeUid + inStockOnly + sort price-desc
    mockMvc
        .perform(
            get("/v1/stores/products/page")
                .param("storeUid", activeStoreA.getUid().toString())
                .param("inStockOnly", "true")
                .param("sort", "price-desc")
                .param("page", "0")
                .param("size", "9"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(5))
        .andExpect(jsonPath("$.content[0].name").value("Produit A6"))
        .andExpect(jsonPath("$.content[0].storeName").value("Boulangerie Paul"));

    // Filter by query matching store name
    mockMvc
        .perform(
            get("/v1/stores/products/page")
                .param("query", "Librairie")
                .param("sort", "price-asc")
                .param("page", "0")
                .param("size", "9"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(5))
        .andExpect(jsonPath("$.content[0].name").value("Livre B1"));
  }

  @Test
  @DisplayName(
      "GET /v1/stores/me/page -> paginates only active stores owned by authenticated merchant and rejects anonymous")
  void shouldPaginateAuthenticatedMerchantActiveStores() throws Exception {
    mockMvc.perform(get("/v1/stores/me/page")).andExpect(status().isUnauthorized());

    UUID merchantUid = UUID.randomUUID();
    UUID otherMerchantUid = UUID.randomUUID();

    for (int i = 1; i <= 17; i++) {
      Store owned =
          new Store(
              String.format("Ma Boutique %02d", i),
              i + " rue Marchande",
              null,
              "Alimentation",
              "FR7630006000011234567890189",
              merchantUid);
      owned.setStatus(StoreStatus.ACTIVE);
      storeRepository.save(owned);
    }
    Store ownedRevoked =
        new Store(
            "Ma Boutique Revoquee",
            "99 rue Fermee",
            null,
            "Mode",
            "FR7630006000011234567890189",
            merchantUid);
    ownedRevoked.setStatus(StoreStatus.REVOKED);
    storeRepository.save(ownedRevoked);

    Store otherStore =
        new Store(
            "Boutique Autre",
            "1 rue Voisine",
            null,
            "Culture",
            "FR7630006000011234567890189",
            otherMerchantUid);
    otherStore.setStatus(StoreStatus.ACTIVE);
    storeRepository.save(otherStore);

    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setAttribute(RoleInterceptor.ATTR_USER_ID, merchantUid);
    request.setAttribute(RoleInterceptor.ATTR_USER_ROLE, "MERCHANT");

    ResponseEntity<PageResponse<StoreResponse>> page0 =
        storeController.getMyStoresPaginated(0, 15, request);
    org.assertj.core.api.Assertions.assertThat(page0.getBody()).isNotNull();
    org.assertj.core.api.Assertions.assertThat(page0.getBody().content()).hasSize(15);
    org.assertj.core.api.Assertions.assertThat(page0.getBody().totalElements()).isEqualTo(17);
    org.assertj.core.api.Assertions.assertThat(page0.getBody().totalPages()).isEqualTo(2);
    org.assertj.core.api.Assertions.assertThat(page0.getBody().first()).isTrue();
    org.assertj.core.api.Assertions.assertThat(page0.getBody().last()).isFalse();

    ResponseEntity<PageResponse<StoreResponse>> page1 =
        storeController.getMyStoresPaginated(1, 15, request);
    org.assertj.core.api.Assertions.assertThat(page1.getBody()).isNotNull();
    org.assertj.core.api.Assertions.assertThat(page1.getBody().content()).hasSize(2);
    org.assertj.core.api.Assertions.assertThat(page1.getBody().last()).isTrue();
  }
}
