package com.injecapstone.capstonebackend.shop.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.point.domain.PointTransaction;
import com.injecapstone.capstonebackend.point.repository.PointTransactionRepository;
import com.injecapstone.capstonebackend.shop.domain.OwnedShopItem;
import com.injecapstone.capstonebackend.shop.domain.ShopCatalog;
import com.injecapstone.capstonebackend.shop.domain.ShopCatalog.Item;
import com.injecapstone.capstonebackend.shop.domain.ShopSlot;
import com.injecapstone.capstonebackend.shop.dto.ShopResponse;
import com.injecapstone.capstonebackend.shop.dto.ShopResponse.Loadout;
import com.injecapstone.capstonebackend.shop.repository.OwnedShopItemRepository;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final OwnedShopItemRepository ownedItems;
    private final PointTransactionRepository points;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public ShopResponse getShop(Long userId) {
        return snapshot(userId, balance(userId));
    }

    @Transactional(readOnly = true)
    public Loadout getLoadout(Long userId) {
        return loadout(ownedItems.findAllByUser_IdAndEquippedSlotIsNotNull(userId));
    }

    @Transactional
    public ShopResponse purchase(Long userId, String itemCode) {
        Item item = requireItem(itemCode);
        User user = lockUser(userId);
        long balance = balance(userId);

        if (ownedItems.findByUser_IdAndItemCode(userId, item.code()).isPresent()) {
            return snapshot(userId, balance);
        }
        if (balance < item.price()) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_POINTS);
        }

        points.save(new PointTransaction(user, -item.price(),
                PointTransaction.SHOP_PURCHASE_PREFIX + item.code(), Instant.now()));
        ownedItems.save(new OwnedShopItem(user, item));
        return snapshot(userId, balance - item.price());
    }

    @Transactional
    public Loadout equip(Long userId, ShopSlot slot, String itemCode) {
        Item item = requireItem(itemCode);
        if (item.slot() != slot) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        lockUser(userId);

        OwnedShopItem selected = ownedItems.findByUser_IdAndItemCode(userId, item.code())
                .orElseThrow(() -> new BusinessException(ErrorCode.SHOP_ITEM_NOT_OWNED));

        if (selected.getEquippedSlot() == null) {
            ownedItems.findByUser_IdAndEquippedSlot(userId, slot.name()).ifPresent(current -> {
                current.unequip();
                ownedItems.flush();
            });
            selected.equip(item);
        }

        return getLoadout(userId);
    }

    @Transactional
    public Loadout unequip(Long userId, ShopSlot slot) {
        lockUser(userId);
        ownedItems.findByUser_IdAndEquippedSlot(userId, slot.name())
                .ifPresent(OwnedShopItem::unequip);
        return getLoadout(userId);
    }

    private ShopResponse snapshot(Long userId, long balance) {
        var owned = ownedItems.findAllByUser_Id(userId);
        Set<String> codes = owned.stream().map(OwnedShopItem::getItemCode).collect(Collectors.toSet());
        Loadout loadout = loadout(owned);
        var products = ShopCatalog.items().stream()
                .map(item -> new ShopResponse.Product(item, codes.contains(item.code()),
                        item.equals(loadout.equipped().get(item.slot()))))
                .toList();
        return new ShopResponse(balance, products, loadout);
    }

    private static Loadout loadout(Iterable<OwnedShopItem> owned) {
        var equipped = new EnumMap<ShopSlot, Item>(ShopSlot.class);
        for (OwnedShopItem row : owned) {
            if (row.getEquippedSlot() != null) {
                ShopCatalog.find(row.getItemCode()).ifPresent(item -> equipped.put(item.slot(), item));
            }
        }
        return new Loadout(Map.copyOf(equipped));
    }

    private long balance(Long userId) {
        Long amount = points.sumAmountByUserId(userId);
        return amount == null ? 0L : amount;
    }

    private User lockUser(Long userId) {
        return users.findByIdForPointUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    private static Item requireItem(String code) {
        return ShopCatalog.find(code)
                .orElseThrow(() -> new BusinessException(ErrorCode.SHOP_ITEM_NOT_FOUND));
    }
}