package fr.miage.skull.gameservice.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class IllegalMoveException extends ResponseStatusException {
    public IllegalMoveException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}