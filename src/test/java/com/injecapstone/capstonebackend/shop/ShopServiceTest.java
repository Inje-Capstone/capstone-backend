package com.injecapstone.capstonebackend.shop;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.point.domain.PointTransaction;
import com.injecapstone.capstonebackend.point.dto.PointHistoryResponse;
import com.injecapstone.capstonebackend.point.repository.PointTransactionRepository;
import com.injecapstone.capstonebackend.point.service.PointService;
import com.injecapstone.capstonebackend.shop.domain.ShopSlot;
import com.injecapstone.capstonebackend.shop.service.ShopService;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({ShopService.class, PointService.class})
class ShopServiceTest {

    @Autowired private ShopService shop;
    @Autowired private PointService pointService;
    @Autowired private UserRepository users;
    @Autowired private PointTransactionRepository ledger;
    @Autowired private EntityManager entityManager;

    @Test
    void purchasesOnlyOnceAndRecordsTheDebitInHistory() {
        Long userId = createUser("buyer", 110);

        assertThat(shop.getShop(userId).items()).hasSize(22);
        assertThat(shop.purchase(userId, "lg-uniform").balance()).isEqualTo(10);
        assertThat(shop.purchase(userId, "lg-uniform").balance()).isEqualTo(10);
        assertThat(shop.getLoadout(userId).equipped()).isEmpty();

        assertThatThrownBy(() -> shop.purchase(userId, "lg-hat"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_POINTS));

        assertThat(pointService.getHistory(userId, 0, 20).items())
                .filteredOn(entry -> entry.type() == PointHistoryResponse.Type.SHOP_PURCHASE)
                .singleElement()
                .satisfies(entry -> assertThat(entry.amount()).isEqualTo(-100));

        assertThat(shop.getShop(userId).items())
                .filteredOn(product -> product.owned())
                .singleElement()
                .satisfies(product -> assertThat(product.item().code()).isEqualTo("lg-uniform"));
    }

    @Test
    void persistsIndependentSlotsAndReplacesOnlyTheSelectedSlot() {
        Long userId = createUser("dresser", 300);
        Long otherUserId = createUser("other", 0);

        shop.purchase(userId, "lg-uniform");
        shop.purchase(userId, "lg-hat");
        shop.purchase(userId, "kia-hat");
        shop.purchase(userId, "cheer-towel");

        shop.equip(userId, ShopSlot.UNIFORM, "lg-uniform");
        shop.equip(userId, ShopSlot.HAT, "lg-hat");
        shop.equip(userId, ShopSlot.ACCESSORY, "cheer-towel");
        shop.equip(userId, ShopSlot.HAT, "kia-hat");

        entityManager.flush();
        entityManager.clear();

        var outfit = shop.getLoadout(userId).equipped();
        assertThat(outfit.get(ShopSlot.UNIFORM).code()).isEqualTo("lg-uniform");
        assertThat(outfit.get(ShopSlot.HAT).code()).isEqualTo("kia-hat");
        assertThat(outfit.get(ShopSlot.ACCESSORY).code()).isEqualTo("cheer-towel");

        assertThat(shop.getLoadout(otherUserId).equipped()).isEmpty();
        assertThat(shop.unequip(userId, ShopSlot.HAT).equipped())
                .containsOnlyKeys(ShopSlot.UNIFORM, ShopSlot.ACCESSORY);
    }

    @Test
    void refusesToEquipAnItemInTheWrongSlotOrForANonOwner() {
        Long userId = createUser("no-item", 0);

        assertThatThrownBy(() -> shop.equip(userId, ShopSlot.HAT, "lg-uniform"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));

        assertThatThrownBy(() -> shop.equip(userId, ShopSlot.UNIFORM, "lg-uniform"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.SHOP_ITEM_NOT_OWNED));

        assertThat(shop.getLoadout(userId).equipped()).isEmpty();
    }

    private Long createUser(String nickname, int initialPoints) {
        User user = users.saveAndFlush(
                User.create(nickname + "@example.test", "test-password-hash", nickname)
        );
        if (initialPoints > 0) {
            ledger.save(new PointTransaction(
                    user, initialPoints, "test:credit", Instant.parse("2026-11-29T00:00:00Z")
            ));
        }
        return user.getId();
    }
}