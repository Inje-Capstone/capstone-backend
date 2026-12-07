package com.injecapstone.capstonebackend.ai.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

class AiProxyPathsTest {

    @Test
    void 프론트가_부르는_경로는_앞의_api_ai만_떼고_넘긴다() {
        assertThat(AiProxyPaths.target("/api/ai/api/games", HttpMethod.GET)).isEqualTo("/api/games");
        assertThat(AiProxyPaths.target("/api/ai/api/games/20260823LGOB/cards", HttpMethod.GET))
                .isEqualTo("/api/games/20260823LGOB/cards");
        assertThat(AiProxyPaths.target("/api/ai/api/glossary/balk", HttpMethod.GET)).isEqualTo("/api/glossary/balk");
        assertThat(AiProxyPaths.target("/api/ai/api/cheer-songs", HttpMethod.GET)).isEqualTo("/api/cheer-songs");
        assertThat(AiProxyPaths.target("/api/ai/api/glossary/%EB%B3%B4%ED%81%AC", HttpMethod.GET))
                .isEqualTo("/api/glossary/%EB%B3%B4%ED%81%AC");
    }

    @Test
    void 정답이_든_백엔드_전용_경로와_실시간_경로는_막는다() {
        assertThat(AiProxyPaths.target("/api/ai/api/backend/quiz/questions/1001", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/backend/onboarding/questions", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/live/LIVE1/stream", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/quiz", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/health", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/gamesx", HttpMethod.GET)).isNull();
    }

    @Test
    void 팀_분석의_GET_경로만_허용한다() {
        assertThat(AiProxyPaths.target("/api/ai/api/teams/LG/analysis", HttpMethod.GET))
                .isEqualTo("/api/teams/LG/analysis");
        assertThat(AiProxyPaths.target("/api/ai/api/teams/%EB%91%90%EC%82%B0/analysis", HttpMethod.GET))
                .isEqualTo("/api/teams/%EB%91%90%EC%82%B0/analysis");
        assertThat(AiProxyPaths.target("/api/ai/api/teams/LG/analysis", HttpMethod.POST)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/teams", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/teams/LG/analysis/detail", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/teams/LG/roster", HttpMethod.GET)).isNull();
    }

    @Test
    void 경로_조작은_거부한다() {
        assertThat(AiProxyPaths.target("/api/ai/api/games/../backend/quiz", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/games/%2e%2e/backend", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/games/%2F..", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/games/%252e%252e", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/games//x", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai/api/games;jsessionid=1", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/ai", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target("/api/aix/api/games", HttpMethod.GET)).isNull();
        assertThat(AiProxyPaths.target(null, HttpMethod.GET)).isNull();
    }

    @Test
    void 쿼리의_제어_문자는_거부한다() {
        assertThat(AiProxyPaths.safeQuery(null)).isTrue();
        assertThat(AiProxyPaths.safeQuery("t=10&level=INTRODUCTORY&category=%EA%B8%B0")).isTrue();
        assertThat(AiProxyPaths.safeQuery("t=1\r\nX-Evil: 1")).isFalse();
    }
}
