package com.example.preordermeals.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenException extends BusinessException{
    public ForbiddenException(String message){
        super("FORBIDDEN", HttpStatus.FORBIDDEN, message);
    }
}
