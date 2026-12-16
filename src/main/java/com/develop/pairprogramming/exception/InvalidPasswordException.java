package com.develop.pairprogramming.exception;

public class InvalidPasswordException extends IllegalArgumentException {
    public InvalidPasswordException(String s) {
        super(s);
    }
}
