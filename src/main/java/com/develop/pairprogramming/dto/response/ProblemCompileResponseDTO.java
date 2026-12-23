package com.develop.pairprogramming.dto.response;

import com.develop.pairprogramming.model.JudgeFeedback;
import com.develop.pairprogramming.model.JudgeResult;
import com.develop.pairprogramming.model.ProblemTestResult;

import java.util.List;

/**
 * 채점 응답. status, message, data는 ApiResponse와 같은 뜻이고, 전체 판정은 judge에 담는다.
 */
public record ProblemCompileResponseDTO(String status, String message, List<ProblemTestResult> data, JudgeFeedback judge) {

    public static ProblemCompileResponseDTO of(JudgeResult result) {
        return new ProblemCompileResponseDTO("SUCCESS", null, result.testResults(), result.feedback());
    }

    public static ProblemCompileResponseDTO compileError(String message, JudgeFeedback judge) {
        return new ProblemCompileResponseDTO("ERROR", message, null, judge);
    }
}
