package com.develop.pairprogramming.model;

import java.util.List;

public record JudgeResult(List<ProblemTestResult> testResults, JudgeFeedback feedback) {
}
