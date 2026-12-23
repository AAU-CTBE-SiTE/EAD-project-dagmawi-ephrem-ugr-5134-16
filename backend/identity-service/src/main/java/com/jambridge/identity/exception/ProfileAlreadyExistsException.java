package com.jambridge.identity.exception;

public class ProfileAlreadyExistsException extends RuntimeException {

    public ProfileAlreadyExistsException() {
        super("A musician profile already exists for this account");
    }
}
