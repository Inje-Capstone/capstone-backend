package com.injecapstone.capstonebackend.shop.domain;

import com.injecapstone.capstonebackend.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "shop_owned_items", uniqueConstraints = {
        @UniqueConstraint(name = "uk_shop_owned_user_item", columnNames = {"user_id", "item_code"}),
        @UniqueConstraint(name = "uk_shop_owned_user_slot", columnNames = {"user_id", "equipped_slot"})
})
public class OwnedShopItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_shop_owned_user"))
    private User user;

    @Column(name = "item_code", nullable = false, updatable = false, length = 40)
    private String itemCode;

    @Column(name = "equipped_slot", length = 16)
    private String equippedSlot;

    public OwnedShopItem(User user, ShopCatalog.Item item) {
        this.user = user;
        this.itemCode = item.code();
    }

    public void equip(ShopCatalog.Item item) {
        if (!itemCode.equals(item.code())) {
            throw new IllegalArgumentException("Item code does not match owned item");
        }
        equippedSlot = item.slot().name();
    }

    public void unequip() {
        equippedSlot = null;
    }
}