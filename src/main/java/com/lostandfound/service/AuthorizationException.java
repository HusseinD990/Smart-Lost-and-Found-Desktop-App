package com.lostandfound.service;

/** The user is logged in but not allowed to do this. */
public class AuthorizationException extends ServiceException {

    public AuthorizationException(String message)
    {
        super(message);
    }
}