package com.injecapstone.capstonebackend.point.controller;

import com.injecapstone.capstonebackend.point.dto.PointBalanceResponse;
import com.injecapstone.capstonebackend.point.dto.PointHistoryResponse;
import com.injecapstone.capstonebackend.point.dto.VideoClickRequest;
import com.injecapstone.capstonebackend.point.dto.VideoClickResponse;
import com.injecapstone.capstonebackend.point.dto.VideoInningRewardStatusResponse;
import com.injecapstone.capstonebackend.point.service.PointService;
import com.injecapstone.capstonebackend.point.service.VideoClickRewardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/users/me/points")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class PointController {

    private final PointService pointService;
    private final VideoClickRewardService videoClickRewardService;

    @Operation(
            summary = "내 보유 포인트 조회",
            description = "로그인한 사용자의 잔액을 조회합니다. 적립·차감 내역이 없으면 0을 반환합니다."
    )
    @GetMapping
    public PointBalanceResponse getMyPoints(@AuthenticationPrincipal Long userId) {
        return new PointBalanceResponse(pointService.getBalance(userId));
    }

    @Operation(
            summary = "내 포인트 내역 조회",
            description = "로그인한 사용자의 적립·차감 내역을 최신순으로 반환합니다. page는 0부터 시작하고 size는 1~100입니다."
    )
    @GetMapping("/history")
    public PointHistoryResponse getMyPointHistory(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        return pointService.getHistory(userId, page, size);
    }

    @Operation(
            summary = "오늘 이닝 시청 보상 현황 조회",
            description = "한국 시간 기준 오늘 적립한 이닝 보상, 일일 한도, 남은 적립 가능 포인트와 다음 초기화 시각을 반환합니다."
    )
    @GetMapping("/video-inning/status")
    public VideoInningRewardStatusResponse getVideoInningRewardStatus(@AuthenticationPrincipal Long userId) {
        return pointService.getVideoInningRewardStatus(userId, Instant.now());
    }

    @Operation(
            summary = "영상 클릭 포인트 적립",
            description = "영상이 있는 경기의 클릭에 대해 한국 시간 기준 계정당 하루 한 번 1포인트를 지급합니다."
    )
    @PostMapping("/video-click")
    public VideoClickResponse rewardVideoClick(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody VideoClickRequest request
    ) {
        return videoClickRewardService.reward(userId, request.gameId());
    }
}
