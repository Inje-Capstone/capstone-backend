package com.injecapstone.capstonebackend.shop.domain;

import com.injecapstone.capstonebackend.user.domain.SupportedTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class ShopCatalog {

    public record Item(String code, String name, ShopSlot slot, SupportedTeam team, int price) {
    }

    private static final List<Item> ITEMS = createItems();

    private static final Map<String, Item> BY_CODE = ITEMS.stream()
            .collect(Collectors.toUnmodifiableMap(Item::code, Function.identity()));

    private ShopCatalog() {
    }

    public static List<Item> items() {
        return ITEMS;
    }

    public static Optional<Item> find(String code) {
        return Optional.ofNullable(code == null ? null : BY_CODE.get(code));
    }

    private static List<Item> createItems() {
        List<Item> items = new ArrayList<>();

        for (SupportedTeam team : SupportedTeam.values()) {
            if (team == SupportedTeam.NONE) {
                continue;
            }

            String key = team.name().toLowerCase(Locale.ROOT);
            items.add(new Item(key + "-uniform", team.getDisplayName() + " 유니폼",
                    ShopSlot.UNIFORM, team, 100));
            items.add(new Item(key + "-hat", team.getDisplayName() + " 모자",
                    ShopSlot.HAT, team, 50));
        }

        items.add(new Item("cheer-towel", "응원 타월", ShopSlot.ACCESSORY, null, 30));
        items.add(new Item("baseball-glove", "야구 글러브", ShopSlot.ACCESSORY, null, 30));

        return List.copyOf(items);
    }
}