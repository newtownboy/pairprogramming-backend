package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;

import java.util.List;

public record ExecutionRequest(ProblemLanguage language, String code, List<String> inputs) {
    public ExecutionRequest {
        inputs = List.copyOf(inputs);
    }
}
