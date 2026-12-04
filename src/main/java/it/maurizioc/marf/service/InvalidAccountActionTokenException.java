package it.maurizioc.marf.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidAccountActionTokenException extends RuntimeException {

    public InvalidAccountActionTokenException() {
        super("Token is invalid, expired or already used");
    }
}
