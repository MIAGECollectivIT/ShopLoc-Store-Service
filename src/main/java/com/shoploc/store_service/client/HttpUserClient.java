package com.shoploc.store_service.client;

import com.shoploc.store_service.exception.UserServiceUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class HttpUserClient implements UserClient {

  private static final Logger log = LoggerFactory.getLogger(HttpUserClient.class);

  private final RestClient restClient;

  public HttpUserClient(
      RestClient.Builder restClientBuilder,
      @Value("${services.users.url:http://users-service:8080}") String usersServiceBaseUrl) {
    this.restClient =
        restClientBuilder
            .baseUrl(usersServiceBaseUrl)
            .requestInterceptor(
                (request, body, execution) -> {
                  String token = resolveCurrentBearerToken();
                  if (token != null
                      && !token.isBlank()
                      && request.getHeaders().getFirst("Authorization") == null) {
                    request.getHeaders().setBearerAuth(token);
                  }
                  return execution.execute(request, body);
                })
            .build();
  }

  private static String resolveCurrentBearerToken() {
    try {
      ServletRequestAttributes attributes =
          (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
      if (attributes != null && attributes.getRequest() != null) {
        HttpServletRequest req = attributes.getRequest();
        Object rawToken = req.getAttribute("rawJwtToken");
        if (rawToken instanceof String s && !s.isBlank()) {
          return s;
        }
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
          return authHeader.substring(7).trim();
        }
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  @Override
  public boolean userExists(UUID userId) {
    if (userId == null) {
      return false;
    }

    try {
      return restClient
          .get()
          .uri("/v1/users/{userId}", userId)
          .retrieve()
          .onStatus(
              status -> status.value() == 404,
              (req, resp) -> {
                // Handled by returning false below
              })
          .toBodilessEntity()
          .getStatusCode()
          .is2xxSuccessful();
    } catch (HttpClientErrorException.NotFound e) {
      return false;
    } catch (HttpClientErrorException e) {
      if (e.getStatusCode().value() == 404) {
        return false;
      }
      log.error("Client error checking user {}: {}", userId, e.getMessage());
      throw new UserServiceUnavailableException(
          "Erreur lors de la vérification de l'utilisateur: " + e.getMessage(), e);
    } catch (HttpServerErrorException | ResourceAccessException e) {
      log.error("Unable to contact users-service: {}", e.getMessage());
      throw new UserServiceUnavailableException(
          "Le service utilisateur est temporairement indisponible", e);
    } catch (Exception e) {
      log.error(
          "Unexpected error contacting users-service for user {}: {}", userId, e.getMessage());
      throw new UserServiceUnavailableException(
          "Erreur lors de la communication avec le service utilisateur", e);
    }
  }

  @Override
  public void linkStoreToUser(UUID userId, UUID storeUid) {
    if (userId == null || storeUid == null) {
      return;
    }
    try {
      restClient
          .post()
          .uri("/v1/users/stores")
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("userId", userId, "storeUid", storeUid))
          .retrieve()
          .toBodilessEntity();
      log.info("Successfully linked store {} to partner {} in users-service", storeUid, userId);
    } catch (Exception e) {
      log.warn(
          "Failed to notify users-service about link between store {} and user {}: {}",
          storeUid,
          userId,
          e.getMessage());
    }
  }

  @Override
  public void unlinkStoreFromUser(UUID userId, UUID storeUid) {
    if (userId == null || storeUid == null) {
      return;
    }
    try {
      restClient
          .delete()
          .uri("/v1/admin/partners/{id}/stores/{storeUid}", userId, storeUid)
          .retrieve()
          .toBodilessEntity();
      log.info(
          "Successfully unlinked store {} from former partner {} in users-service",
          storeUid,
          userId);
    } catch (Exception e) {
      log.warn(
          "Failed to notify users-service about unlinking store {} from user {}: {}",
          storeUid,
          userId,
          e.getMessage());
    }
  }

  @Override
  public Optional<String> getUserEmail(UUID userId) {
    return getUserAlertContact(userId).map(UserAlertContact::email);
  }

  @Override
  public Optional<UserAlertContact> getUserAlertContact(UUID userId) {
    if (userId == null) {
      return Optional.empty();
    }
    try {
      Map<?, ?> resp =
          restClient.get().uri("/v1/users/{userId}", userId).retrieve().body(Map.class);
      if (resp != null && resp.get("email") instanceof String email && !email.isBlank()) {
        boolean stockAlertsEnabled =
            !(resp.get("stockAlertsEnabled") instanceof Boolean enabled) || enabled;
        return Optional.of(new UserAlertContact(email.trim(), stockAlertsEnabled));
      }
    } catch (Exception e) {
      log.warn("Could not retrieve user contact for user {}: {}", userId, e.getMessage());
    }
    return Optional.empty();
  }
}
