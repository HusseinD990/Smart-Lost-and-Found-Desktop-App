package com.lostandfound.service;

/** A problem the UI can show to the user as a message. */
public class ServiceException extends RuntimeException {

    public ServiceException(String message)
    {
        super(message);
    }
}