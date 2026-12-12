package com.example.preordermeals.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends BusinessException{
    public ConflictException (String code, String message){
        super(code, HttpStatus.CONFLICT, message);
    }
}
