package com.portfolio.exception;

public class ScreeningFailedException extends RuntimeException{
    public ScreeningFailedException(String message){
        super(message);
    }
}