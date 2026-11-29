package com.injecapstone.capstonebackend.shop.controller;

import com.injecapstone.capstonebackend.shop.domain.ShopSlot;
import com.injecapstone.capstonebackend.shop.dto.ShopResponse;
import com.injecapstone.capstonebackend.shop.dto.ShopResponse.Loadout;
import com.injecapstone.capstonebackend.shop.service.ShopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shop")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class ShopController {

    private final ShopService shop;

    public record EquipRequest(@NotBlank @Size(max = 40) String itemCode) {
    }

    @GetMapping
    @Operation(summary = "상점 상품·보유 상태·포인트 잔액 조회")
    public ShopResponse list(@AuthenticationPrincipal Long userId) {
        return shop.getShop(userId);
    }

    @PostMapping("/items/{code}/purchase")
    @Operation(summary = "캐릭터 아이템 포인트 구매")
    public ShopResponse purchase(
            @AuthenticationPrincipal Long userId,
            @PathVariable("code") String code
    ) {
        return shop.purchase(userId, code);
    }

    @GetMapping("/loadout")
    @Operation(summary = "캐릭터 착용 상태 조회")
    public Loadout getLoadout(@AuthenticationPrincipal Long userId) {
        return shop.getLoadout(userId);
    }

    @PutMapping("/loadout/{slot}")
    @Operation(summary = "보유한 캐릭터 아이템 착용")
    public Loadout equip(
            @AuthenticationPrincipal Long userId,
            @PathVariable("slot") ShopSlot slot,
            @Valid @RequestBody EquipRequest request
    ) {
        return shop.equip(userId, slot, request.itemCode());
    }

    @DeleteMapping("/loadout/{slot}")
    @Operation(summary = "캐릭터 아이템 착용 해제")
    public Loadout unequip(
            @AuthenticationPrincipal Long userId,
            @PathVariable("slot") ShopSlot slot
    ) {
        return shop.unequip(userId, slot);
    }
}