package com.injecapstone.capstonebackend.shop.dto;

import com.injecapstone.capstonebackend.shop.domain.ShopCatalog.Item;
import com.injecapstone.capstonebackend.shop.domain.ShopSlot;

import java.util.List;
import java.util.Map;

public record ShopResponse(long balance, List<Product> items, Loadout loadout) {

    public record Product(Item item, boolean owned, boolean equipped) {
    }

    public record Loadout(Map<ShopSlot, Item> equipped) {
    }
}