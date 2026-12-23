package com.develop.pairprogramming.model;

import lombok.Builder;
import lombok.Getter;

@Getter
public class ProblemTestResult {
    private Long problemTestCaseNo;
    private String input;
    private String expectedOutput;
    private String actualOutput;
    private String message;
    private String status;
    // 길어서 앞부분만 담았으면 true
    private boolean inputTruncated;
    private boolean expectedOutputTruncated;
    private boolean actualOutputTruncated;

    public ProblemTestResult() {

    }

    @Builder
    public ProblemTestResult(Long problemTestCaseNo, String input, String expectedOutput, String actualOutput, String message, String status,
                             boolean inputTruncated, boolean expectedOutputTruncated, boolean actualOutputTruncated) {
        this.problemTestCaseNo = problemTestCaseNo;
        this.input = input;
        this.expectedOutput = expectedOutput;
        this.actualOutput = actualOutput;
        this.message = message;
        this.status = status;
        this.inputTruncated = inputTruncated;
        this.expectedOutputTruncated = expectedOutputTruncated;
        this.actualOutputTruncated = actualOutputTruncated;
    }
}