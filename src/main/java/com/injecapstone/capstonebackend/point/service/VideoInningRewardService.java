package com.injecapstone.capstonebackend.point.service;

import com.injecapstone.capstonebackend.ai.client.AiClient;
import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.point.dto.VideoInningRewardRequest;
import com.injecapstone.capstonebackend.point.dto.VideoInningRewardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class VideoInningRewardService {

    private final AiClient aiClient;
    private final PointService pointService;

    public VideoInningRewardResponse reward(Long userId, VideoInningRewardRequest request) {
        Instant requestedAt = Instant.now();
        if (request.ranges().stream().anyMatch(range -> range.start() >= range.end())
                || !aiClient.hasGameVideo(request.gameId())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        var ranges = request.ranges().stream()
                .map(range -> new AiClient.WatchRange(range.start(), range.end()))
                .toList();
        var innings = aiClient.watchedInnings(request.gameId(), ranges);
        int awardedPoints = pointService.awardVideoInnings(userId, request.gameId(), innings, requestedAt);
        return new VideoInningRewardResponse(awardedPoints, pointService.getBalance(userId));
    }
}