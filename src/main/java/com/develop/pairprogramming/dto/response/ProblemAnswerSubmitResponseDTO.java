package com.develop.pairprogramming.dto.response;

import com.develop.pairprogramming.model.ProblemAnswerSubmit;
import com.develop.pairprogramming.model.ProblemLanguage;
import com.develop.pairprogramming.model.ProblemStatus;

import java.sql.Timestamp;
import java.util.List;

/** 제출 기록 한 줄. 화면의 제출 기록 표와 코드 보기에서 쓰는 값만 담는다. */
public record ProblemAnswerSubmitResponseDTO(Timestamp submitDate, ProblemLanguage language, ProblemStatus status, String code) {

    public static ProblemAnswerSubmitResponseDTO of(ProblemAnswerSubmit submit) {
        return new ProblemAnswerSubmitResponseDTO(submit.getSubmitDate(), submit.getLanguage(), submit.getStatus(), submit.getCode());
    }

    public static List<ProblemAnswerSubmitResponseDTO> listOf(List<ProblemAnswerSubmit> submits) {
        return submits.stream().map(ProblemAnswerSubmitResponseDTO::of).toList();
    }
}
