package com.develop.pairprogramming.exception;

import com.develop.pairprogramming.model.JudgeFeedback;
import lombok.Getter;

@Getter
public class CompileErrorException extends RuntimeException {
    private final transient JudgeFeedback feedback;

    public CompileErrorException(String message, JudgeFeedback feedback) {
        super(message);
        this.feedback = feedback;
    }
}
