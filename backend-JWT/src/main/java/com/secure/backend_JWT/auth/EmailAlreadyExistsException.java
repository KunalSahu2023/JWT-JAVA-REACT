package com.secure.backend_JWT.auth;

public class EmailAlreadyExistsException extends RuntimeException{

    public EmailAlreadyExistsException(String email){
        super("Email is already registered: "+ email);
    }
}
