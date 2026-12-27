package com.injecapstone.capstonebackend.quiz.controller;

import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.global.error.GlobalExceptionHandler;
import com.injecapstone.capstonebackend.quiz.service.LearningQuizService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LearningQuizControllerTest {

    private final LearningQuizService service = mock(LearningQuizService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new LearningQuizController(service))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/quizzes/attempts?startDate=not-a-date",
            "/api/quizzes/attempts/not-a-number"
    })
    void invalidParametersReturnBadRequestWithCommonErrorBody(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.name()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_INPUT.getMessage()));

        verifyNoInteractions(service);
    }
}