package com.injecapstone.capstonebackend.quiz.service;

import com.injecapstone.capstonebackend.ai.client.AiClient;
import com.injecapstone.capstonebackend.ai.dto.AiOption;
import com.injecapstone.capstonebackend.ai.dto.AiQuizQuestion;
import com.injecapstone.capstonebackend.ai.dto.AiQuizQuestionDetail;
import com.injecapstone.capstonebackend.ai.dto.AiTodayRules;
import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.quiz.domain.QuizAttempt;
import com.injecapstone.capstonebackend.quiz.domain.ViewedTerm;
import com.injecapstone.capstonebackend.quiz.dto.QuizAnswerResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptDetailResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizAttemptSummaryResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizQuestionResponse;
import com.injecapstone.capstonebackend.quiz.dto.QuizQuestionResponse.Option;
import com.injecapstone.capstonebackend.quiz.dto.ViewedRulesRequest;
import com.injecapstone.capstonebackend.quiz.dto.ViewedRulesResponse;
import com.injecapstone.capstonebackend.quiz.repository.QuizAttemptRepository;
import com.injecapstone.capstonebackend.quiz.repository.ViewedTermRepository;
import com.injecapstone.capstonebackend.user.domain.LearningLevel;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class LearningQuizService {

    private static final int ATTEMPT_COUNT = 10;
    private static final int DAILY_QUESTION_COUNT = 5;
    private static final int MAX_QUESTION_RANGE_DAYS = 7;

    private static final ZoneId SEOUL = QuizAttempt.DISPLAY_ZONE;
    private static final Pattern TERM_ID = Pattern.compile("[a-z0-9_]{1,64}");

    private final UserRepository userRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final AiClient aiClient;
    private final ViewedTermRepository viewedTermRepository;
    private final TransactionTemplate transactions;

    private static final List<QuizQuestionResponse> QUESTIONS = List.of(
            new QuizQuestionResponse(
                    1,
                    "주자가 안타나 상대 팀의 실책 없이 다음 베이스로 뛰어가 안전하게 도달하는 플레이는?",
                    List.of(
                            new Option(1, "도루"),
                            new Option(2, "병살"),
                            new Option(3, "희생번트")
                    )
            )
    );

    private static final Map<Integer, Integer> CORRECT_OPTION_IDS = Map.of(1, 1);

    private static final Map<Integer, String> EXPLANATIONS = Map.of(
            1,
            "정답은 도루예요. 주자가 안타나 상대 수비의 실책 없이 "
                    + "다음 베이스로 뛰어가 안전하게 도달하는 플레이를 말해요."
    );

    public List<QuizQuestionResponse> getQuestions(Long userId) {
        return getQuestions(userId, null, null);
    }

    public List<QuizQuestionResponse> getQuestions(Long userId, LocalDate startDate, LocalDate endDate) {
        return getQuestions(userId, startDate, endDate, false);
    }

    public List<QuizQuestionResponse> getQuestions(
            Long userId,
            LocalDate startDate,
            LocalDate endDate,
            boolean viewedOnly
    ) {
        LocalDate today = LocalDate.now(SEOUL);
        LocalDate first = startDate == null ? (endDate == null ? today : endDate) : startDate;
        LocalDate last = endDate == null ? first : endDate;
        validateDate(first);
        validateDate(last);

        if (first.isAfter(last) || last.isAfter(today) || !last.isBefore(first.plusDays(MAX_QUESTION_RANGE_DAYS))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        if (!aiClient.enabled()) {
            return viewedOnly ? List.of() : QUESTIONS;
        }

        Map<Integer, QuizQuestionResponse> questions = new LinkedHashMap<>();
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            String seed = userId + "-" + date;
            List<AiQuizQuestion> dailyQuestions = viewedOnly
                    ? aiClient.quizQuestions(DAILY_QUESTION_COUNT, seed, viewedTermRepository.findTermIds(userId, date))
                    : aiClient.quizQuestions(DAILY_QUESTION_COUNT, seed);

            for (AiQuizQuestion question : dailyQuestions) {
                questions.putIfAbsent(question.questionId(), toResponse(question));
            }
        }
        return List.copyOf(questions.values());
    }

    public ViewedRulesResponse recordViewed(Long userId, ViewedRulesRequest request) {
        if (!aiClient.enabled()) {
            throw new BusinessException(ErrorCode.AI_SERVICE_UNAVAILABLE);
        }

        LocalDate today = LocalDate.now(SEOUL);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String level = user.getLearningLevel() == null
                ? LearningLevel.INTRODUCTORY.name()
                : user.getLearningLevel().name();

        AiTodayRules rules = aiClient.todayRules(request.gameId(), request.t(), level)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));

        // AI 응답을 받은 뒤 사용자 행을 잠그고 새 용어를 한 트랜잭션에서 저장한다.
        return transactions.execute(status -> {
            User lockedUser = userRepository.findByIdForUpdate(userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

            Set<String> seen = new LinkedHashSet<>(viewedTermRepository.findTermIds(userId, today));
            for (String termId : rules.termIds()) {
                if (termId != null && TERM_ID.matcher(termId).matches() && seen.add(termId)) {
                    viewedTermRepository.save(ViewedTerm.create(lockedUser, termId, request.gameId(), today));
                }
            }
            return new ViewedRulesResponse(today, List.copyOf(seen));
        });
    }

    public ViewedRulesResponse getViewedRules(Long userId) {
        LocalDate today = LocalDate.now(SEOUL);
        return new ViewedRulesResponse(today, viewedTermRepository.findTermIds(userId, today));
    }

    // AI 문항 조회(HTTP)를 DB 트랜잭션 밖에서 하려고 메서드 트랜잭션을 두지 않는다.
    // 쓰기는 풀이 기록 저장 한 번뿐이라 save()의 트랜잭션으로 충분하다.
    public QuizAnswerResponse grade(
            Long userId,
            int questionId,
            int optionId
    ) {
        GradedQuestion question = findQuestion(questionId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.INVALID_INPUT)
                );

        boolean validOption = question.options().stream()
                .anyMatch(option -> option.optionId() == optionId);

        if (!validOption) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.USER_NOT_FOUND)
                );

        int correctOptionId = question.correctOptionId();
        boolean correct = optionId == correctOptionId;
        String explanation = question.explanation();

        QuizAttempt savedAttempt = quizAttemptRepository.save(
                QuizAttempt.create(user, questionId, optionId, correct)
        );

        return new QuizAnswerResponse(
                questionId,
                correct,
                correctOptionId,
                explanation,
                savedAttempt.getId()
        );
    }

    @Transactional(readOnly = true)
    public List<QuizAttemptResponse> getMyAttempts(
            Long userId,
            Boolean correct,
            LocalDate startDate,
            LocalDate endDate
    ) {
        AttemptDateRange range = resolveAttemptDateRange(startDate, endDate);

        return quizAttemptRepository.findMyAttempts(
                        userId,
                        correct,
                        range.startAt(),
                        range.endAt(),
                        PageRequest.of(0, ATTEMPT_COUNT)
                )
                .stream()
                .map(QuizAttemptResponse::from)
                .toList();
    }

    private static AttemptDateRange resolveAttemptDateRange(
            LocalDate startDate,
            LocalDate endDate
    ) {
        validateDate(startDate);
        validateDate(endDate);

        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        // QuizAttempt는 JVM 기본 시간대로 저장하지만 기간 선택은 한국 날짜를 사용한다.
        ZoneId submissionZone = ZoneId.systemDefault();
        return new AttemptDateRange(
                startDate == null ? null : LocalDateTime.ofInstant(
                        startDate.atStartOfDay(SEOUL).toInstant(), submissionZone
                ),
                endDate == null ? null : LocalDateTime.ofInstant(
                        endDate.atTime(LocalTime.of(23, 59, 59, 999_999_000)).atZone(SEOUL).toInstant(),
                        submissionZone
                )
        );
    }

    private static void validateDate(LocalDate date) {
        if (date != null && (date.getYear() < 1000 || date.getYear() > 9999)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private record AttemptDateRange(LocalDateTime startAt, LocalDateTime endAt) {
    }

    @Transactional(readOnly = true)
    public QuizAttemptSummaryResponse getMyAttemptSummary(
            Long userId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        AttemptDateRange range = resolveAttemptDateRange(startDate, endDate);
        long correctCount = 0;
        long incorrectCount = 0;

        var counts = quizAttemptRepository.countByCorrectForUser(
                userId, range.startAt(), range.endAt()
        );

        for (var count : counts) {
            if (count.getCorrect()) {
                correctCount = count.getAttemptCount();
            } else {
                incorrectCount = count.getAttemptCount();
            }
        }

        long totalCount = correctCount + incorrectCount;
        double accuracyRate = totalCount == 0
                ? 0.0
                : Math.round(correctCount * 1000.0 / totalCount) / 10.0;

        return new QuizAttemptSummaryResponse(
                totalCount,
                correctCount,
                incorrectCount,
                accuracyRate
        );
    }

    // AI 문항 조회(HTTP)가 끼어 있어 메서드 트랜잭션을 두지 않는다 (조회는 리포지토리 트랜잭션).
    public Optional<QuizAttemptDetailResponse> getMyAttempt(
            Long userId,
            Long attemptId
    ) {
        return quizAttemptRepository.findByIdAndUser_Id(attemptId, userId)
                .map(attempt -> {
                    GradedQuestion question = findQuestion(attempt.getQuestionId())
                            .orElseThrow(() -> missingQuestion());

                    return new QuizAttemptDetailResponse(
                            attempt.getQuestionId(),
                            attempt.getSelectedOptionId(),
                            attempt.isCorrect(),
                            attempt.submittedAtInSeoul(),
                            attempt.getId(),
                            question.text(),
                            question.options(),
                            question.correctOptionId(),
                            question.explanation()
                    );
                });
    }

    // AI 문제은행 먼저, 없으면 임시 문항 — AI로 바꾸기 전 풀이 기록(임시 문항 1번)도 계속 보이게
    private Optional<GradedQuestion> findQuestion(int questionId) {
        if (aiClient.enabled()) {
            Optional<AiQuizQuestionDetail> detail = aiClient.quizQuestion(questionId);

            if (detail.isPresent()) {
                AiQuizQuestionDetail item = detail.get();
                return Optional.of(new GradedQuestion(
                        item.text(),
                        toOptions(item.options()),
                        item.correctOptionId(),
                        item.explanation()
                ));
            }
        }

        return QUESTIONS.stream()
                .filter(item -> item.questionId() == questionId)
                .findFirst()
                .map(item -> new GradedQuestion(
                        item.text(),
                        item.options(),
                        CORRECT_OPTION_IDS.get(questionId),
                        EXPLANATIONS.get(questionId)
                ));
    }

    // AI 문항 기록인데 AI가 꺼져 있으면 503, 켜져 있는데 없으면 데이터 불일치
    private RuntimeException missingQuestion() {
        if (!aiClient.enabled()) {
            return new BusinessException(ErrorCode.AI_SERVICE_UNAVAILABLE);
        }
        return new IllegalStateException("풀이 기록에 해당하는 퀴즈 문제를 찾을 수 없습니다.");
    }

    private static QuizQuestionResponse toResponse(AiQuizQuestion question) {
        return new QuizQuestionResponse(
                question.questionId(),
                question.text(),
                toOptions(question.options())
        );
    }

    private static List<Option> toOptions(
            List<AiOption> options
    ) {
        return options.stream()
                .map(option -> new Option(option.optionId(), option.text()))
                .toList();
    }

    private record GradedQuestion(
            String text,
            List<Option> options,
            int correctOptionId,
            String explanation
    ) {
    }
}