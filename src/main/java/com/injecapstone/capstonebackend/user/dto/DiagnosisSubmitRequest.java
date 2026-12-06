package com.injecapstone.capstonebackend.user.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record DiagnosisSubmitRequest(

        // 문항 수는 문제은행(AI 또는 임시 문항)이 정한다 — 모두 답했는지는 채점에서 확인
        @NotNull
        @Size(min = 1, max = 20, message = "모든 문항에 답해주세요.")
        List<@NotNull @Valid Answer> answers

) {

    public static final int UNKNOWN_OPTION_ID = 5;

    public record Answer(

            @NotNull
            @Min(1)
            @Max(20)
            Integer questionId,

            @NotNull
            @Min(1)
            @Max(UNKNOWN_OPTION_ID)
            Integer optionId

    ) {
    }
}
