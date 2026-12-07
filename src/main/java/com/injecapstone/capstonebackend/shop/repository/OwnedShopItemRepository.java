package com.injecapstone.capstonebackend.shop.repository;

import com.injecapstone.capstonebackend.shop.domain.OwnedShopItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OwnedShopItemRepository extends JpaRepository<OwnedShopItem, Long> {

    List<OwnedShopItem> findAllByUser_Id(Long userId);

    List<OwnedShopItem> findAllByUser_IdAndEquippedSlotIsNotNull(Long userId);

    Optional<OwnedShopItem> findByUser_IdAndItemCode(Long userId, String itemCode);

    Optional<OwnedShopItem> findByUser_IdAndEquippedSlot(Long userId, String equippedSlot);
}