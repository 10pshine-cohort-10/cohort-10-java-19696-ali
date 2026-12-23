package com.contactmanager.exception;

/** Deliberately vague: never reveal whether the account exists. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email, phone number or password");
    }
}
