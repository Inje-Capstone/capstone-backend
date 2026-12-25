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
import com.injecapstone.capstonebackend.quiz.dto.QuizQuestionResponse;
import com.injecapstone.capstonebackend.quiz.dto.ViewedRulesRequest;
import com.injecapstone.capstonebackend.quiz.repository.QuizAttemptRepository;
import com.injecapstone.capstonebackend.quiz.repository.ViewedTermRepository;
import com.injecapstone.capstonebackend.user.domain.LearningLevel;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LearningQuizServiceTest {

    private static final List<AiOption> OPTIONS = List.of(
            new AiOption(1, "보크"), new AiOption(2, "도루"),
            new AiOption(3, "번트"), new AiOption(4, "병살")
    );

    private final UserRepository userRepository = mock(UserRepository.class);
    private final QuizAttemptRepository attemptRepository = mock(QuizAttemptRepository.class);
    private final AiClient ai = mock(AiClient.class);
    private final ViewedTermRepository viewedTermRepository = mock(ViewedTermRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final TransactionTemplate transactions = new TransactionTemplate(transactionManager);
    private final User user = mock(User.class);

    private LearningQuizService service;

    @BeforeEach
    void setUp() {
        when(ai.enabled()).thenReturn(true);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(attemptRepository.save(any(QuizAttempt.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(invocation -> new SimpleTransactionStatus());

        service = new LearningQuizService(
                userRepository, attemptRepository, ai, viewedTermRepository, transactions
        );
    }

    private AiQuizQuestionDetail detail(int questionId, int correctOptionId) {
        return new AiQuizQuestionDetail(
                questionId, "balk", "보크는?", OPTIONS, correctOptionId, "보크 해설"
        );
    }

    @Test
    void 사용자와_오늘_날짜로_AI_문항_5개를_받는다() {
        String seed = "7-" + LocalDate.now(QuizAttempt.DISPLAY_ZONE);
        when(ai.quizQuestions(5, seed)).thenReturn(List.of(
                new AiQuizQuestion(1001, "balk", "보크는?", OPTIONS)
        ));

        List<QuizQuestionResponse> questions = service.getQuestions(7L);

        assertThat(questions).hasSize(1);
        assertThat(questions.get(0).questionId()).isEqualTo(1001);
        assertThat(questions.get(0).options()).extracting("text")
                .containsExactly("보크", "도루", "번트", "병살");
    }

    @Test
    void 선택한_날짜를_모두_조회하고_같은_문항은_한_번만_반환한다() {
        LocalDate today = LocalDate.now(QuizAttempt.DISPLAY_ZONE);
        LocalDate yesterday = today.minusDays(1);
        var first = new AiQuizQuestion(1001, "balk", "보크는?", OPTIONS);
        var second = new AiQuizQuestion(1002, "steal", "도루는?", OPTIONS);

        when(ai.quizQuestions(5, "7-" + yesterday)).thenReturn(List.of(first));
        when(ai.quizQuestions(5, "7-" + today)).thenReturn(List.of(first, second));

        assertThat(service.getQuestions(7L, yesterday, today))
                .extracting(QuizQuestionResponse::questionId).containsExactly(1001, 1002);
        verify(ai).quizQuestions(5, "7-" + yesterday);
        verify(ai).quizQuestions(5, "7-" + today);
    }

    @Test
    void 특정_기간에_본_용어로만_출제한다() {
        LocalDate today = LocalDate.now(QuizAttempt.DISPLAY_ZONE);
        LocalDate firstDate = today.minusDays(2);
        LocalDate emptyDate = today.minusDays(1);
        var balk = new AiQuizQuestion(1001, "balk", "보크는?", OPTIONS);
        var steal = new AiQuizQuestion(1002, "steal", "도루는?", OPTIONS);

        when(viewedTermRepository.findTermIds(7L, firstDate)).thenReturn(List.of("balk"));
        when(viewedTermRepository.findTermIds(7L, emptyDate)).thenReturn(List.of());
        when(viewedTermRepository.findTermIds(7L, today)).thenReturn(List.of("balk", "steal"));
        when(ai.quizQuestions(5, "7-" + firstDate, List.of("balk"))).thenReturn(List.of(balk));
        when(ai.quizQuestions(5, "7-" + today, List.of("balk", "steal"))).thenReturn(List.of(balk, steal));

        assertThat(service.getQuestions(7L, firstDate, today, true))
                .extracting(QuizQuestionResponse::questionId).containsExactly(1001, 1002);
        verify(ai).quizQuestions(5, "7-" + firstDate, List.of("balk"));
        verify(ai).quizQuestions(5, "7-" + today, List.of("balk", "steal"));
        assertThat(service.getQuestions(7L, emptyDate, emptyDate, true)).isEmpty();
    }

    @Test
    void 시청_기록을_저장하고_이미_저장한_용어는_건너뛴다() {
        LocalDate today = LocalDate.now(QuizAttempt.DISPLAY_ZONE);
        when(userRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(user));
        when(ai.todayRules("G1", 600, "INTRODUCTORY"))
                .thenReturn(Optional.of(new AiTodayRules(List.of("balk", "walk", "Bad Id", "balk"))));
        when(viewedTermRepository.findTermIds(7L, today))
                .thenReturn(List.of("walk"))
                .thenReturn(List.of("walk", "balk"));

        var response = service.recordViewed(7L, new ViewedRulesRequest("G1", 600));
        var repeated = service.recordViewed(7L, new ViewedRulesRequest("G1", 600));

        ArgumentCaptor<ViewedTerm> saved = ArgumentCaptor.forClass(ViewedTerm.class);
        verify(viewedTermRepository).save(saved.capture());
        assertThat(saved.getValue().getTermId()).isEqualTo("balk");
        assertThat(saved.getValue().getGameId()).isEqualTo("G1");
        assertThat(saved.getValue().getViewedDate()).isEqualTo(today);
        assertThat(response.termIds()).containsExactly("walk", "balk");
        assertThat(response.date()).isEqualTo(today);
        assertThat(repeated).isEqualTo(response);
    }

    @Test
    void 없는_경기는_시청_기록을_저장하지_않는다() {
        when(user.getLearningLevel()).thenReturn(LearningLevel.FAMILIAR);
        when(ai.todayRules("NOPE", 10, "FAMILIAR")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.recordViewed(7L, new ViewedRulesRequest("NOPE", 10)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(viewedTermRepository, never()).save(any());
    }

    @Test
    void 날짜_범위가_7일을_넘거나_미래를_포함하면_거부한다() {
        LocalDate today = LocalDate.now(QuizAttempt.DISPLAY_ZONE);

        assertThatThrownBy(() -> service.getQuestions(7L, today.minusDays(7), today))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.getQuestions(7L, today, today.plusDays(1)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 기간별_기록은_한국_자정부터_저장_시간대로_변환한다() {
        LocalDate day = LocalDate.of(2026, 12, 5);
        ZoneId seoul = QuizAttempt.DISPLAY_ZONE;
        LocalDateTime start = day.atStartOfDay(seoul)
                .withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime end = day.plusDays(1).atStartOfDay(seoul).minusNanos(1_000)
                .withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();

        service.getMyAttempts(7L, null, day, day);

        verify(attemptRepository).findMyAttempts(7L, null, start, end, PageRequest.of(0, 10));
    }

    @Test
    void AI_정답으로_채점하고_기록한다() {
        when(ai.quizQuestion(1001)).thenReturn(Optional.of(detail(1001, 1)));

        QuizAnswerResponse right = service.grade(7L, 1001, 1);
        QuizAnswerResponse wrong = service.grade(7L, 1001, 3);

        assertThat(right.correct()).isTrue();
        assertThat(wrong.correct()).isFalse();
        assertThat(wrong.correctOptionId()).isEqualTo(1);
        assertThat(wrong.explanation()).isEqualTo("보크 해설");

        ArgumentCaptor<QuizAttempt> saved = ArgumentCaptor.forClass(QuizAttempt.class);
        verify(attemptRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting("questionId").containsExactly(1001, 1001);
    }

    @Test
    void 없는_문항이나_없는_보기는_거부() {
        when(ai.quizQuestion(9999)).thenReturn(Optional.empty());
        when(ai.quizQuestion(1001)).thenReturn(Optional.of(detail(1001, 1)));

        assertThatThrownBy(() -> service.grade(7L, 9999, 1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> service.grade(7L, 1001, 5))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void AI로_바꾸기_전_임시_문항_풀이_기록도_보인다() {
        QuizAttempt legacy = QuizAttempt.create(user, 1, 1, true);
        when(attemptRepository.findByIdAndUser_Id(3L, 7L)).thenReturn(Optional.of(legacy));
        when(ai.quizQuestion(1)).thenReturn(Optional.empty());

        Optional<QuizAttemptDetailResponse> detail = service.getMyAttempt(7L, 3L);

        assertThat(detail).hasValueSatisfying(item -> {
            assertThat(item.questionText()).contains("다음 베이스");
            assertThat(item.correctOptionId()).isEqualTo(1);
        });
    }

    @Test
    void AI_문항_풀이_기록_상세는_AI_정답과_해설() {
        QuizAttempt attempt = QuizAttempt.create(user, 1001, 3, false);
        when(attemptRepository.findByIdAndUser_Id(4L, 7L)).thenReturn(Optional.of(attempt));
        when(ai.quizQuestion(1001)).thenReturn(Optional.of(detail(1001, 1)));

        QuizAttemptDetailResponse detail = service.getMyAttempt(7L, 4L).orElseThrow();

        assertThat(detail.questionText()).isEqualTo("보크는?");
        assertThat(detail.correctOptionId()).isEqualTo(1);
        assertThat(detail.explanation()).isEqualTo("보크 해설");
        assertThat(detail.options()).hasSize(4);
    }

    @Test
    void 풀이_기록의_문항이_없으면_404() {
        QuizAttempt attempt = QuizAttempt.create(user, 1005, 1, true);
        when(attemptRepository.findByIdAndUser_Id(5L, 7L)).thenReturn(Optional.of(attempt));
        when(ai.quizQuestion(1005)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMyAttempt(7L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.QUIZ_QUESTION_NOT_FOUND);
    }

    @Test
    void AI를_끈_뒤_AI_문항_기록_상세는_503() {
        LearningQuizService local = new LearningQuizService(
                userRepository, attemptRepository, AiClient.disabled(), viewedTermRepository, transactions
        );
        QuizAttempt attempt = QuizAttempt.create(user, 1005, 1, true);
        when(attemptRepository.findByIdAndUser_Id(5L, 7L)).thenReturn(Optional.of(attempt));

        assertThatThrownBy(() -> local.getMyAttempt(7L, 5L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AI_SERVICE_UNAVAILABLE);
    }

    @Test
    void AI_주소가_없으면_임시_문항() {
        LearningQuizService local = new LearningQuizService(
                userRepository, attemptRepository, AiClient.disabled(), viewedTermRepository, transactions
        );

        assertThat(local.getQuestions(7L)).extracting(QuizQuestionResponse::questionId).containsExactly(1);
        assertThat(local.grade(7L, 1, 1).correct()).isTrue();
    }
}