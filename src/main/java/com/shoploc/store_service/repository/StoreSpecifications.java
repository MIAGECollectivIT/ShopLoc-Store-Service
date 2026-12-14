package com.shoploc.store_service.repository;

import com.shoploc.store_service.entity.Store;
import com.shoploc.store_service.entity.StoreStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

public final class StoreSpecifications {

  private StoreSpecifications() {}

  public static Specification<Store> withFilters(String query, List<String> categories) {
    return withFilters(query, categories, StoreStatus.ACTIVE, null);
  }

  public static Specification<Store> withFilters(
      String query, List<String> categories, StoreStatus status) {
    return withFilters(query, categories, status, null);
  }

  public static Specification<Store> withFilters(
      String query, List<String> categories, StoreStatus status, UUID ownerUid) {
    return (root, cq, cb) -> {
      List<Predicate> predicates = new ArrayList<>();

      if (status != null) {
        predicates.add(cb.equal(root.get("status"), status));
      }

      if (ownerUid != null) {
        predicates.add(cb.equal(root.get("ownerUid"), ownerUid));
      }

      if (query != null && !query.isBlank()) {
        String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        Predicate nameMatches = cb.like(cb.lower(root.get("name")), pattern);
        Predicate addressMatches = cb.like(cb.lower(cb.coalesce(root.get("address"), "")), pattern);
        predicates.add(cb.or(nameMatches, addressMatches));
      }

      if (categories != null && !categories.isEmpty()) {
        List<String> cleanedCategories =
            categories.stream()
                .filter(c -> c != null && !c.isBlank())
                .flatMap(c -> java.util.Arrays.stream(c.split(",")))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList();

        if (!cleanedCategories.isEmpty()) {
          predicates.add(cb.lower(root.get("category")).in(cleanedCategories));
        }
      }

      return cb.and(predicates.toArray(new Predicate[0]));
    };
  }
}
