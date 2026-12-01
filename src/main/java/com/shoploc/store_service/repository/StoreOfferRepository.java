package com.shoploc.store_service.repository;

import com.shoploc.store_service.entity.StoreOffer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StoreOfferRepository extends JpaRepository<StoreOffer, Long> {

  List<StoreOffer> findByStoreUidOrderByCreatedAtDesc(UUID storeUid);

  List<StoreOffer> findByStoreUidAndActiveTrueOrderByCreatedAtDesc(UUID storeUid);

  Optional<StoreOffer> findByUidAndStoreUid(UUID uid, UUID storeUid);
}

