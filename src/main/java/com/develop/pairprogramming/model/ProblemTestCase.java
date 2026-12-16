package com.develop.pairprogramming.model;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;

@Getter
@Entity
public class ProblemTestCase {
    @Id
    @GeneratedValue
    private Long problemTestCaseId;
    // 샌드박스 입력 제한(64KB)과 맞춤
    @Column(length = 65536)
    private String input;
    @Column(length = 10000)
    private String output;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "problem_id")
    private Problem problem;

    public ProblemTestCase() {

    }

    @Builder
    public ProblemTestCase(Long problemTestCaseId, String input, String output, Problem problem) {
        this.problemTestCaseId = problemTestCaseId;
        this.input = input;
        this.output = output;
        this.problem = problem;
    }
}