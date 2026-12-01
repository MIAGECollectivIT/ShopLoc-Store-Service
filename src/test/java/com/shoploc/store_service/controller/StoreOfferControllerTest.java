package com.shoploc.store_service.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shoploc.store_service.dto.StoreOfferRequest;
import com.shoploc.store_service.dto.StoreOfferResponse;
import com.shoploc.store_service.entity.OfferTargetProfile;
import com.shoploc.store_service.entity.OfferType;
import com.shoploc.store_service.exception.GlobalExceptionHandler;
import com.shoploc.store_service.exception.StoreOfferNotFoundException;
import com.shoploc.store_service.security.JwtValidatorService;
import com.shoploc.store_service.security.RoleInterceptor;
import com.shoploc.store_service.service.StoreOfferService;
import io.jsonwebtoken.Jwts;
import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class StoreOfferControllerTest {

  private static KeyPair testKeyPair;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

  @Mock private StoreOfferService storeOfferService;

  @InjectMocks private StoreOfferController storeOfferController;

  private PrivateKey signingKey;

  @BeforeAll
  static void initKeyPair() throws Exception {
    KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
    kpg.initialize(2048);
    testKeyPair = kpg.generateKeyPair();
  }

  @BeforeEach
  void setUp() {
    JwtValidatorService jwtValidatorService = new JwtValidatorService();
    String publicKeyBase64 =
        Base64.getEncoder().encodeToString(testKeyPair.getPublic().getEncoded());
    ReflectionTestUtils.setField(jwtValidatorService, "publicKeyString", publicKeyBase64);
    jwtValidatorService.init();

    signingKey = testKeyPair.getPrivate();
    RoleInterceptor roleInterceptor = new RoleInterceptor(jwtValidatorService);

    mockMvc =
        MockMvcBuilders.standaloneSetup(storeOfferController)
            .addInterceptors(roleInterceptor)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  private String generateToken(String role, UUID userId) {
    long now = System.currentTimeMillis();
    return Jwts.builder()
        .id(UUID.randomUUID().toString())
        .subject(userId.toString())
        .issuer("shoploc-auth-service")
        .issuedAt(new Date(now))
        .expiration(new Date(now + 3600000))
        .claim("email", "user@shoploc.fr")
        .claim("role", role)
        .claim("userId", userId.toString())
        .signWith(signingKey)
        .compact();
  }

  @Test
  @DisplayName("GET /v1/stores/{storeUid}/offers is publicly accessible")
  void getOffersPublicSuccess() throws Exception {
    UUID storeUid = UUID.randomUUID();
    UUID offerUid = UUID.randomUUID();
    StoreOfferResponse offer =
        new StoreOfferResponse(
            offerUid,
            storeUid,
            "-10% VFP",
            "Pour les clients VFP",
            OfferType.PERCENTAGE_DISCOUNT,
            new BigDecimal("10.00"),
            null,
            null,
            null,
            null,
            null,
            new BigDecimal("20.00"),
            null,
            OfferTargetProfile.VFP_ONLY,
            true,
            null,
            null,
            Instant.now(),
            Instant.now());

    when(storeOfferService.getOffersForStore(storeUid, false, null, null))
        .thenReturn(List.of(offer));

    mockMvc
        .perform(get("/v1/stores/{storeUid}/offers", storeUid))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].uid").value(offerUid.toString()))
        .andExpect(jsonPath("$[0].targetProfile").value("VFP_ONLY"));
  }

  @Test
  @DisplayName("POST /v1/stores/{storeUid}/offers without token -> 401 Unauthorized")
  void createOfferWithoutAuthReturns401() throws Exception {
    UUID storeUid = UUID.randomUUID();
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

    mockMvc
        .perform(
            post("/v1/stores/{storeUid}/offers", storeUid)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("POST /v1/stores/{storeUid}/offers with CLIENT role -> 403 Forbidden")
  void createOfferWithClientRoleReturns403() throws Exception {
    UUID storeUid = UUID.randomUUID();
    String clientToken = generateToken("CLIENT", UUID.randomUUID());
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

    mockMvc
        .perform(
            post("/v1/stores/{storeUid}/offers", storeUid)
                .header("Authorization", "Bearer " + clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("POST /v1/stores/{storeUid}/offers with MERCHANT role -> 201 Created")
  void createOfferWithMerchantRoleReturns201() throws Exception {
    UUID storeUid = UUID.randomUUID();
    UUID merchantId = UUID.randomUUID();
    UUID offerUid = UUID.randomUUID();
    String merchantToken = generateToken("MERCHANT", merchantId);

    StoreOfferRequest request =
        new StoreOfferRequest(
            "-5€ dès 30€",
            "Remise fidélité",
            OfferType.FIXED_DISCOUNT,
            new BigDecimal("5.00"),
            null,
            null,
            new BigDecimal("30.00"),
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null);

    StoreOfferResponse response =
        new StoreOfferResponse(
            offerUid,
            storeUid,
            "-5€ dès 30€",
            "Remise fidélité",
            OfferType.FIXED_DISCOUNT,
            new BigDecimal("5.00"),
            null,
            null,
            null,
            null,
            null,
            new BigDecimal("30.00"),
            null,
            OfferTargetProfile.ALL,
            true,
            null,
            null,
            Instant.now(),
            Instant.now());

    when(storeOfferService.createOffer(
            eq(storeUid), any(StoreOfferRequest.class), eq(merchantId), eq("MERCHANT")))
        .thenReturn(response);

    mockMvc
        .perform(
            post("/v1/stores/{storeUid}/offers", storeUid)
                .header("Authorization", "Bearer " + merchantToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.uid").value(offerUid.toString()))
        .andExpect(jsonPath("$.title").value("-5€ dès 30€"));
  }

  @Test
  @DisplayName("PUT /v1/stores/{storeUid}/offers/{offerUid} -> 404 when offer not found")
  void updateOfferNotFoundReturns404() throws Exception {
    UUID storeUid = UUID.randomUUID();
    UUID offerUid = UUID.randomUUID();
    UUID merchantId = UUID.randomUUID();
    String merchantToken = generateToken("MERCHANT", merchantId);

    StoreOfferRequest request =
        new StoreOfferRequest(
            "Offre maj",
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

    when(storeOfferService.updateOffer(
            eq(storeUid),
            eq(offerUid),
            any(StoreOfferRequest.class),
            eq(merchantId),
            eq("MERCHANT")))
        .thenThrow(new StoreOfferNotFoundException(offerUid));

    mockMvc
        .perform(
            put("/v1/stores/{storeUid}/offers/{offerUid}", storeUid, offerUid)
                .header("Authorization", "Bearer " + merchantToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("DELETE /v1/stores/{storeUid}/offers/{offerUid} with ADMIN role -> 204 No Content")
  void deleteOfferWithAdminReturns204() throws Exception {
    UUID storeUid = UUID.randomUUID();
    UUID offerUid = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    String adminToken = generateToken("ADMIN", adminId);

    doNothing().when(storeOfferService).deleteOffer(storeUid, offerUid, adminId, "ADMIN");

    mockMvc
        .perform(
            delete("/v1/stores/{storeUid}/offers/{offerUid}", storeUid, offerUid)
                .header("Authorization", "Bearer " + adminToken))
        .andExpect(status().isNoContent());
  }
}

