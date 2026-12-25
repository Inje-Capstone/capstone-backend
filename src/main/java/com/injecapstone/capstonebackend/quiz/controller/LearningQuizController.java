package com.injecapstone.capstonebackend.quiz.controller;

import com.injecapstone.capstonebackend.quiz.dto.QuizAnswerRequest;
import com.injecapstone.capstonebackend.quiz.dto.QuizAnswerResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptDetailResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptSummaryResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizQuestionResponse;
import com.injecapstone.capstonebackend.quiz.dto.ViewedRulesRequest;
import com.injecapstone.capstonebackend.quiz.dto.ViewedRulesResponse;
import com.injecapstone.capstonebackend.quiz.service.LearningQuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class LearningQuizController {

    private final LearningQuizService learningQuizService;

    @Operation(
            summary = "학습용 퀴즈 문제 조회",
            description = """
                    한국 시간 기준 오늘 또는 선택 기간의 문항을 조회합니다.
                    시작일과 종료일을 포함해 최대 7일을 조회할 수 있습니다.
                    viewedOnly=true면 날짜별로 시청 기록에 저장된 용어에서만 최대 5문항을 냅니다.
                    시청 기록 기반 조회에서 본 용어가 없으면 빈 목록을 반환합니다.
                    응답에는 정답을 포함하지 않습니다.
                    """
    )
    @GetMapping("/questions")
    public ResponseEntity<List<QuizQuestionResponse>> getQuestions(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(name = "viewedOnly", defaultValue = "false") boolean viewedOnly
    ) {
        return ResponseEntity.ok(
                learningQuizService.getQuestions(userId, startDate, endDate, viewedOnly)
        );
    }

    @Operation(
            summary = "시청 기록 저장 (오늘 본 룰)",
            description = """
                    영상 시청 종료 또는 화면 이탈 시 경기 ID와 영상 재생 위치를 초 단위로 전달합니다.
                    해당 시점까지 나온 설명 카드의 용어를 오늘 본 용어에 추가하고 전체 목록을 반환합니다.
                    """
    )
    @PostMapping("/viewed-rules")
    public ResponseEntity<ViewedRulesResponse> recordViewed(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody ViewedRulesRequest request
    ) {
        return ResponseEntity.ok(learningQuizService.recordViewed(userId, request));
    }

    @Operation(summary = "오늘 본 용어 조회")
    @GetMapping("/viewed-rules")
    public ResponseEntity<ViewedRulesResponse> getViewedRules(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(learningQuizService.getViewedRules(userId));
    }

    @Operation(
            summary = "학습용 퀴즈 답안 채점 및 기록 저장",
            description = "답안을 채점하고 로그인한 사용자의 풀이 기록을 저장합니다."
    )
    @PostMapping("/questions/{questionId}/answers")
    public ResponseEntity<QuizAnswerResponse> grade(
            @AuthenticationPrincipal Long userId,
            @PathVariable("questionId") int questionId,
            @Valid @RequestBody QuizAnswerRequest request
    ) {
        return ResponseEntity.ok(
                learningQuizService.grade(userId, questionId, request.optionId())
        );
    }

    @Operation(
            summary = "내 퀴즈 풀이 기록 조회",
            description = """
                    조건에 맞는 본인의 풀이 기록을 최신순으로 10건 조회합니다.
                    correct로 정답 또는 오답을 선택할 수 있습니다.
                    startDate와 endDate는 yyyy-MM-dd 형식이며 각각 생략할 수 있습니다.
                    한국 시간 기준 시작일과 종료일을 포함해 submittedAt으로 조회합니다.
                    조건을 생략하면 전체 기간의 최근 기록을 반환합니다.
                    """
    )
    @GetMapping("/attempts")
    public ResponseEntity<List<QuizAttemptResponse>> getMyAttempts(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "correct", required = false) Boolean correct,
            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(
                learningQuizService.getMyAttempts(userId, correct, startDate, endDate)
        );
    }

    @Operation(
            summary = "내 퀴즈 풀이 요약 조회",
            description = """
                    지정한 기간의 풀이 수, 정답 수, 오답 수, 정답률(%)을 반환합니다.
                    startDate와 endDate는 yyyy-MM-dd 형식이며 각각 생략할 수 있습니다.
                    한국 시간 기준 시작일과 종료일을 포함해 submittedAt으로 조회합니다.
                    둘 다 생략하면 전체 기간의 통계를 반환합니다.
                    """
    )
    @GetMapping("/attempts/summary")
    public ResponseEntity<QuizAttemptSummaryResponse> getMyAttemptSummary(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(
                learningQuizService.getMyAttemptSummary(userId, startDate, endDate)
        );
    }

    @Operation(
            summary = "내 퀴즈 풀이 기록 상세 조회",
            description = """
                    본인의 풀이 기록과 문제 내용, 선택지, 정답 및 해설을 조회합니다.
                    문제와 해설은 현재 등록된 내용을 기준으로 반환합니다.
                    존재하지 않거나 다른 사용자의 기록이면 404를 반환합니다.
                    풀이 기록에 해당하는 문제를 찾을 수 없으면 404(QUIZ_QUESTION_NOT_FOUND)를 반환합니다.
                    """
    )
    @GetMapping("/attempts/{attemptId}")
    public ResponseEntity<QuizAttemptDetailResponse> getMyAttempt(
            @AuthenticationPrincipal Long userId,
            @PathVariable("attemptId") Long attemptId
    ) {
        return ResponseEntity.of(
                learningQuizService.getMyAttempt(userId, attemptId)
        );
    }
}